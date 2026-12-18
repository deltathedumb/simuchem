/* Executes a lab script against the modular C core and prints state, for comparison with the JS model. */
#include "../native/include/vitra.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
const char *vitra_boot(const char *simDir, int safeMode);
const char *vitra_catalog(void);
const char *vitra_error(void);
int vitra_op_index(const char *name);
int vitra_call(int op, double **vs, int nv, const double *P, int np, double *out, int outCap, int *outLen);
extern char vitra_notes[32768];
static Vessel V[26]; static int has[26];
static double outb[200000];
static char cat[1<<20];
static int lookup(const char *kind,const char*id){ /* index of id among catalog lines of a kind */
  int i=0;char key[64];snprintf(key,64,"\n%s\t",kind);char*p=cat;
  while((p=strstr(p,key))){p+=strlen(key);if(!strncmp(p,id,strlen(id))&&p[strlen(id)]=='\t')return i;i++;}
  return -1;}
static int call(const char*op,int nv,int*ids,double*args,int na){
  double*vs[30];double p[64];static Vessel copy[30];
  for(int i=0;i<nv;i++){copy[i]=V[ids[i]];vs[i]=(double*)&copy[i];p[i]=ids[i];}
  memcpy(p+nv,args,na*sizeof(double));
  int ol;int e=vitra_call(vitra_op_index(op),vs,nv,p,nv+na,outb,200000,&ol);
  vitra_notes[0]=0;
  if(e){printf("ERR %s\n",vitra_error());return 1;}
  for(int i=0;i<nv;i++)V[ids[i]]=copy[i];return 0;}
static void pr(int id){
  Vessel*b=&V[id];int ids[1]={id};double a[1]={0};
  if(call("solve",1,ids,a,1)){printf("PRINTERR\n");return;}
  Result*r=(Result*)outb;
  printf("V %c v=%.10g t=%.10g p=%.10g mass=%.10g ec=%.10g I=%.10g q=%.10g gas=%.10g susp=%.10g\n",'A'+id,b->v,b->t,r->p,r->mass,r->ec,r->I,b->q,b->gas,b->susp);
  char*p=strstr(cat,"\nB\t");int k=0;
  while(p&&!strncmp(p,"\nB\t",3)){char nm[32];sscanf(p+3,"%31[^\t]",nm);if(b->n[k])printf("N %s %.10g\n",nm,b->n[k]);k++;p=strchr(p+1,'\n');}
  p=strstr(cat,"\nM\t");k=0;
  while(p&&!strncmp(p,"\nM\t",3)){char nm[32];sscanf(p+3,"%31[^\t]",nm);if(r->s[k]>0)printf("S %s %.10g\n",nm,r->s[k]);k++;p=strchr(p+1,'\n');}
  p=strstr(cat,"\nE\t");k=0;
  while(p&&!strncmp(p,"\nE\t",3)){char nm[32];sscanf(p+3,"%31[^\t]",nm);if(b->el[k])printf("E %s %.10g\n",nm,b->el[k]);k++;p=strchr(p+1,'\n');}
  p=strstr(cat,"\nG\t");k=0;
  while(p&&!strncmp(p,"\nG\t",3)){char nm[32];sscanf(p+3,"%31[^\t]",nm);if(b->gasOut[k])printf("G %s %.10g\n",nm,b->gasOut[k]);k++;p=strchr(p+1,'\n');}
  if(b->orgKind)printf("O %g v=%.10g\n",b->orgKind,b->orgV);}
int main(int argc,char**argv){
  const char*err=vitra_boot(argc>1?argv[1]:"../build/sim",0);if(err){fprintf(stderr,"%s\n",err);return 1;}
  cat[0]='\n';strcpy(cat+1,vitra_catalog());
  char line[512];
  while(fgets(line,sizeof line,stdin)){
    char c[32],a[32],bb[32],d[32],e[32];int n=sscanf(line,"%31s %31s %31s %31s %31s",c,a,bb,d,e);if(n<1)continue;int A=a[0]-'A';
    if(!strcmp(c,"new")){memset(&V[A],0,sizeof V[A]);V[A].type=lookup("T",bb);V[A].cap=atof(d);V[A].t=25;V[A].target=NAN;has[A]=1;}
    else if(!strcmp(c,"dose")){int ids[1]={A};double args[4]={lookup("R",bb),atof(d),atof(e),25};call("dose",1,ids,args,4);}
    else if(!strcmp(c,"weigh")){int ids[1]={A};double args[2]={lookup("R",bb),atof(d)};call("weigh",1,ids,args,2);}
    else if(!strcmp(c,"transfer")){int ids[2]={A,bb[0]-'A'};double args[3]={atof(d),!strcmp(e,"mix")?0:!strcmp(e,"clear")?1:2,1};call("transfer",2,ids,args,3);}
    else if(!strcmp(c,"run")){int ids[26],nv=0;for(int i=0;i<26;i++)if(has[i])ids[nv++]=i;double args[7]={nv,0,atof(a),425,0,0,1};call("timedRun",nv,ids,args,7);}
    else if(!strcmp(c,"set")){Vessel*b=&V[A];double x=atof(d);if(!strcmp(bb,"rpm"))b->rpm=x;else if(!strcmp(bb,"target"))b->target=x;else if(!strcmp(bb,"air"))b->air=x;}
    else if(!strcmp(c,"evap")){int ids[1]={A};double args[2]={atof(bb),0};call("evaporate",1,ids,args,2);}
    else if(!strcmp(c,"print"))pr(A);
    else if(!strcmp(c,"#"))printf("%s",line);}
}
