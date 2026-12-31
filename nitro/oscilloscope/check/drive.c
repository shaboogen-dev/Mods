/* Runs Oscilloscope+'s program as Bitwig's own Nitro compiler produced it (its LLVM IR, compiled with clang).
   Offline test only: check.py makes the IR, program_test.py feeds this program and checks what it sends.

   drive.exe <trace file>
   stdin:  number of blocks of 64 samples; then per block:
             voice stereo mode triggerPlugged in1IsConnected in2IsConnected
             64 lines: in1[0] in1[1] in2[0] in2[1] gate pitch
           Signal In 1 and 2 reach the program as the last voice; the sum of all voices is sent as twice the
           last voice, so the voice choice shows in the output.
   trace:  per sample 10 floats (little-endian): out1 out2 code0 ... code7
   stdout: the starting values ("init F<free> P<period>"), then the events to Bitwig's atom OSC, one per line:
             <sample> T (trigger), <sample> P<period>, <sample> F<0|1> (free running).

   Value inputs reach the program as Bitwig delivers them: one event port per value input, in declaration
   order, each event {i32 time, value}; every block carries one event per input with time INT_MIN (at once).
   Event times are samples << 8; a value output also carries its value at each block's start (time INT_MIN), which
   isn't printed. The tables of buffer pointers and the output-compression flags are aligned:
   the program reads them with aligned loads, as Bitwig provides them. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <malloc.h>

typedef float v8 __attribute__((ext_vector_type(8)));
extern int64_t __NCoscilloscope_plus_sizeof(void);
extern void __NCoscilloscope_plus_ctor(void *self, void *mono, void *shm);
extern void __NCoscilloscope_plus_init_value_outports(void *self, void *evOut);
extern int32_t __NCoscilloscope_plus_process(void *self, void *in, int64_t inCompressed, void *out, int64_t *outCompressed, void *evIn, void *evOut);

#define BS 64
#define EV 3
#define AUDIO 10
typedef struct { void *data; void *fn; void *ctx; int32_t count, capacity, stride, pad; } EventPort;
typedef struct { int32_t time; uint8_t v; uint8_t pad[3]; } BoolEvent;
typedef struct { int32_t time; int32_t v; } IntEvent;
typedef struct { int32_t time; } VoidEvent;

static void full(void *p) { (void)p; fprintf(stderr, "output buffer full\n"); exit(3); }
static EventPort in_port(void *data, int stride) { EventPort p; memset(&p, 0, sizeof p); p.data = data; p.count = 1; p.stride = stride; return p; }
static EventPort out_port(void *data, int stride, int capacity) {
    EventPort p; memset(&p, 0, sizeof p); p.data = data; p.fn = (void *)full; p.capacity = capacity; p.stride = stride; return p;
}

int main(int argc, char **argv) {
    if (argc != 2) return 2;
    FILE *trace = fopen(argv[1], "wb");
    if (!trace) return 2;
    int64_t n = __NCoscilloscope_plus_sizeof();
    void *self = _aligned_malloc((size_t)n + 64, 32);
    memset(self, 0, (size_t)n + 64);
    static char mono[1 << 16], shm[1 << 16];
    __NCoscilloscope_plus_ctor(self, mono, shm);

    /* Event outputs in order: freeRunning, restartOut, periodOut. */
    static BoolEvent freeOut[256];
    static VoidEvent restartOut[256];
    static IntEvent periodOut[256];
    EventPort evOut[EV];
    evOut[0] = out_port(freeOut, sizeof(BoolEvent), 256);
    evOut[1] = out_port(restartOut, sizeof(VoidEvent), 256);
    evOut[2] = out_port(periodOut, sizeof(IntEvent), 256);
    __NCoscilloscope_plus_init_value_outports(self, evOut);
    printf("init F%d P%d\n", evOut[0].count ? freeOut[0].v : -1, evOut[2].count ? periodOut[0].v : -1);

    static v8 *in[6] __attribute__((aligned(32)));
    static float *out[AUDIO] __attribute__((aligned(32)));
    for (int i = 0; i < 6; i++) in[i] = _aligned_malloc(sizeof(v8) * BS, 32);
    for (int i = 0; i < AUDIO; i++) out[i] = _aligned_malloc(sizeof(float) * BS, 32);
    static int64_t outCompressed[16] __attribute__((aligned(32)));
    static float rows[BS][AUDIO];
    int blocks;
    if (scanf("%d", &blocks) != 1) return 2;
    for (int b = 0; b < blocks; b++) {
        static IntEvent voice, mode;
        static BoolEvent stereo, tic, c1, c2;
        int v, s, m, t, k1, k2;
        if (scanf("%d %d %d %d %d %d", &v, &s, &m, &t, &k1, &k2) != 6) return 2;
        voice.v = v; mode.v = m; stereo.v = (uint8_t)s; tic.v = (uint8_t)t; c1.v = (uint8_t)k1; c2.v = (uint8_t)k2;
        voice.time = mode.time = stereo.time = tic.time = c1.time = c2.time = INT32_MIN;
        for (int i = 0; i < BS; i++) {
            float a0, a1, b0, b1, g, p;
            if (scanf("%f %f %f %f %f %f", &a0, &a1, &b0, &b1, &g, &p) != 6) return 2;
            for (int j = 0; j < 6; j++) memset(&in[j][i], 0, sizeof(v8));
            in[0][i][0] = a0; in[0][i][1] = a1; in[1][i][0] = 2 * a0; in[1][i][1] = 2 * a1;
            in[2][i][0] = b0; in[2][i][1] = b1; in[3][i][0] = 2 * b0; in[3][i][1] = 2 * b1;
            for (int l = 0; l < 8; l++) { in[4][i][l] = p; in[5][i][l] = g; }
        }
        EventPort evIn[6];
        evIn[0] = in_port(&voice, sizeof voice);
        evIn[1] = in_port(&stereo, sizeof stereo);
        evIn[2] = in_port(&mode, sizeof mode);
        evIn[3] = in_port(&tic, sizeof tic);
        evIn[4] = in_port(&c1, sizeof c1);
        evIn[5] = in_port(&c2, sizeof c2);
        for (int e = 0; e < EV; e++) evOut[e].count = 0;
        __NCoscilloscope_plus_process(self, in, 0, out, outCompressed, evIn, evOut);
        for (int i = 0; i < BS; i++) for (int k = 0; k < AUDIO; k++) rows[i][k] = out[k][i];
        fwrite(rows, sizeof rows, 1, trace);
        long base = (long)b * BS;
        /* (A value output also carries its value at the block's start, time INT_MIN: not a change.) */
        for (int e = 0; e < evOut[1].count; e++) if (restartOut[e].time >= 0) printf("%ld T\n", base + (restartOut[e].time >> 8));
        for (int e = 0; e < evOut[2].count; e++) if (periodOut[e].time >= 0) printf("%ld P%d\n", base + (periodOut[e].time >> 8), periodOut[e].v);
        for (int e = 0; e < evOut[0].count; e++) if (freeOut[e].time >= 0) printf("%ld F%d\n", base + (freeOut[e].time >> 8), freeOut[e].v);
    }
    fclose(trace);
    return 0;
}
