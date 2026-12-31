#include "lib.h"
static uint32_t R=1;static double rnd(void){R^=R<<13;R^=R>>17;R^=R<<5;return R/4294967296.0;}
static int bad=0,MODE=0,CYCLES=1,STYLE=0;
enum{SINE_AT_PITCH,SINE100,SINE1K,NOISE,SILENT};
typedef struct{const char*name;int src;int pitch;double key;int voices;double det,wid;int mod;} Sc;
// pitch: 0 constant, 1 random jump each block, 2 random jump every ~2000 frames, 3 +-4 octaves sine at 500 Hz, 4 noise every lane, 5 sweep -60..200 in 0.1 s, 6 octave square 200 Hz
// mod: 1 voices random each block, 2 detune square at audio rate, 4 width square, 16 subs fade in and out, 8 cycles at random, 32 mode at random, 64 style at random, 128 detune/width noise
static void run(Sc s,double secs){U*u=unew();u->mode=MODE;u->cycles=CYCLES;u->style=STYLE;double ph=0,ps=0,sub[4]={0},to[4]={0},key=s.key,t=0;double prev[2]={0},pin=0,maxin=0,dmax=0,pk=0,dinmax=0,bound=0,gap=0;int blocks=secs*192000/1024;double tj=0;
 for(int b=0;b<blocks;b++){u->voices=s.voices;u->evtime=(int)(rnd()*255);if(s.mod&1)u->voices=1+(int)(rnd()*16);if(s.mod&8&&rnd()<.2)u->cycles=1+(int)(rnd()*8);if((s.mod&32)&&rnd()<.1)u->mode=(int)(rnd()*2);if((s.mod&64)&&rnd()<.1)u->style=(int)(rnd()*4);if(s.pitch==1)key=rnd()*140-10;
  for(int i=0;i<1024;i++){t+=1/192000.;if(s.pitch==2&&--tj<0){tj=rnd()*4000;key=rnd()*120;}if(s.pitch==3)key=s.key+48*sin(2*PI*500*t);if(s.pitch==4)key=rnd()*260-60;if(s.pitch==5)key=-60+260*fabs(fmod(t*10,2)-1);if(s.pitch==6)key=s.key+(fmod(t*200,1)>.5?12:0);
   double f=fmin(kf(key),20000);ph+=f/192000;ph-=floor(ph);ps+=f/192000/24;ps-=floor(ps);if((s.mod&16)&&i==0&&rnd()<.1){for(int q=0;q<4;q++)to[q]=0;to[(int)(rnd()*4)]=rnd()>.3?.5:0;}double v=s.src==SINE_AT_PITCH?sin(2*PI*ph):s.src==SINE100?sin(2*PI*100*t):s.src==SINE1K?sin(2*PI*1000*t):s.src==NOISE?2*rnd()-1:0;if((s.mod&16)&&s.src!=SILENT){static const int D[]={12,8,6,3};v*=.5;for(int q=0;q<4;q++){sub[q]+=(to[q]-sub[q])*.0005;v+=sub[q]*sin(2*PI*ps*D[q]);}}
   u->in[2*i]=u->in[2*i+1]=v;u->pit[2*i]=u->pit[2*i+1]=(key-60)/120;double d=fabs(v-pin);if(b||i)dinmax=fmax(dinmax,d);pin=v;}
  for(int i=0;i<256;i++){u->det[i]=(s.mod&2)?((i/3)&1)*s.det:(s.mod&128)?rnd()*3-1:s.det;u->wid[i]=(s.mod&4)?((i/5)&1):(s.mod&128)?rnd()*3-1:s.wid;}
  ublock(u);
  for(int i=0;i<1024;i++)for(int c=0;c<2;c++){double v=u->out[2*i+c];if(!isfinite(v)){printf("NOT FINITE %s\n",s.name);bad++;ufree(u);return;}pk=fmax(pk,fabs(v));if(b||i)dmax=fmax(dmax,fabs(v-prev[c]));prev[c]=v;}}
 double G=sqrt(16)*1.0; // upper bound of the summed gains (Cauchy-Schwarz on gains whose squares add to 1, 17 copies)
 G=sqrt(17); double lim=G*(s.pitch?4.2:1.2)*dinmax+G*.04; // while the pitch moves a copy is read up to 4 times as fast
 int fail=pk>G*1.1||(s.src!=NOISE&&dmax>lim);bad+=fail;
 printf("%-46s peak %.2f (limit %.2f)  largest step %.4f  input's %.4f  ratio %.2f%s\n",s.name,pk,G,dmax,dinmax,dinmax?dmax/dinmax:0,fail?"  FAIL":"");ufree(u);}
