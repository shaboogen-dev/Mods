/* Runs the up / down button program (pitches_plus_setter.nitro) as Bitwig's own Nitro compiler produced it.
   Offline test only: check.py makes the IR and runs this; it prints what the program sends back.

   Three blocks of 64 samples, ROLL a known pattern: block 1 an up press at sample 3, block 2 a down press
   at sample 10, block 3 an up and a down press. stdout: per block, the number of arrays sent, then each array. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <malloc.h>

extern int64_t __NCpitches_plus_setter_sizeof(void);
extern void __NCpitches_plus_setter_ctor(void *self, void *mono, void *shm);
extern int32_t __NCpitches_plus_setter_process(void *self, void *in, int64_t inCompressed, void *out, int64_t *outCompressed, void *evIn, void *evOut);

typedef struct { void *data; void *fn; void *ctx; int32_t count, capacity, stride, pad; } EventPort;
typedef struct { int32_t time; float v[128]; } ArrayEvent;
typedef struct { int32_t time; } VoidEvent;

static void flush(void *p) { (void)p; fprintf(stderr, "output buffer full\n"); exit(3); }

int main(void) {
    int64_t n = __NCpitches_plus_setter_sizeof();
    void *self = _aligned_malloc((size_t)n + 64, 32);
    memset(self, 0, (size_t)n + 64);
    static char mono[1 << 16], shm[1 << 16];
    __NCpitches_plus_setter_ctor(self, mono, shm);
    static ArrayEvent roll;
    roll.time = INT32_MIN;
    for (int i = 0; i < 64; i++) roll.v[i] = (float)((i % 12) * (0.1 / 12));
    for (int i = 0; i < 64; i++) roll.v[64 + i] = (i % 4 == 0) ? 1.0f : (i % 4 == 3 ? 0.0f : 0.5f);
    static ArrayEvent outBuf[8];
    int64_t outCompressed[8];
    void *audio[1] = {0};
    for (int b = 0; b < 3; b++) {
        static VoidEvent up[2], down[2];
        EventPort in[3], out[1];
        memset(in, 0, sizeof in); memset(out, 0, sizeof out);
        in[0].data = &roll; in[0].count = 1; in[0].stride = sizeof roll;
        int nu = 0, nd = 0;
        if (b == 0) { up[nu++].time = 3 << 8; }
        if (b == 1) { down[nd++].time = 10 << 8; }
        if (b == 2) { up[nu++].time = 5 << 8; down[nd++].time = 20 << 8; }
        in[1].data = up; in[1].count = nu; in[1].stride = sizeof(VoidEvent);
        in[2].data = down; in[2].count = nd; in[2].stride = sizeof(VoidEvent);
        out[0].data = outBuf; out[0].fn = (void *)flush; out[0].count = 0; out[0].capacity = 8; out[0].stride = sizeof(ArrayEvent);
        __NCpitches_plus_setter_process(self, audio, 0, audio, outCompressed, in, out);
        printf("block %d sent %d\n", b, out[0].count);
        for (int e = 0; e < out[0].count; e++) {
            printf("at %d:", outBuf[e].time >> 8);
            for (int i = 0; i < 128; i++) printf(" %.9g", outBuf[e].v[i]);
            printf("\n");
        }
    }
    printf("roll");
    for (int i = 0; i < 128; i++) printf(" %.9g", roll.v[i]);
    printf("\n");
    return 0;
}
