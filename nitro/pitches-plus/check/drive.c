/* Runs the piano roll program as Bitwig's own Nitro compiler produced it (its LLVM IR, compiled with
   clang). Offline test only: check.py makes the IR, logic_test.py feeds this program and checks its output.

   stdin:  steps useDevicePhase muteWhenStopped
           roll[128]  (pitches of steps 0-63, then their states)
           number of blocks of 64 samples
           per sample and frame (4 frames): playing phase devicePhase   (playing: from a block's first sample)
   stdout: per sample: for frames 1-4: pitch gate; then "|" and the step output.

   Value inputs reach the program as Bitwig delivers them: one event port per value input, in declaration
   order, each event {i32 time, value}. Every block carries one event per input with time INT_MIN (at once). */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <malloc.h>

typedef float v8 __attribute__((ext_vector_type(8)));
extern int64_t __NCpitches_plus_sizeof(void);
extern void __NCpitches_plus_ctor(void *self, void *mono, void *shm);
extern void __NCpitches_plus_start(void *self, int32_t sleep);
extern int32_t __NCpitches_plus_process(void *self, void *in, int64_t inCompressed, void *out, int64_t *outCompressed, void *evIn, void *evOut);

#define BS 64
typedef struct { void *data; void *fn; void *ctx; int32_t count, unused, stride, pad; } EventPort;
typedef struct { int32_t time; uint8_t v; uint8_t pad[3]; } BoolEvent;
typedef struct { int32_t time; int32_t v; } IntEvent;
typedef struct { int32_t time; float v[128]; } ArrayEvent;

static EventPort port(void *data, int stride) { EventPort p; memset(&p, 0, sizeof p); p.data = data; p.count = 1; p.stride = stride; return p; }

int main(void) {
    int64_t n = __NCpitches_plus_sizeof();
    void *self = _aligned_malloc((size_t)n + 64, 32);
    memset(self, 0, (size_t)n + 64);
    static char mono[1 << 16], shm[1 << 16];
    static EventPort evIn[5], evOut[32];
    static int64_t outCompressed[64];
    __NCpitches_plus_ctor(self, mono, shm);

    static BoolEvent useDev, mute, playing;
    static IntEvent steps;
    static ArrayEvent roll;
    int s_, u_, m_, blocks;
    if (scanf("%d %d %d", &s_, &u_, &m_) != 3) return 2;
    for (int i = 0; i < 128; i++) if (scanf("%f", &roll.v[i]) != 1) return 2;
    if (scanf("%d", &blocks) != 1) return 2;
    useDev.v = (uint8_t)u_; mute.v = (uint8_t)m_; steps.v = s_;
    useDev.time = mute.time = playing.time = steps.time = roll.time = INT32_MIN;
    __NCpitches_plus_start(self, 0);

    v8 *in[2], *out[2];
    float *st;
    void *inp[2], *outp[3];
    for (int i = 0; i < 2; i++) inp[i] = in[i] = _aligned_malloc(sizeof(v8) * BS, 32);
    for (int i = 0; i < 2; i++) outp[i] = out[i] = _aligned_malloc(sizeof(v8) * BS, 32);
    outp[2] = st = _aligned_malloc(sizeof(float) * BS, 32);

    for (int b = 0; b < blocks; b++) {
        int pl = 1;
        for (int s = 0; s < BS; s++)
            for (int f = 0; f < 4; f++) {
                int x; float p[2];
                if (scanf("%d %f %f", &x, &p[0], &p[1]) != 3) return 2;
                if (s == 0 && f == 0) pl = x;
                for (int i = 0; i < 2; i++) { in[i][s][2 * f] = p[i]; in[i][s][2 * f + 1] = p[i]; }
            }
        playing.v = (uint8_t)pl;
        evIn[0] = port(&useDev, sizeof useDev);
        evIn[1] = port(&steps, sizeof steps);
        evIn[2] = port(&roll, sizeof roll);
        evIn[3] = port(&mute, sizeof mute);
        evIn[4] = port(&playing, sizeof playing);
        __NCpitches_plus_process(self, inp, 0, outp, outCompressed, evIn, evOut);
        for (int s = 0; s < BS; s++) {
            for (int f = 0; f < 4; f++) {
                printf("%.9g %.9g ", out[0][s][2 * f], out[1][s][2 * f]);
                for (int j = 0; j < 2; j++)
                    if (out[j][s][2 * f] != out[j][s][2 * f + 1]) printf("LR! ");
            }
            printf("| %g\n", st[s]);
        }
    }
    return 0;
}
