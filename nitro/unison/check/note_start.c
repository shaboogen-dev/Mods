#include "lib.h"
#include "ref.h"
int main(){int K[]={24,36,48,60},V[]={2,3,4,7,8,16};puts("note start, saw, detune 15, width 1. Level (both sides) in dB against one oscillator:\n 0-5 ms, 5-10, 10-20, 20-40, 40-80, 80-160 ms; U = Unison, T = true oscillators with the same spread and start phases");
 int W[]={0,960,1920,3840,7680,15360,30720};
 for(int k=0;k<4;k++)for(int v=0;v<6;v++){double key=K[k],det=.15;Set s=mkset(V[v],1);double E[2][6]={0},D[6]={0};U*u=unew();u->voices=V[v];double ph=0,cp[17];for(int c=0;c<17;c++)cp[c]=-START[c];int n=0;double w=0;
  for(int b=0;b<30;b++){for(int i=0;i<1024;i++){double inc=kf(key)/192000;u->in[2*i]=u->in[2*i+1]=blsaw(ph,inc);ph+=inc;}ufill(u->pit,2048,(key-60)/120);ufill(u->det,256,det);ufill(u->wid,256,1);ublock(u);
   for(int i=0;i<1024;i++,n++){double l=0,r=0;for(int c=0;c<17;c++)if(s.l[c]+s.r[c]>0){double inc=kf(key+s.pos[c]*det)/192000;double x=blsaw(cp[c]+100,inc);cp[c]+=inc;l+=s.l[c]*x;r+=s.r[c]*x;}for(int q=0;q<6;q++)if(n>=W[q]&&n<W[q+1]){E[0][q]+=u->out[2*i]*u->out[2*i]+u->out[2*i+1]*u->out[2*i+1];E[1][q]+=l*l+r*r;D[q]+=2*u->in[2*i]*u->in[2*i];}}}
  printf("key %.0f voices %2d ",key,V[v]);for(int q=0;q<6;q++)printf("  U %5.1f T %5.1f |",10*log10(E[0][q]/D[q]),10*log10(E[1][q]/D[q]));puts("");ufree(u);}}
