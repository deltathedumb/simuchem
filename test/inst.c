#include "../native/include/vitra.h"
#include <stdio.h>
#include <string.h>
const char *vitra_boot(const char *, int); const char *vitra_catalog(void); const char *vitra_error(void);
int vitra_op_index(const char *); int vitra_call(int, double **, int, const double *, int, double *, int, int *);
static double out[200000]; static char cat[1<<20];
static int idx(const char*kind,const char*id){int i=0;char key[64];snprintf(key,64,"\n%s\t",kind);char*p=cat;while((p=strstr(p,key))){p+=strlen(key);if(!strncmp(p,id,strlen(id))&&p[strlen(id)]=='\t')return i;i++;}return -1;}
static void fresh(Vessel*v,const char*t,double cap){memset(v,0,sizeof*v);v->type=idx("T",t);v->cap=cap;v->t=25;v->target=NAN;}
static int op(const char*name,int nv,Vessel**vs,double*p,int np){double P[80];for(int i=0;i<nv;i++)P[i]=i;memcpy(P+nv,p,np*sizeof(double));int ol;
 if(vitra_call(vitra_op_index(name),(double**)vs,nv,P,nv+np,out,200000,&ol)){printf("ERR %s\n",vitra_error());return -1;}return ol;}
static void dose(Vessel*v,const char*r,double vol,double M){double p[4]={idx("R",r),vol,M,25};op("dose",1,&v,p,4);}
int main(){vitra_boot("../build/sim",0);cat[0]='\n';strcpy(cat+1,vitra_catalog());
 Vessel A,B; Vessel*vs[3];
 fresh(&A,"beaker",250);dose(&A,"HCl",25,.1);{double p[6]={idx("R","NaOH"),.1,30,.5,25,0};vs[0]=&A;int n=op("titrate",1,vs,p,6);printf("titrate best=%.8g slope=%.8g pts=%g p30=%.8g\n",out[1],out[2],out[0],out[3+(int)(out[0]-1)*13+2]);(void)n;}
 fresh(&A,"beaker",250);fresh(&B,"flask",250);dose(&A,"HCl",50,.1);dose(&B,"NaOH",50,.1);vs[0]=&A;vs[1]=&B;{double p[11]={0,-1,0,50,20,.4,25,2,10,120,0};op("calorimetry",2,vs,p,11);printf("cal q=%.8g T=%.8g leak=%.8g\n",out[0],out[4],out[3]);}
 fresh(&A,"round",250);fresh(&B,"flask",250);dose(&A,"Et",100,2);vs[0]=&A;vs[1]=&B;{double p[8]={400,220,.7,.45,1,1,15,65};op("heatRun",2,vs,p,8);printf("still collected=%.8g removed=%.8g etOut=%.8g Bv=%.8g\n",out[2],out[3],out[5],B.v);}
 fresh(&A,"funnel",125);dose(&A,"Bz",25,.005);dose(&A,"Caf",25,.005);vs[0]=&A;{double p[1]={10};op("addSolvent",1,vs,p,1);double q[2]={60,.1};op("extract",1,vs,q,2);printf("oct Bz=%.8g Caf=%.8g\n",out[1],out[13]);}
 fresh(&A,"funnel",250);dose(&A,"Bz",100,.01);{double p[4]={idx("R","Tol"),10,9.36,25};vs[0]=&A;op("dose",1,vs,p,4);double q[2]={60,.1};op("extract",1,vs,q,2);printf("tol Bz=%.8g orgV=%.8g v=%.8g\n",out[1],A.orgV,A.v);}
 fresh(&A,"beaker",250);dose(&A,"Bz",10,.001);dose(&A,"Van",10,.001);dose(&A,"MP",10,.001);dose(&A,"Caf",10,.001);vs[0]=&A;{double p[13]={150,4.6,5,1,15,75,10,3,15,10,260,1,1};op("lcRun",1,vs,p,13);printf("lc t0=%.8g N=%.8g P=%.8g", out[0],out[1],out[2]);for(int i=0;i<(int)out[3];i++)printf(" [%g tr=%.8g sd=%.8g]",out[4+i*7],out[5+i*7],out[6+i*7]);printf("\n");}
 fresh(&A,"beaker",250);fresh(&B,"flask",250);dose(&A,"ZnSO4",100,.1);dose(&B,"CuSO4",100,.1);vs[0]=&A;vs[1]=&B;{double p[7]={idx("L","Zn"),idx("L","Cu"),20,5,600,65,66};op("cellRun",2,vs,p,7);printf("cell E0=%.8g Q=%.8g mg=%.8g\n",out[0],out[1],out[5]);}
 fresh(&A,"cell",4);dose(&A,"FeNit",2,.002);dose(&A,"HNO3",.1,.5);dose(&A,"KSCN",.03,.01);vs[0]=&A;{double p[3]={447,1,0};op("optics",1,vs,p,3);printf("optics A=%.8g peak=%g\n",out[0],out[2]);op("shade",1,vs,p,0);printf("shade %g %g %g %.6g\n",out[0],out[1],out[2],out[3]);}
 {double p[6]={idx("MT","bulb"),10,20,10,.1,34515234};op("replicate",0,vs,p,6);printf("rep mean=%.10g sd=%.10g seed=%.10g\n",out[1],out[3],out[0]);}
 return 0;}
