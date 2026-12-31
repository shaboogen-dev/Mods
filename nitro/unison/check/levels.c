#include "lib.h"
// first look: voices 1 identity, steady level, continuity
static double saw(double p){p-=floor(p);return 2*p-1;}
int main(){
 {U*u=unew();u->voices=1;double ph=0;int bad=0;for(int b=0;b<200;b++){for(int i=0;i<BS*4;i++){ph+=kf(48)/192000;u->in[2*i]=saw(ph)*.7f;u->in[2*i+1]=saw(ph*1.5)*.4f;}ufill(u->pit,BS*8,-.1f);ufill(u->det,BS,.2f);ufill(u->wid,BS,1);ublock(u);bad+=memcmp(u->in,u->out,BS*32)!=0;}printf("voices 1: %d blocks differ\n",bad);ufree(u);}
 for(int key=24;key<=96;key+=24)for(int v=1;v<=16;v+=(v<4?1:4)){U*u=unew();u->voices=v;double ph=0;double e[2]={0},pk=0,first[6]={0};int P=192000/kf(key);long n=0;for(int b=0;b<800;b++){for(int i=0;i<BS*4;i++){ph+=kf(key)/192000;u->in[2*i]=u->in[2*i+1]=saw(ph)*.7f;}ufill(u->pit,BS*8,(key-60)/120.f);ufill(u->det,BS,.14f);ufill(u->wid,BS,1);ublock(u);
   for(int i=0;i<BS*4;i++,n++){double l=u->out[2*i],r=u->out[2*i+1];if(!isfinite(l+r)){printf("NAN\n");return 1;}if(b>=50){e[0]+=l*l;e[1]+=r*r;}pk=fmax(pk,fmax(fabs(l),fabs(r)));if(n/P<6)first[n/P]+=(l*l+r*r)/2/P;}}
   printf("key %d voices %2d rms L %.3f R %.3f (dry .404) peak %.2f | cycles 1-6 rms",key,v,sqrt(e[0]/(750*BS*4)),sqrt(e[1]/(750*BS*4)),pk);for(int i=0;i<6;i++)printf(" %.2f",sqrt(first[i]));puts("");ufree(u);}
}
