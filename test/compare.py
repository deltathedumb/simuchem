import sys,math,re
a=open(sys.argv[1]).read().split('\n');b=open(sys.argv[2]).read().split('\n')
def parse(lines):
  scripts=[];cur=None
  for l in lines:
    if l.startswith('# script'):cur=[];scripts.append((l,cur));continue
    if cur is not None and l.strip():cur.append(l)
  return scripts
A=parse(a);B=parse(b);bad=0;worst=0;errsame=0;errdiff=0
def nums(l):
  return re.findall(r'(\w+)=?(-?[\d.e+-]+|NaN|nan|-nan|inf)',l)
for (ha,la),(hb,lb) in zip(A,B):
  ok=True;msg=''
  da={};db={}
  for L,D in ((la,da),(lb,db)):
    v=None
    for l in L:
      t=l.split()
      if t[0]=='V':v=t[1];
      if t[0] in('V',):
        for kv in t[2:]:
          k,x=kv.split('=');D[(v,k)]=float(x) if x not in('nan','-nan','NaN') else float('nan')
      elif t[0] in('N','S','E','G'):D[(v,t[0]+t[1])]=float(t[2])
      elif t[0]=='O':D[(v,'org')]=float(t[2].split('=')[1])
      elif t[0] in('ERR','PRINTERR'):D[('err',len(D))]=' '.join(t[1:])
  keys=set(da)|set(db)
  for k in keys:
    x=da.get(k,0);y=db.get(k,0)
    if isinstance(x,str) or isinstance(y,str):
      if x!=y: ok=False;msg+=f' {k}:{x!r} vs {y!r}'
      continue
    if math.isnan(x) and math.isnan(y):continue
    tol=1e-6*max(1,abs(x),abs(y)) if k[1] not in('p',) else 1e-6
    if k[1] in ('susp',) : tol=1e-5
    d=abs(x-y)
    # tiny absolute amounts below 1e-9 mmol are noise
    if d>tol and not (abs(x)<1e-9 and abs(y)<1e-9) :
      ok=False;msg+=f' {k}:{x} vs {y}'
  if not ok:
    bad+=1
    if bad<=8:print(ha,msg[:400])
print(f'{len(A)} scripts, {bad} mismatched')
