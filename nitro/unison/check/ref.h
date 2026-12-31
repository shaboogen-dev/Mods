static const double START[17]={0.0,0.751,0.1,0.673,0.714,0.388,0.809,0.145,0.918,0.615,0.689,0.886,0.363,0.772,0.171,0.547,0.507};
static const double NF[8]={0.17,-0.21,0.09,0.24,-0.13,0.19,-0.23,0.05},NS[8]={-0.11,0.15,0.25,-0.18,0.21,-0.07,0.12,-0.24};
typedef struct{int n;double pos[17],l[17],r[17];}Set;
static Set mkset(int n,double w){Set s;memset(&s,0,sizeof s);s.n=n;int P=n/2,odd=n&1;double g=1./n;if(odd)s.l[0]=s.r[0]=sqrt(g);double gap=odd?(P?1./P:0):2./(n-1);for(int p=0;p<P;p++){double x=odd?(p+1)*gap:(p+.5)*gap;int f=2*p+1,o=p==P-1;s.pos[f]=o?-.97:-(x+NF[p]*gap);s.pos[f+1]=o?1:x+NS[p]*gap;double pan=(p%2==0?x:-x)*w;s.l[f]=sqrt(g*(1+pan));s.r[f]=sqrt(g*(1-pan));s.l[f+1]=sqrt(g*(1-pan));s.r[f+1]=sqrt(g*(1+pan));}return s;}
static double blsaw(double p,double inc){p-=floor(p);double v=2*p-1;if(p<inc){double t=p/inc;v-=2*t-t*t-1;}else if(p>1-inc){double t=(p-1)/inc;v-=t*t+2*t+1;}return v;}
