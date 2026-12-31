/* Offline check only: Bitwig's own Oscilloscope programs (select and sample_period, compiled by Bitwig's compiler from the
   installed module; check.py makes their IR in its temporary folder) against ours, on the same random signals, triggers
   and pitch glides, in all 16 combinations of mode, Trigger In connected, voice and stereo. The signals must be the same
   sample for sample everywhere. What ours sends Bitwig's atom OSC must be what Bitwig's sends it: in Pitch mode as
   Bitwig's Pitch mode (period, free running, a trigger per cycle); in Time mode free running at Slow's period, as
   Bitwig's Slow mode with Trigger In unplugged, and no triggers (OSC isn't drawn then, the scope item is). Both send the same
   starting values. Nothing of Bitwig's is in this file. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <malloc.h>
#include <math.h>
typedef float v8 __attribute__((ext_vector_type(8)));
#define DECL(p) extern int64_t __NC##p##_sizeof(void); extern void __NC##p##_ctor(void*,void*,void*); \
 extern void __NC##p##_init_value_outports(void*,void*); \
 extern int32_t __NC##p##_process(void*,void*,int64_t,void*,int64_t*,void*,void*);
DECL(select) DECL(sample_period) DECL(oscilloscope_plus)
#define BS 64
#define AUDIO 10
typedef struct { void *data; void *fn; void *ctx; int32_t count, capacity, stride, pad; } EventPort;
typedef struct { int32_t time; int32_t v; } IntEvent;
typedef struct { int32_t time; uint8_t v; uint8_t pad[3]; } BoolEvent;
typedef struct { int32_t time; } VoidEvent;
static void full(void *p) { (void)p; fprintf(stderr, "full\n"); exit(3); }
static EventPort ip(void *d, int s) { EventPort p; memset(&p,0,sizeof p); p.data=d; p.count=1; p.stride=s; return p; }
static EventPort op(void *d, int s) { EventPort p; memset(&p,0,sizeof p); p.data=d; p.fn=(void*)full; p.capacity=256; p.stride=s; return p; }
static void *mk(int64_t n) { void *x=_aligned_malloc((size_t)n+64,32); memset(x,0,(size_t)n+64); return x; }
static uint32_t rs = 12345; static float rnd(void) { rs = rs*1664525u+1013904223u; return (rs>>8)/16777216.0f*2-1; }
int main(void) {
  static char m1[1<<16], s1[1<<16];
  int bad = 0; long checked = 0, trigs = 0;
  for (int sc = 0; sc < 16; sc++) {
    int mode = sc % 2, tic = (sc / 2) % 2, voice = (sc / 4) % 2, stereo = (sc / 8) % 2;
    int bmode = mode == 1 ? 2 : 0, btic = mode == 1 ? tic : 0;   /* Bitwig's: Pitch, or Slow with Trigger In unplugged */
    void *A = mk(__NCselect_sizeof()), *B = mk(__NCsample_period_sizeof()), *C = mk(__NCoscilloscope_plus_sizeof());
    __NCselect_ctor(A,m1,s1); __NCsample_period_ctor(B,m1,s1); __NCoscilloscope_plus_ctor(C,m1,s1);
    static BoolEvent bf[256], cf[256]; static VoidEvent bt[256], ct[256]; static IntEvent bp[256], cp[256];
    EventPort bo[3] = {op(bf,sizeof(BoolEvent)), op(bt,sizeof(VoidEvent)), op(bp,sizeof(IntEvent))};
    EventPort co[3] = {op(cf,sizeof(BoolEvent)), op(ct,sizeof(VoidEvent)), op(cp,sizeof(IntEvent))};
    __NCsample_period_init_value_outports(B, bo); __NCoscilloscope_plus_init_value_outports(C, co);
    if (bo[0].count != co[0].count || bo[2].count != co[2].count || (bo[0].count && bf[0].v != cf[0].v) || (bo[2].count && bp[0].v != cp[0].v)) { printf("init differs\n"); bad++; }
    /* (pointer tables and flags: the programs read them with aligned loads) */
    static v8 *in[6] __attribute__((aligned(32))); static float *ao[2] __attribute__((aligned(32))), *co_[AUDIO] __attribute__((aligned(32))); for (int i=0;i<6;i++) in[i]=_aligned_malloc(sizeof(v8)*BS,32);
    for (int i=0;i<2;i++) ao[i]=_aligned_malloc(4*BS,32); for (int i=0;i<AUDIO;i++) co_[i]=_aligned_malloc(4*BS,32);
    static int64_t oc[16] __attribute__((aligned(32)));
    float pitch = rnd()*0.3f, gl = rnd()*0.0005f;
    for (int b = 0; b < 400; b++) {
      for (int i=0;i<BS;i++) { for (int k=0;k<4;k++) for (int l=0;l<8;l++) in[k][i][l]=rnd();
        pitch += gl; for (int l=0;l<8;l++) { in[4][i][l]=pitch; in[5][i][l]= ((b*BS+i)%777) < 20 ? 1.0f : 0.0f; } }
      IntEvent sel={INT32_MIN,voice}, md={INT32_MIN,mode}, bmd={INT32_MIN,bmode};
      BoolEvent st={INT32_MIN,(uint8_t)stereo}, tc={INT32_MIN,(uint8_t)tic}, btc={INT32_MIN,(uint8_t)btic}, one={INT32_MIN,1};
      EventPort ai[2]={ip(&sel,sizeof sel), ip(&st,sizeof st)};
      EventPort bi[2]={ip(&bmd,sizeof bmd), ip(&btc,sizeof btc)};
      EventPort ci[6]={ip(&sel,sizeof sel), ip(&st,sizeof st), ip(&md,sizeof md), ip(&tc,sizeof tc), ip(&one,sizeof one), ip(&one,sizeof one)};
      static void *ain[4] __attribute__((aligned(32))); static void *bin[2] __attribute__((aligned(32)));
      ain[0]=in[0]; ain[1]=in[1]; ain[2]=in[2]; ain[3]=in[3]; bin[0]=in[4]; bin[1]=in[5]; EventPort ao_ev[1]; memset(ao_ev,0,sizeof ao_ev);
      bo[0].count=bo[1].count=bo[2].count=0; co[0].count=co[1].count=co[2].count=0;
      __NCselect_process(A, ain, 0, ao, oc, ai, ao_ev);
      __NCsample_period_process(B, bin, 0, NULL, oc, bi, bo);
      __NCoscilloscope_plus_process(C, in, 0, co_, oc, ci, co);
      for (int i=0;i<BS;i++) if ((ao[0][i]!=co_[0][i] || ao[1][i]!=co_[1][i])) { if (bad<10) printf("sc %d b %d i %d signal %g %g vs %g %g\n",sc,b,i,ao[0][i],ao[1][i],co_[0][i],co_[1][i]); bad++; }
      checked += BS;
      #define SAMEV(k,arr1,arr2) if (bo[k].count!=co[k].count) { if (bad<10) printf("sc %d b %d port %d count %d vs %d\n",sc,b,k,bo[k].count,co[k].count); bad++; } else for (int e=0;e<bo[k].count;e++) if (arr1[e].time!=arr2[e].time || arr1[e].v!=arr2[e].v) { if (bad<10) printf("sc %d b %d port %d ev %d: %d/%d vs %d/%d\n",sc,b,k,e,arr1[e].time>>8,(int)arr1[e].v,arr2[e].time>>8,(int)arr2[e].v); bad++; }
      SAMEV(0,bf,cf)
      SAMEV(2,bp,cp)
      if (mode == 1) {   /* Pitch mode: Bitwig's triggers, one per cycle */
        if (bo[1].count!=co[1].count) { if (bad<10) printf("sc %d b %d trig count %d vs %d\n",sc,b,bo[1].count,co[1].count); bad++; }
        else for (int e=0;e<bo[1].count;e++) { trigs++; if (bt[e].time!=ct[e].time) { bad++; } } }
      else if (co[1].count) { if (bad<10) printf("sc %d b %d: a trigger to OSC in Time mode\n",sc,b); bad++; }
    }
  }
  printf("compared %ld samples in all modes and voice/stereo combinations (signals; OSC's period and free running: Pitch mode as Bitwig's, Time mode as Bitwig's free-running Slow; triggers: Pitch mode as Bitwig's, none in Time mode); %ld Bitwig triggers matched; %d differences\n", checked, trigs, bad);
  return bad != 0;
}
