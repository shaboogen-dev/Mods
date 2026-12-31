#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <math.h>
#include <malloc.h>
#include <windows.h>
#define PI 3.14159265358979323846
#define BS 256
typedef struct { void *data; void *fn; void *ctx; int32_t count, capacity, stride, pad; } EventPort;
extern int64_t __NCunison_sizeof(void); extern void __NCunison_ctor(void*,void*,void*); extern void __NCunison_start(void*,int32_t);
extern int32_t __NCunison_process(void*,void*,int64_t,void*,int64_t*,void*,void*);
typedef struct { char*self; size_t n; float *in,*pit,*det,*wid,*out; double *beats; int playing; int32_t v[10]; int last[5]; int voices,cycles,mode,style; int evtime; int64_t mask; } U;
static float*fa(int n){float*p=_aligned_malloc(4*n+64,64);memset(p,0,4*n+64);return p;}
static char mono_[1<<16],shm_[1<<16];
static U* unew(void){U*u=calloc(1,sizeof*u);u->n=__NCunison_sizeof();u->self=_aligned_malloc(u->n+8192,64);memset(u->self,0xA5,u->n+8192);memset(u->self,0xA5,u->n);__NCunison_ctor(u->self,mono_,shm_);__NCunison_start(u->self,0);
 u->in=fa(BS*8);u->pit=fa(BS*8);u->out=fa(BS*8);u->det=fa(BS);u->wid=fa(BS);u->beats=(double*)fa(2*BS);u->last[0]=u->last[1]=u->last[2]=u->last[3]=u->last[4]=-1;u->voices=7;u->cycles=1;return u;}
static void ufree(U*u){for(int i=0;i<8192;i++)if((unsigned char)u->self[u->n+i]!=0xA5){printf("GUARD OVERRUN\n");exit(9);}_aligned_free(u->self);_aligned_free(u->in);_aligned_free(u->pit);_aligned_free(u->out);_aligned_free(u->det);_aligned_free(u->wid);_aligned_free(u->beats);free(u);}
static void ublock(U*u){ static void*ip[8] __attribute__((aligned(64))),*op[8] __attribute__((aligned(64)));static int64_t oc[16] __attribute__((aligned(64)));static EventPort ei[8] __attribute__((aligned(64))),eo[8] __attribute__((aligned(64)));
 ip[0]=u->in;ip[1]=u->pit;ip[2]=u->det;ip[3]=u->wid;ip[4]=u->beats;op[0]=u->out;memset(ei,0,sizeof ei);
 int nv[5]={u->voices,u->cycles,u->mode,u->style,u->playing};for(int e=0;e<5;e++){u->v[2*e]=(u->last[e]<0)?INT32_MIN:u->evtime;u->v[2*e+1]=nv[e];ei[e].data=u->v+2*e;ei[e].stride=8;ei[e].count=nv[e]!=u->last[e];u->last[e]=nv[e];} __NCunison_process(u->self,ip,u->mask,op,oc,ei,eo);}
static void ufill(float*p,int n,float v){for(int i=0;i<n;i++)p[i]=v;}
static double kf(double k){return 440*pow(2,(k-69)/12);}
typedef struct{double re,im;}cx;
static void fft(cx*a,int n){for(int i=1,j=0;i<n;i++){int b=n>>1;for(;j&b;b>>=1)j^=b;j^=b;if(i<j){cx t=a[i];a[i]=a[j];a[j]=t;}}
 for(int l=2;l<=n;l<<=1){double an=-2*PI/l;int h=l/2;for(int k=0;k<h;k++){double c=cos(an*k),s=sin(an*k);for(int i=k;i<n;i+=l){cx u=a[i],v=a[i+h];double r=v.re*c-v.im*s,m=v.re*s+v.im*c;a[i].re=u.re+r;a[i].im=u.im+m;a[i+h].re=u.re-r;a[i+h].im=u.im-m;}}}}
static double now(void){LARGE_INTEGER a,f;QueryPerformanceCounter(&a);QueryPerformanceFrequency(&f);return (double)a.QuadPart/f.QuadPart;}