static void all(void){double keys[]={-60,-10,0,12,24,36,60,84,108,127,150,200};char nm[99];
 for(int k=0;k<12;k++)for(int d=0;d<2;d++){sprintf(nm,"key %.0f, 16 voices, detune %d, its sine",keys[k],d*100);run((Sc){nm,SINE_AT_PITCH,0,keys[k],16,d,1,0},3);}
 for(int k=0;k<12;k+=2){sprintf(nm,"key %.0f, 16 voices, detune 100, 100 Hz sine",keys[k]);run((Sc){nm,SINE100,0,keys[k],16,1,1,0},3);sprintf(nm,"key %.0f, 16 voices, det 100, subs come and go",keys[k]);run((Sc){nm,SINE_AT_PITCH,0,keys[k],16,1,1,16},6);}
 const char*pn[]={"","jump every 5 ms","random jumps","+-4 octaves at 500 Hz","noise pitch","-60..200 in 0.1 s","octave square 200 Hz"};
 for(int p=1;p<7;p++)for(int v=0;v<3;v++){int V[]={2,7,16};sprintf(nm,"%s, %d voices, det 50, 100 Hz sine",pn[p],V[v]);run((Sc){nm,SINE100,p,60,V[v],.5,1,0},4);sprintf(nm,"%s, %d voices, det 15, its sine",pn[p],V[v]);run((Sc){nm,SINE_AT_PITCH,p,48,V[v],.15,1,0},4);}
 for(int m=1;m<256;m*=2){sprintf(nm,"mod %d on 100 Hz sine, key 36",m);run((Sc){nm,SINE100,0,36,16,1,1,m},4);}
 run((Sc){"everything at once, 100 Hz sine",SINE100,2,36,16,1,1,1|2|4|8|16|32|64},10);
 run((Sc){"everything at once, noise pitch, 100 Hz sine",SINE100,4,36,16,1,1,1|8|16|32|64|128},10);
 run((Sc){"everything at once, noise in",NOISE,2,36,16,1,1,1|8|16|32|64|128},10);
 run((Sc){"silence, everything at once",SILENT,4,36,16,1,1,1|8|16|32|64|128},5);
 run((Sc){"1 kHz sine in, key 24, 16 voices",SINE1K,0,24,16,.2,1,0},5);
 // restart: a used instance after start behaves exactly as a new one (nothing old is heard)
 {U*a=unew(),*b=unew();for(int i=0;i<2048;i++)a->in[i]=1e3*(2*rnd()-1);ufill(a->pit,2048,-.3f);ufill(a->det,256,.5);ufill(a->wid,256,1);a->voices=16;a->mode=MODE;b->mode=MODE;for(int i=0;i<333;i++)ublock(a);
  __NCunison_start(a->self,0);a->last[0]=a->last[1]=a->last[2]=a->last[3]=a->last[4]=-1;int df=0;double pk=0;for(int q=0;q<400;q++){for(int i=0;i<2048;i++)a->in[i]=b->in[i]=sin((q*1024+i/2)*.01)*.5;ufill(b->pit,2048,-.3f);ufill(b->det,256,.5);ufill(b->wid,256,1);b->voices=16;ublock(a);ublock(b);df+=memcmp(a->out,b->out,8192)!=0;for(int i=0;i<2048;i++)pk=fmax(pk,fabs(a->out[i]));}
  printf("restart after loud noise: %d of 400 blocks differ from a new instance, peak %.2f\n",df,pk);bad+=df!=0;
  // bad values in: recovers
  a->in[100]=NAN;a->in[101]=INFINITY;a->pit[50]=NAN;a->det[3]=NAN;a->wid[9]=INFINITY;ublock(a);int nf=0;for(int q=0;q<400;q++){for(int i=0;i<2048;i++)a->in[i]=.1;ufill(a->pit,2048,-.3f);ufill(a->det,256,.5);ufill(a->wid,256,1);ublock(a);if(q==0||q>5)for(int i=0;i<2048;i++)nf+=!isfinite(a->out[i]);}printf("NaN and Inf on every input: %d samples not finite afterwards\n",nf);bad+=nf>0;ufree(a);ufree(b);}
}
int main(){for(MODE=0;MODE<2;MODE++){printf("--- %s\n",MODE?"Chorus":"Unison");all();}
 MODE=0;CYCLES=2;puts("--- Unison, 2 cycles, modes switching");double k[]={0,24,36,60,96};for(int i=0;i<5;i++){char nm[99];sprintf(nm,"key %.0f, its sine, mode at random",k[i]);run((Sc){nm,SINE_AT_PITCH,0,k[i],16,.3,1,32},8);}
 static const char*SN[]={"Original","Planetary","Affliction","Oracle"};CYCLES=1;
 for(STYLE=1;STYLE<4;STYLE++)for(MODE=0;MODE<2;MODE++){printf("--- style %s, %s\n",SN[STYLE],MODE?"Chorus":"Unison");for(int i=0;i<5;i++){char nm[99];for(int v=2;v<17;v+=7){sprintf(nm,"key %.0f, %d voices, detune 100, its sine",k[i],v);run((Sc){nm,SINE_AT_PITCH,0,k[i],v,1,1,0},4);}
  sprintf(nm,"key %.0f, random jumps, 16 voices, det 100",k[i]);run((Sc){nm,SINE100,2,k[i],16,1,1,128},4);}}
 puts(bad?"SAFETY_FAIL":"SAFETY_OK");return bad!=0;}
