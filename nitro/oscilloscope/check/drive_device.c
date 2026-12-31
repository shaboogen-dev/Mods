/* Runs Beat Oscilloscope's program as Bitwig's own Nitro compiler produced it (its LLVM IR, compiled with clang).
   Offline test only: check.py makes the IR, device_test.py feeds this program and checks what it sends.

   drive_device.exe <trace file>
   stdin:  number of blocks of 64 samples; then per block:
             playing window
             64 lines: left right beats barLength (the position in beats and the bar length in beats, as Bitwig's
                       transport sends them; window: WINDOW's index)
   trace:  per sample 10 floats (little-endian): out1 out2 code0 ... code7 (as drive.c's, for ItemCheck.java)
   stdout: "thru <n>": the samples whose audio output differs from its input, bit for bit (0: passed through).

   Inputs reach the program as Bitwig delivers them (the layout read from the IR): the audio inputs in declaration
   order (in as <2 x float>, beats and barLength as double); one event port per value input in declaration order
   (playing, window), each event {i32 time, value}; value inputs carry one event per block at time
   INT_MIN. The program has no event outputs. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <malloc.h>

typedef float v2 __attribute__((ext_vector_type(2)));
extern int64_t __NCoscilloscope_plus_device_sizeof(void);
extern void __NCoscilloscope_plus_device_ctor(void *self, void *mono, void *shm);
extern void __NCoscilloscope_plus_device_init_value_outports(void *self, void *evOut);
extern int32_t __NCoscilloscope_plus_device_process(void *self, void *in, int64_t inCompressed, void *out, int64_t *outCompressed, void *evIn, void *evOut);

#define BS 64
#define MONO 10
typedef struct { void *data; void *fn; void *ctx; int32_t count, capacity, stride, pad; } EventPort;
typedef struct { int32_t time; uint8_t v; uint8_t pad[3]; } BoolEvent;
typedef struct { int32_t time; int32_t v; } IntEvent;

static EventPort in_port(void *data, int stride, int count) { EventPort p; memset(&p, 0, sizeof p); p.data = data; p.count = count; p.stride = stride; return p; }

int main(int argc, char **argv) {
    if (argc != 2) return 2;
    FILE *trace = fopen(argv[1], "wb");
    if (!trace) return 2;
    int64_t n = __NCoscilloscope_plus_device_sizeof();
    void *self = _aligned_malloc((size_t)n + 64, 32);
    memset(self, 0, (size_t)n + 64);
    static char mono[1 << 16], shm[1 << 16];
    __NCoscilloscope_plus_device_ctor(self, mono, shm);
    static EventPort evOut[1];
    __NCoscilloscope_plus_device_init_value_outports(self, evOut);

    /* Audio: inputs in, beats, barLength; outputs thru, out1, out2, code0-7. */
    static void *in[3] __attribute__((aligned(32)));
    static void *out[1 + MONO] __attribute__((aligned(32)));
    v2 *audioIn = _aligned_malloc(sizeof(v2) * BS, 32), *thru = _aligned_malloc(sizeof(v2) * BS, 32);
    double *beats = _aligned_malloc(sizeof(double) * BS, 32), *barLength = _aligned_malloc(sizeof(double) * BS, 32);
    in[0] = audioIn; in[1] = beats; in[2] = barLength;
    out[0] = thru;
    for (int i = 0; i < MONO; i++) out[1 + i] = _aligned_malloc(sizeof(float) * BS, 32);
    static int64_t outCompressed[16] __attribute__((aligned(32)));
    static float rows[BS][MONO];
    long differ = 0;
    int blocks;
    if (scanf("%d", &blocks) != 1) return 2;
    for (int b = 0; b < blocks; b++) {
        static BoolEvent playing;
        static IntEvent window;
        int p, w;
        if (scanf("%d %d", &p, &w) != 2) return 2;
        playing.v = (uint8_t)p; window.v = w;
        playing.time = window.time = INT32_MIN;
        for (int i = 0; i < BS; i++) {
            float l, r;
            if (scanf("%f %f %lf %lf", &l, &r, &beats[i], &barLength[i]) != 4) return 2;
            audioIn[i][0] = l; audioIn[i][1] = r;
        }
        EventPort evIn[2];
        evIn[0] = in_port(&playing, sizeof playing, 1);
        evIn[1] = in_port(&window, sizeof window, 1);
        __NCoscilloscope_plus_device_process(self, in, 0, out, outCompressed, evIn, evOut);
        for (int i = 0; i < BS; i++) {
            if (memcmp(&thru[i], &audioIn[i], sizeof(v2)) != 0) differ++;
            for (int c = 0; c < MONO; c++) rows[i][c] = ((float *)out[1 + c])[i];
        }
        fwrite(rows, sizeof rows, 1, trace);
    }
    fclose(trace);
    printf("thru %ld\n", differ);
    return 0;
}
