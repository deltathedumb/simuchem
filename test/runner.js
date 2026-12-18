const fs=require('fs');eval(fs.readFileSync(__dirname+'/core_js.js','utf8')+`
const V={},order=[]
const out=[]
function tryit(f){try{f()}catch(e){out.push('ERR '+e.message)}}
for(const line of fs.readFileSync(0,'utf8').split('\\n')){
 const [c,a,b,d,e]=line.trim().split(/\\s+/);if(!c)continue
 if(c=='new'){V[a]=fresh(a,b,+d);if(!order.includes(a))order.push(a)}
 else if(c=='dose')tryit(()=>{let s=JSON.stringify(V[a]);try{dose(V[a],b,+d,+e,25)}catch(x){Object.assign(V[a],JSON.parse(s));throw x}})
 else if(c=='weigh')tryit(()=>{let s=JSON.stringify(V[a]);try{weigh(V[a],b,+d)}catch(x){Object.assign(V[a],JSON.parse(s));throw x}})
 else if(c=='transfer')tryit(()=>{let s=JSON.stringify([V[a],V[b]]);try{transfer(V[a],V[b],+d,e)}catch(x){let [p,q]=JSON.parse(s);for(const k in V[a])if(!(k in p))delete V[a][k];for(const k in V[b])if(!(k in q))delete V[b][k];Object.assign(V[a],p);Object.assign(V[b],q);throw x}})
 else if(c=='run')tryit(()=>{let s=JSON.stringify(order.map(k=>V[k]));try{runFor(order.map(k=>V[k]),+a,425)}catch(x){JSON.parse(s).forEach((p,i)=>{let o=V[order[i]];for(const k in o)if(!(k in p))delete o[k];Object.assign(o,p)});throw x}})
 else if(c=='set'){let x=+d;if(b=='rpm')V[a].rpm=x;else if(b=='target')V[a].target=x;else if(b=='air')V[a].air=!!x}
 else if(c=='evap')tryit(()=>{let s=JSON.stringify(V[a]);try{evaporate(V[a],+b)}catch(x){Object.assign(V[a],JSON.parse(s));throw x}})
 else if(c=='print'){let x=V[a];try{let r=read(x);
  out.push('V '+a+' v='+x.v+' t='+x.t+' p='+(r.p??NaN)+' mass='+r.mass+' ec='+r.ec+' I='+r.I+' q='+x.q+' gas='+x.gas+' susp='+x.susp)
  for(const k of Object.keys(basis))if(x.n[k])out.push('N '+k+' '+x.n[k])
  for(const m of minerals)if(r.s[m.id]>0)out.push('S '+m.id+' '+r.s[m.id])
  for(const k in elSolids)if(x.el?.[k])out.push('E '+k+' '+x.el[k])
  for(const k of ['H2','O2','NO'])if(x.gasOut?.[k])out.push('G '+k+' '+x.gasOut[k])
  if(x.org)out.push('O '+(x.org.kind=='Tol'?2:1)+' v='+x.org.v)
 }catch(e){out.push('PRINTERR '+e.message)}}
 else if(c=='#')out.push(line)
}
console.log(out.join('\\n'))`)
