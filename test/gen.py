import random,sys,json
seed=int(sys.argv[1]);n=int(sys.argv[2]);random.seed(seed);S=json.load(open('stocks.json'))
for s in range(n):
  print('# script',s)
  print('new A beaker 250');print('new B flask 250');print('new C beaker 250')
  for j in range(random.randint(2,6)):
    r=random.random();v=random.choice('ABC')
    if r<.55:
      i,mx=random.choice(S['liq']);print('dose',v,i,round(random.uniform(1,40),2),round(mx*random.uniform(.02,1),4))
    elif r<.65: print('weigh',v,random.choice(S['met']),round(random.uniform(5,300),1))
    elif r<.72: print('weigh',v,random.choice(S['pow']),round(random.uniform(5,800),1))
    elif r<.82: w=random.choice('ABC');print('transfer',v,w if w!=v else 'C' if v!='C' else 'A',round(random.uniform(1,30),2),random.choice(['mix','clear','decant']))
    elif r<.9: k=random.choice(['rpm','target','air']);print('set',v,k,{'rpm':random.choice([0,300,900]),'target':random.choice([15,40,60,80]),'air':random.choice([0,1])}[k])
    else: print('run',random.choice([5,60,600]))
  for v in 'ABC':print('print',v)
