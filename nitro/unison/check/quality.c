#include "lib.h"
#define N (1<<20)
#define PRE 65536
static float *src,*dst; static cx *X;
// one copy alone: two voices at width 1, left channel = the flat copy (-0.97 x detune) ; so the expected ratio is known
static double DET=12;
static int CYC=1;
static void run(double key){U*u=unew();u->voices=2;u->cycles=CYC;ufill(u->pit,BS*8,(key-60)/120.);ufill(u->det,BS,DET/100);ufill(u->wid,BS,1);
 for(int b=0;b<(N+PRE)/1024;b++){for(int i=0;i<1024;i++)u->in[2*i]=u->in[2*i+1]=src[b*1024+i];ublock(u);for(int i=0;i<1024;i++)dst[b*1024+i]=u->out[2*i+SIDE];}ufree(u);}
static double err(float*y,double*L,int nl,double w){static unsigned char*m;if(!m)m=malloc(N);memset(m,0,N);double bh=192000.0/N;
 for(int i=0;i<N;i++){double t=2*PI*i/(N-1);double wd=0.35875-0.48829*cos(t)+0.14128*cos(2*t)-0.01168*cos(3*t);X[i].re=y[PRE+i]*wd;X[i].im=0;}fft(X,N);
 for(int l=0;l<nl;l++){int a=(int)((L[l]-w)/bh),b=(int)((L[l]+w)/bh)+1;if(a<0)a=0;for(int i=a;i<=b&&i<N;i++)m[i]=1;}
 double in=0,out=0;int hi=(int)(20000/bh);for(int i=(int)(10/bh);i<hi;i++){double p=X[i].re*X[i].re+X[i].im*X[i].im;if(m[i])in+=p;else out+=p;}return 10*log10(out/(in+out)+1e-20);}
static double L[8000];static int nl;
static void addsaw(double f,double g){for(int k=1;k*f<19000;k++){double w=2*PI*k*f/192000;cx z={1,0},s={cos(w),sin(w)};for(int i=0;i<N+PRE;i++){src[i]+=(float)(g*z.im/k);cx t={z.re*s.re-z.im*s.im,z.re*s.im+z.im*s.re};z=t;if(!(i&1023)){double a=w*(i+1);z.re=cos(a);z.im=sin(a);}}L[nl++]=k*f;}}
static void clr(){memset(src,0,4*(N+PRE));nl=0;}
static void rep(const char*nm,double key){double r=pow(2,(SIDE?1:-.97)*DET/1200);static double L2[8000];for(int i=0;i<nl;i++)L2[i]=L[i]*r;run(key);printf("%-44s %7.1f dB  (source %7.1f)\n",nm,err(dst,L2,nl,1.1),err(src,L,nl,1.1));fflush(stdout);}
int main(int c,char**v){if(c>1)DET=atof(v[1]);src=malloc(4*(N+PRE));dst=malloc(4*(N+PRE));X=malloc(sizeof(cx)*N);char nm[99];printf("detune %.0f side %d\n",DET,SIDE);
 double keys[]={24,36,60,81,96};for(int i=0;i<5;i++){double k=keys[i];clr();addsaw(kf(k),.5);sprintf(nm,"saw %.0f Hz",kf(k));rep(nm,k);}
 double f=kf(57);
 clr();addsaw(f,.4);rep("saw, pitch 5 cents wrong",57.05);rep("saw, pitch 50 cents wrong",57.5);
 clr();addsaw(f,.3);addsaw(f*pow(2,7/1200.),.3);rep("two saws 7 cents apart",57);
 clr();addsaw(f,.3);addsaw(f*pow(2,25/1200.),.3);rep("two saws 25 cents apart",57);
 clr();addsaw(f,.3);addsaw(f/2,.3);rep("saw + sub octave",57);
 clr();addsaw(f,.3);addsaw(f*1.5,.3);rep("saw + exact fifth",57);
 clr();addsaw(f,.3);addsaw(f*pow(2,7/12.),.3);rep("saw + tempered fifth",57);
 clr();addsaw(kf(57),.2);addsaw(kf(61),.2);addsaw(kf(64),.2);rep("chord A-C#-E",57);
 clr();for(int i=0;i<N+PRE;i++)src[i]=(float)(.5*sin(2*PI*f*i/192000+2*sin(2*PI*f*1.41*i/192000)));for(int n=-12;n<=12;n++)L[nl++]=fabs(f+n*1.41*f);rep("FM 1.41",57);
 clr();for(int i=0;i<N+PRE;i++)src[i]=(float)(.5*sin(2*PI*f*i/192000+2*sin(2*PI*f*2*i/192000)));for(int n=-12;n<=12;n++)L[nl++]=fabs(f+n*2*f);rep("FM 2",57);}
