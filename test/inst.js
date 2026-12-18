// Chemical basis = analytical components in mmol. Hydrogen is set by electroneutrality.
// log formation constants in base 10, enthalpy in kJ/mol, limiting ionic conductivity in S cm²/mol.
const basis={Tol:['Toluene',0,0],Fru:['Fructose',0,0],Et:['Ethanol',0,0],
 H:['H⁺',1,349.65],Na:['Na⁺',1,50.1],K:['K⁺',1,73.5],Li:['Li⁺',1,38.7],
 Ca:['Ca²⁺',2,119],Mg:['Mg²⁺',2,106.1],Sr:['Sr²⁺',2,119],Ba:['Ba²⁺',2,127.2],
 Cu:['Cu²⁺',2,107],Ag:['Ag⁺',1,61.9],Zn:['Zn²⁺',2,105.6],Al:['Al³⁺',3,189],
 Fe:['Fe²⁺',2,108],Fe3:['Fe³⁺',3,204],Mn:['Mn²⁺',2,107],
 Cl:['Cl⁻',-1,76.35],Br:['Br⁻',-1,78.1],I:['I⁻',-1,76.8],NO3:['NO₃⁻',-1,71.45],
 SO4:['SO₄²⁻',-2,160],C:['CO₃²⁻',-2,138.6],N:['NH₃',0,0],P:['PO₄³⁻',-3,207],
 Ac:['CH₃COO⁻',-1,40.9],Cit:['Cit³⁻',-3,210],Lac:['Lac⁻',-1,38.8],
 Fm:['HCOO⁻',-1,54.6],B:['B(OH)₄⁻',-1,44],Tart:['Tar²⁻',-2,109],
 SCN:['SCN⁻',-1,66],Glc:['Glucose',0,0],Suc:['Sucrose',0,0],Urea:['Urea',0,0],
 Gly:['Gly⁻',-1,40],Ox:['C₂O₄²⁻',-2,148]
}
const aq=[],minerals=[],stock={},indicators={}
function species(id,label,nu,logK=0,dh=0,lambda){
 let z=Object.keys(nu).reduce((s,k)=>s+nu[k]*basis[k][1],0)
 aq.push({id,label,nu,logK,dh,z,lambda:lambda??(45*Math.abs(z))})
}
for(let [id,[label,z,lambda]] of Object.entries(basis))species(id,label,{[id]:1},0,0,lambda)
species('OH','OH⁻',{H:-1},-14,55.91,198.5)
function acid(key,rows){
 let k=0,h=0
 rows.forEach(([id,name,pKa,dh=0,l],i)=>species(id,name,{[key]:1,H:i+1},k+=pKa,h+=dh,l))
}
acid('C',[['HC','HCO₃⁻',10.329,-14.9,44.5],['CO2','CO₂*',6.352,-9.11]])
acid('P',[['HP','HPO₄²⁻',12.346,-14.77,114],['H2P','H₂PO₄⁻',7.207,-4.14,33],['H3P','H₃PO₄',2.148,8]])
acid('SO4',[['HSO4','HSO₄⁻',1.988,16.11,50]])
acid('N',[['NH4','NH₄⁺',9.252,-52.22,73.5]])
acid('Ac',[['HAc','CH₃COOH',4.756,.4]])
acid('Cit',[['HCit','HCit²⁻',6.4],['H2Cit','H₂Cit⁻',4.76],['H3Cit','H₃Cit',3.13]])
acid('Lac',[['HLac','Lactic acid',3.86]])
acid('Tart',[['HTart','HTar⁻',4.34],['H2Tart','Tartaric acid',3.04]])
acid('Fm',[['HFm','HCOOH',3.75]])
acid('B',[['HB','B(OH)₃',9.24,-13.49]])
acid('Gly',[['HGly','Glycine',9.6],['H2Gly','GlyH⁺',2.34]])
acid('Ox',[['HOx','HC₂O₄⁻',4.27],['H2Ox','H₂C₂O₄',1.25]])
const sub=n=>String(n).replace(/\d/g,d=>'₀₁₂₃₄₅₆₇₈₉'[d])
const sup=z=>z?(Math.abs(z)>1?'⁰¹²³⁴⁵⁶⁷⁸⁹'[Math.abs(z)]:'')+(z>0?'⁺':'⁻'):''
function ligand(m,l,tag,logs,hs=[]){
 logs.forEach((k,i)=>{
  let count=i+1,z=basis[m][1]+count*(l=='OH'?-1:basis[l][1])
  species(m+l+count,m.replace('3','')+(count>1?'('+tag+')'+sub(count):tag)+sup(z),{[m]:1,[l=='OH'?'H':l]:l=='OH'?-count:count},k,hs[i]||0)
 })
}
for(let [m,ks,hs] of [
 ['Cu',[-7.95,-13.68,-26.9,-39.6]],['Ca',[-12.78]],['Mg',[-11.44],[66.75]],
 ['Fe',[-9.5],[55.23]],['Fe3',[-2.19,-5.67,-12.56,-21.6],[43.51,71.55,103.76,133.47]],
 ['Zn',[-8.96,-16.9,-28.4,-41.2],[56.07]],['Al',[-5,-10.1,-16.9,-22.7],[48.08,112.55,166.9,176.99]],
 ['Mn',[-10.59]],['Sr',[-13.29]],['Ba',[-13.47]]
])ligand(m,'OH','OH',ks,hs)
for(let [m,ks] of [['Cu',[4.04,7.47,10.27,11.75]],['Ag',[3.31,7.22]],['Zn',[2.21,4.5,6.86,8.89]]])ligand(m,'N','NH₃',ks)
for(let [m,ks] of [['Cu',[.4]],['Fe3',[1.48,2.13]],['Zn',[.43,.61,.5,.2]],['Ag',[3.3,5.25]]])ligand(m,'Cl','Cl',ks)
for(let [m,k,h] of [['Na',.7,4.69],['K',.85,9.41],['Ca',2.3,6.9],['Mg',2.37,19.04],['Fe',2.25,13.51],['Cu',2.31,5.1],['Zn',2.37,5.69],['Mn',2.25],['Sr',2.29],['Ba',2.7]])ligand(m,'SO4','SO₄',[k],[h])
ligand('Fe3','SO4','SO₄',[4.04,5.38],[16.36,19.25])
ligand('Al','SO4','SO₄',[3.5,5],[9.58,13.01])
for(let [m,ks] of [['Ca',[1.18]],['Mg',[1.27]],['Cu',[2.22,3.63]],['Fe',[1.4]],['Zn',[1.57]]])ligand(m,'Ac','Ac',ks)
for(let [m,k,h] of [['Ca',3.224,14.83],['Mg',2.98,11.35],['Na',1.27,37.28],['Fe',4.38],['Zn',5.3],['Cu',6.73]])ligand(m,'C','CO₃',[k],[h])
for(let [m,k,h] of [['Ca',11.435,-3.64],['Mg',11.399,-11.6],['Na',10.079,-14.9]])species(m+'HC',m+'HCO₃'+sup(basis[m][1]-1),{[m]:1,H:1,C:1},k,h)
for(let [m,a,b,c] of [['Ca',6.459,2.739,1.408],['Mg',6.589,2.87,1.513]]){
 species(m+'P',m+'PO₄⁻',{[m]:1,P:1},a)
 species(m+'HP',m+'HPO₄',{[m]:1,P:1,H:1},b+12.346)
 species(m+'H2P',m+'H₂PO₄⁺',{[m]:1,P:1,H:2},c+19.553)
}
species('FeSCN','FeSCN²⁺',{Fe3:1,SCN:1},2.95)
// Expansion: heavy metals, chromium, redox titrants, sulfide, fluoride and chelators.
function addBasis(id,label,z,lambda){basis[id]=[label,z,lambda];species(id,label,{[id]:1},0,0,lambda)}
for(let [id,label,z,l] of [['Pb','Pb²⁺',2,139.5],['Ni','Ni²⁺',2,108],['Co','Co²⁺',2,110],['Cr','Cr³⁺',3,201],
 ['Cr6','CrO₄²⁻',-2,170],['MnO4','MnO₄⁻',-1,61.3],['I2','I₂',0,0],['IO3','IO₃⁻',-1,40.5],['S2O3','S₂O₃²⁻',-2,170],
 ['S4O6','S₄O₆²⁻',-2,165],['H2O2','H₂O₂',0,0],['S','S²⁻',-2,160],['F','F⁻',-1,55.4],['EDTA','Y⁴⁻ (EDTA)',-4,140],['EBT','In³⁻ (EBT)',-3,90]])addBasis(id,label,z,l)
acid('S',[['HS','HS⁻',12.918,-49.4,65],['H2S','H₂S',7.02,-22.2]])
acid('F',[['HF','HF',3.17,13.3]])
acid('EDTA',[['HEDTA','HY³⁻',10.17,-23.2],['H2EDTA','H₂Y²⁻',6.11,-18],['H3EDTA','H₃Y⁻',2.69],['H4EDTA','H₄Y',2]])
acid('EBT',[['HEBT','HIn²⁻ (EBT)',11.6],['H2EBT','H₂In⁻ (EBT)',6.3]])
acid('Cr6',[['HCr6','HCrO₄⁻',6.51,2.9]])
acid('IO3',[['HIO3','HIO₃',.79]])
acid('S2O3',[['HS2O3','HS₂O₃⁻',1.6]])
species('Cr2O7','Cr₂O₇²⁻',{Cr6:2,H:2},14.56,-15)
species('I3','I₃⁻',{I2:1,I:1},2.87,-17)
species('HO2','HO₂⁻',{H2O2:1,H:-1},-11.65,34)
for(let [m,ks] of [['Pb',[-7.71,-17.12,-28.06]],['Ni',[-9.86,-19,-30]],['Co',[-9.65,-18.8,-31.5]],['Cr',[-3.57,-9.84,-16.19,-27.65]]])ligand(m,'OH','OH',ks)
for(let [m,ks] of [['Ni',[2.8,5.04,6.77,7.96,8.71,8.74]],['Co',[2.11,3.74,4.79,5.55,5.73,5.11]]])ligand(m,'N','NH₃',ks)
for(let [m,ks] of [['Pb',[1.6,1.8,1.7]],['Ni',[.4]],['Co',[.54]]])ligand(m,'Cl','Cl',ks)
for(let [m,k] of [['Pb',2.75],['Ni',2.3],['Co',2.36]])ligand(m,'SO4','SO₄',[k])
ligand('Pb','Ac','Ac',[2.52,4])
ligand('Ag','S2O3','S₂O₃',[8.82,13.46])
for(let [m,ks] of [['Al',[6.11,11.12,15,17.74]],['Fe3',[5.28,9.3,12.06]],['Mg',[1.82]],['Ca',[.94]]])ligand(m,'F','F',ks)
for(let [m,k] of [['Ca',10.65],['Mg',8.79],['Sr',8.73],['Ba',7.86],['Mn',13.89],['Fe',14.3],['Fe3',25.1],['Co',16.45],['Ni',18.4],['Cu',18.78],['Zn',16.5],['Pb',18],['Al',16.4]])
 species(m+'EDTA',m.replace('3','')+'Y'+sup(basis[m][1]-4),{[m]:1,EDTA:1},k)
for(let [m,k] of [['Mg',7],['Ca',5.4]])species(m+'EBT',m+'In⁻ (EBT)',{[m]:1,EBT:1},k)
function solid(id,label,nu,logK,mw,color='#f4f7ee',dh=0,oh=0){
 minerals.push({id,label,nu,logK,mw,color,dh,oh})
}
function hydrox(m,n,logK,mw,color,dh=0){
 solid(m+'Hyd',m.replace('3','')+'(OH)'+sub(n),{[m]:1,H:-n},logK,mw,color,dh,n)
}
hydrox('Cu',2,-19.658,97.56,'#48c5ff')
hydrox('Ca',2,-5.26,74.09)
hydrox('Mg',2,-11.25,58.32)
hydrox('Fe',2,-16.31,89.86,'#87ad94')
hydrox('Zn',2,-16.52,99.39)
hydrox('Mn',2,-12.8,88.95,'#f0d9c9')
solid('AlHyd','Al(OH)₃',{Al:1,H:-3},10.8,78,undefined,-110.88)
solid('Fe3Hyd','Fe(OH)₃',{Fe3:1,H:-3},4.89,106.87,'#bd6238')
solid('AgO','Ag₂O',{Ag:2,H:-2},-15.42,231.74,'#6e4832',0,2)
for(let [m,k,mw,color,h] of [['Ca',-8.48,100.087,undefined,-9.61],['Mg',-5.17,84.31],['Cu',-9.6,123.55,'#46cfa9'],['Sr',-9.27,147.63],['Fe',-10.89,115.85,'#aebf95'],['Zn',-10,125.39],['Ba',-8.562,197.34],['Mn',-11.13,114.95,'#efb1ad']])solid(m+'C',m+'CO₃',{[m]:1,C:1},k,mw,color,h)
solid('AgC','Ag₂CO₃',{Ag:2,C:1},-11.07,275.75,'#ffe585')
solid('AgCl','AgCl',{Ag:1,Cl:1},-9.752,143.32,undefined,65.5)
solid('AgBr','AgBr',{Ag:1,Br:1},-12.27,187.77,'#fff1bd')
solid('AgI','AgI',{Ag:1,I:1},-16.08,234.77,'#ffe049')
solid('AgSCN','AgSCN',{Ag:1,SCN:1},-11.98,165.95)
solid('AgS','Ag₂SO₄',{Ag:2,SO4:1},-4.92,311.8)
solid('Gypsum','CaSO₄·2H₂O',{Ca:1,SO4:1},-4.58,172.17,undefined,-.456)
solid('Barite','BaSO₄',{Ba:1,SO4:1},-9.97,233.39,undefined,26.57)
solid('Celestite','SrSO₄',{Sr:1,SO4:1},-6.63,183.68,undefined,-4.34)
solid('CaOx','CaC₂O₄·H₂O',{Ca:1,Ox:1},-8.64,146.11)
solid('AgP','Ag₃PO₄',{Ag:3,P:1},-16.05,418.58,'#ffe658')
for(let [m,k,mw,col] of [['Ca',-32.68,310.18],['Mg',-23.98,262.86],['Cu',-36.85,380.58,'#63d7ee'],['Zn',-32.04,386.08]])solid(m+'Psolid',m+'₃(PO₄)₂',{[m]:3,P:2},k,mw,col)
solid('AlP','AlPO₄',{Al:1,P:1},-20,121.95)
solid('FeP','FePO₄',{Fe3:1,P:1},-21.95,150.82,'#f8e69c')
solid('Struvite','MgNH₄PO₄·6H₂O',{Mg:1,N:1,H:1,P:1},-13.26-9.252,245.41)
hydrox('Pb',2,-19.85,241.21)
hydrox('Ni',2,-17.2,92.71,'#7fbf7a')
hydrox('Co',2,-15.7,92.95,'#d98a9a')
hydrox('Cr',3,-32.24,103.02,'#6f8f6a')
for(let [id,label,nu,k,mw,color,dh] of [
 ['PbCl2','PbCl₂',{Pb:1,Cl:2},-4.78,278.1,undefined,26],['PbBr2','PbBr₂',{Pb:1,Br:2},-5.3,367],
 ['PbI2','PbI₂',{Pb:1,I:2},-8.1,461,'#ffd629',46],['PbSO4','PbSO₄',{Pb:1,SO4:1},-7.79,303.26],
 ['PbCO3','PbCO₃',{Pb:1,C:1},-13.13,267.21],['PbCrO4','PbCrO₄',{Pb:1,Cr6:1},-12.6,323.19,'#ffcf1a'],
 ['BaCrO4','BaCrO₄',{Ba:1,Cr6:1},-9.67,253.32,'#fff06a'],['AgCrO4','Ag₂CrO₄',{Ag:2,Cr6:1},-11.92,331.73,'#a83c25'],
 ['NiCO3','NiCO₃',{Ni:1,C:1},-6.87,118.7,'#9fd39a'],['CoCO3','CoCO₃',{Co:1,C:1},-9.98,118.94,'#e7a0b5'],
 ['CuS','CuS',{Cu:1,S:1},-36.1,95.61,'#1d1d1f'],['ZnS','ZnS',{Zn:1,S:1},-24.7,97.47,'#f2f2ea'],
 ['PbS','PbS',{Pb:1,S:1},-27.5,239.27,'#1a1a1c'],['FeS','FeS',{Fe:1,S:1},-18.1,87.91,'#25272a'],
 ['AgS2','Ag₂S',{Ag:2,S:1},-50.1,247.8,'#151516'],['MnS','MnS',{Mn:1,S:1},-13.5,87,'#e7b9a8'],
 ['NiS','NiS',{Ni:1,S:1},-19.4,90.76,'#202022'],['CoS','CoS',{Co:1,S:1},-21.3,91,'#1f1f22'],
 ['CaF2','CaF₂',{Ca:1,F:2},-10.5,78.07],['MgF2','MgF₂',{Mg:1,F:2},-8.18,62.3],['SrF2','SrF₂',{Sr:1,F:2},-8.54,125.62],
 ['BaF2','BaF₂',{Ba:1,F:2},-5.76,175.32],['PbF2','PbF₂',{Pb:1,F:2},-7.44,245.2]
])solid(id,label,nu,k,mw,color,dh||0)
// Empirical solubility curves, grams per 100 g water, in steps of 10 °C. Single salt approximation.
function curve(id,label,nu,mw,points){
 solid(id,label,nu,0,mw)
 minerals.at(-1).points=points
}
curve('Niter','KNO₃',{K:1,NO3:1},101.103,[13.3,20.9,31.6,45.8,63.9,85.5,110,138,169,202,246])
curve('Halite','NaCl',{Na:1,Cl:1},58.44,[35.7,35.8,36,36.3,36.6,37,37.3,37.8,38.4,39,39.8])
curve('Sylvite','KCl',{K:1,Cl:1},74.55,[27.6,31,34,37,40,42.6,45.5,48.3,51.1,54,56.7])
curve('AmmNit','NH₄NO₃',{N:1,H:1,NO3:1},80.043,[118.3,150,192,242,297,344,421,499,580,740,871])
// The basis is NH₃ + H⁺, so the curve's NH₄⁺·NO₃⁻ product is shifted by the NH₄⁺ formation constant.
minerals.at(-1).ions=2;minerals.at(-1).shift='NH4'
curve('Sugar','C₁₂H₂₂O₁₁',{Suc:1},342.3,[179,190,204,220,238,260,287,321,362,416,487])
const byID=rows=>Object.fromEntries(rows.map(x=>[x.id,x]))
const phases=byID(minerals),ions=byID(aq)
// Stock recipes encode component counts per formula unit, omitting spectator water.
function reagent(id,name,formula,g,n,mw,powder=false,hue=null,max=1){
 stock[id]={id,name,formula,g,n,mw,powder,hue,max}
}
reagent('water','Deionized water','H₂O','Solvents',{},18.015,false,'#a3dfff',0)
reagent('Tol','Toluene','C₇H₈','Solvents',{Tol:1},92.1384,false,'#c5dbfa',9.36)
reagent('CuSO4','Copper(II) sulfate','CuSO₄','Salts',{Cu:1,SO4:1},159.61,true,'#22b6fe')
reagent('NaOH','Sodium hydroxide','NaOH','Bases',{Na:1},40,false,'#bc9cff',6)
reagent('HCl','Hydrochloric acid','HCl','Acids',{Cl:1},36.46,false,'#ff796d',6)
reagent('HAc','Acetic acid','CH₃COOH','Acids',{Ac:1},60.052)
reagent('NH3','Ammonia','NH₃','Bases',{N:1},17.031,false,null,6)
reagent('Na2CO3','Sodium carbonate','Na₂CO₃','Bases',{Na:2,C:1},105.99,true)
reagent('CaCl2','Calcium chloride','CaCl₂','Salts',{Ca:1,Cl:2},110.98,true)
reagent('AgNO3','Silver nitrate','AgNO₃','Salts',{Ag:1,NO3:1},169.87,true)
reagent('NaCl','Sodium chloride','NaCl','Salts',{Na:1,Cl:1},58.44,true)
reagent('KOH','Potassium hydroxide','KOH','Bases',{K:1},56.11,false,null,6)
reagent('LiOH','Lithium hydroxide','LiOH','Bases',{Li:1},23.95)
reagent('HNO3','Nitric acid','HNO₃','Acids',{NO3:1},63.01,false,null,6)
reagent('H2SO4','Sulfuric acid','H₂SO₄','Acids',{SO4:1},98.079,false,null,3)
reagent('H3PO4','Phosphoric acid','H₃PO₄','Acids',{P:1},97.994)
reagent('H3Cit','Citric acid','C₆H₈O₇','Acids',{Cit:1},192.12,true)
reagent('H2Tart','Tartaric acid','C₄H₆O₆','Acids',{Tart:1},150.09,true)
reagent('HLac','Lactic acid','C₃H₆O₃','Acids',{Lac:1},90.08)
reagent('HCOOH','Formic acid','HCOOH','Acids',{Fm:1},46.025)
reagent('Boric','Boric acid','B(OH)₃','Acids',{B:1},61.83,true,null,.5)
reagent('H2Ox','Oxalic acid','H₂C₂O₄','Acids',{Ox:1},90.03,true,null,.5)
reagent('CO2','Carbonated water','CO₂*','Solvents',{C:1},44.01,false,'#aee0ed',.1)
reagent('Gly','Glycine','C₂H₅NO₂','Organics',{Gly:1},75.07,true)
reagent('Glc','Glucose','C₆H₁₂O₆','Organics',{Glc:1},180.16,true)
reagent('Suc','Sucrose','C₁₂H₂₂O₁₁','Organics',{Suc:1},342.3,true)
reagent('Urea','Urea','CO(NH₂)₂','Organics',{Urea:1},60.06,true)
for(let args of [
 ['MgCl2','Magnesium chloride','MgCl₂',{Mg:1,Cl:2},95.21],
 ['NaAc','Sodium acetate','CH₃COONa',{Na:1,Ac:1},82.034],
 ['KAc','Potassium acetate','CH₃COOK',{K:1,Ac:1},98.14],
 ['NaHCO3','Sodium bicarbonate','NaHCO₃',{Na:1,C:1},84.01],
 ['NH4Cl','Ammonium chloride','NH₄Cl',{N:1,Cl:1},53.49],
 ['NH4NO3','Ammonium nitrate','NH₄NO₃',{N:1,NO3:1},80.043,null,5],
 ['AmmS','Ammonium sulfate','(NH₄)₂SO₄',{N:2,SO4:1},132.14],
 ['KNO3','Potassium nitrate','KNO₃',{K:1,NO3:1},101.103],
 ['NaNO3','Sodium nitrate','NaNO₃',{Na:1,NO3:1},84.995],
 ['CuNit','Copper(II) nitrate','Cu(NO₃)₂',{Cu:1,NO3:2},187.56,'#41acff'],
 ['CuCl2','Copper(II) chloride','CuCl₂',{Cu:1,Cl:2},134.45,'#61dbc5'],
 ['CaNit','Calcium nitrate','Ca(NO₃)₂',{Ca:1,NO3:2},164.09],
 ['KCl','Potassium chloride','KCl',{K:1,Cl:1},74.55],
 ['LiCl','Lithium chloride','LiCl',{Li:1,Cl:1},42.39],
 ['KBr','Potassium bromide','KBr',{K:1,Br:1},119],
 ['KI','Potassium iodide','KI',{K:1,I:1},166],
 ['Na2SO4','Sodium sulfate','Na₂SO₄',{Na:2,SO4:1},142.04],
 ['K2SO4','Potassium sulfate','K₂SO₄',{K:2,SO4:1},174.26,null,.5],
 ['MgSO4','Magnesium sulfate','MgSO₄',{Mg:1,SO4:1},120.37],
 ['ZnSO4','Zinc sulfate','ZnSO₄',{Zn:1,SO4:1},161.44],
 ['ZnCl2','Zinc chloride','ZnCl₂',{Zn:1,Cl:2},136.32],
 ['SrCl2','Strontium chloride','SrCl₂',{Sr:1,Cl:2},158.53],
 ['BaCl2','Barium chloride','BaCl₂',{Ba:1,Cl:2},208.23],
 ['FeSO4','Iron(II) sulfate','FeSO₄',{Fe:1,SO4:1},151.91,'#94d9aa'],
 ['FeCl3','Iron(III) chloride','FeCl₃',{Fe3:1,Cl:3},162.2,'#f7aa48'],
 ['FeNit','Iron(III) nitrate','Fe(NO₃)₃',{Fe3:1,NO3:3},241.86,'#ffc34f'],
 ['AlCl3','Aluminum chloride','AlCl₃',{Al:1,Cl:3},133.34],
 ['AlS','Aluminum sulfate','Al₂(SO₄)₃',{Al:2,SO4:3},342.15],
 ['MnSO4','Manganese(II) sulfate','MnSO₄',{Mn:1,SO4:1},151,'#f4b4bc'],
 ['KSCN','Potassium thiocyanate','KSCN',{K:1,SCN:1},97.18],
 ['NaH2P','Sodium dihydrogen phosphate','NaH₂PO₄',{Na:1,P:1},119.98],
 ['Na2HP','Disodium hydrogen phosphate','Na₂HPO₄',{Na:2,P:1},141.96,null,.35],
 ['Na3P','Trisodium phosphate','Na₃PO₄',{Na:3,P:1},163.94,null,.4],
 ['KH2P','Potassium dihydrogen phosphate','KH₂PO₄',{K:1,P:1},136.09],
 ['K2HP','Dipotassium hydrogen phosphate','K₂HPO₄',{K:2,P:1},174.18],
 ['NaCit','Trisodium citrate','Na₃C₆H₅O₇',{Na:3,Cit:1},258.07],
 ['NaFm','Sodium formate','HCOONa',{Na:1,Fm:1},68.01],
 ['NaLac','Sodium lactate','NaC₃H₅O₃',{Na:1,Lac:1},112.06],
 ['NaOx','Sodium oxalate','Na₂C₂O₄',{Na:2,Ox:1},134,null,.2],
 ['NaHS','Sodium bisulfate','NaHSO₄',{Na:1,SO4:1},120.06],
 ['K2CO3','Potassium carbonate','K₂CO₃',{K:2,C:1},138.21]
]){
 let [id,name,f,n,m,hue,max]=args
 reagent(id,name,f,'Salts',n,m,true,hue,max)
}
for(let [id,name,f,n,m,hue,max,g='Salts'] of [
 ['PbNit','Lead(II) nitrate','Pb(NO₃)₂',{Pb:1,NO3:2},331.2,null,1],['PbAc','Lead(II) acetate','Pb(CH₃COO)₂',{Pb:1,Ac:2},325.29,null,1],
 ['NiSO4','Nickel(II) sulfate','NiSO₄',{Ni:1,SO4:1},154.75,'#7ed99a',1],['NiCl2','Nickel(II) chloride','NiCl₂',{Ni:1,Cl:2},129.6,'#7ed99a',1],
 ['CoCl2','Cobalt(II) chloride','CoCl₂',{Co:1,Cl:2},129.84,'#f08bb0',1],['CoNit','Cobalt(II) nitrate','Co(NO₃)₂',{Co:1,NO3:2},182.94,'#f08bb0',1],
 ['CrNit','Chromium(III) nitrate','Cr(NO₃)₃',{Cr:1,NO3:3},238.01,'#8a7fd6',.5],['FeCl2','Iron(II) chloride','FeCl₂',{Fe:1,Cl:2},126.75,'#94d9aa',1],
 ['ZnNit','Zinc nitrate','Zn(NO₃)₂',{Zn:1,NO3:2},189.36,null,1],['BaNit','Barium nitrate','Ba(NO₃)₂',{Ba:1,NO3:2},261.34,null,.3],
 ['Na2S','Sodium sulfide','Na₂S',{Na:2,S:1},78.04,'#f0e68c',.5],['NaF','Sodium fluoride','NaF',{Na:1,F:1},41.99,null,.9],
 ['Na2EDTA','Disodium EDTA','Na₂H₂Y',{Na:2,EDTA:1},336.2,null,.25],
 ['K2CrO4','Potassium chromate','K₂CrO₄',{K:2,Cr6:1},194.19,'#ffd23f',1,'Redox'],
 ['K2Cr2O7','Potassium dichromate','K₂Cr₂O₇',{K:2,Cr6:2},294.18,'#ff8a2a',.4,'Redox'],
 ['KMnO4','Potassium permanganate','KMnO₄',{K:1,MnO4:1},158.03,'#b23ad6',.2,'Redox'],
 ['KIO3','Potassium iodate','KIO₃',{K:1,IO3:1},214,null,.3,'Redox'],
 ['Na2S2O3','Sodium thiosulfate','Na₂S₂O₃',{Na:2,S2O3:1},158.11,null,1,'Redox']
])reagent(id,name,f,g,n,m,true,hue,max)
reagent('H2O2','Hydrogen peroxide','H₂O₂','Redox',{H2O2:1},34.015,false,'#d8ecff',3)
reagent('I2sol','Iodine solution in KI','I₂ · 3 KI','Redox',{I2:1,K:3,I:3},253.81,false,'#b5651d',.05)
// Metals and redox-active solids are kept apart from the aqueous solver as b.el (mmol).
const metals={Zn:['Zinc granules','Zn',65.38,'#a8b0b8',.45],Cu:['Copper turnings','Cu',63.546,'#c7743c'],Fe:['Iron filings','Fe',55.845,'#59606a',.35],
 Mg:['Magnesium ribbon','Mg',24.305,'#c9cfd6',.9,false,[6,15]],Al:['Aluminum foil','Al',26.982,'#d4d9de',.9,false,[4,10.5]],Ag:['Silver','Ag',107.868,'#7d8187'],
 Pb:['Lead shot','Pb',207.2,'#6e737a',.6],Ni:['Nickel powder','Ni',58.693,'#9da3a8',.4],MnO2:['Manganese dioxide','MnO₂',86.937,'#3b2a20',null,true]}
for(let [k,[name,f,mw,color]] of Object.entries(metals)){reagent('m'+k,name,f,'Metals',{},mw,true,color,0);stock['m'+k].metal=k}
for(let [id,name] of [['CaC','Calcite'],['CuHyd','Copper(II) hydroxide'],['MgHyd','Magnesium hydroxide'],['CaHyd','Calcium hydroxide'],['Gypsum','Gypsum'],['AlHyd','Aluminum hydroxide'],['ZnHyd','Zinc hydroxide'],['CaOx','Calcium oxalate monohydrate']]){
 let s=phases[id],n={...s.nu};delete n.H
 reagent(id,name,s.label,'Minerals',n,s.mw,true,s.color,0)
}
for(let [id,name,pKa,acid,base,hue] of [
 ['BTB','Bromothymol blue',7.1,430,615,'#6de287'],['PP','Phenolphthalein',9.4,0,553,'#ff7fbc'],
 ['MO','Methyl orange',3.47,508,464,'#ff935f'],['MR','Methyl red',5.1,520,430,'#ff7163'],
 ['BCG','Bromocresol green',4.66,445,618,'#54c59f'],['PR','Phenol red',7.9,433,558,'#ee6263'],
 ['BPB','Bromophenol blue',4,436,592,'#9276ed'],['TB','Thymol blue',8.9,430,596,'#5b8de0'],
 ['TP','Thymolphthalein',9.9,0,595,'#4a7bd8'],['CR','Cresol red',8.3,434,572,'#e05a7a']
]){
 indicators[id]={pKa,acid,base}
 reagent(id,name,'pKₐ ≈ '+pKa,'Indicators',{},0,false,hue,.001)
}
indicators.Starch={pKa:null}
reagent('Starch','Starch indicator','(C₆H₁₀O₅)ₙ','Indicators',{},0,false,'#e8e2cf',.001)
reagent('EBTind','Eriochrome Black T','C₂₀H₁₂N₃NaO₇S','Indicators',{EBT:1},461.38,false,'#3b3f8f',.002)
reagent('Et','Ethanol','C₂H₅OH','Solvents',{Et:1},46.07,false,'#8bd1e0',17.13)
reagent('Fru','Fructose','C₆H₁₂O₆','Organics',{Fru:1},180.16,true)
// Reversed-phase separation probes. pKa, log P and UV estimates refer to neutral forms.
// LSS parameters and Gaussian bands are illustrative, not a specific commercial column.
const probes={
 Bz:['Benzoic acid','C₇H₆O₂',122.12,4.207,1.87,230,11000,.02,2.02,3.3],
 Sal:['Salicylic acid','C₇H₆O₃',138.12,2.98,2.26,297,3450,.012,2.3,3.6],
 Van:['Vanillin','C₈H₈O₃',152.15,7.4,1.21,280,10100,.04,1.71,3.1],
 Caf:['Caffeine','C₈H₁₀N₄O₂',194.19,null,-.07,273,9700,.09,1.05,2.5],
 MP:['Methylparaben','C₈H₈O₃',152.15,8.4,1.96,256,15000,.012,2.35,3.82]
}
for(let [key,[name,formula,mw,pKa,logP,band,ext,max]] of Object.entries(probes)){
 basis[key]=[pKa?name.replace('ic acid','ate').replace('Vanillin','Vanillate')+'⁻':name,pKa?-1:0,pKa?38:0]
 if(key=='Bz')basis[key][0]='Benzoate⁻'
 if(key=='Sal')basis[key][0]='Salicylate⁻'
 if(key=='Van')basis[key][0]='Vanillin anion'
 if(key=='MP')basis[key][0]='Methylparaben anion'
 species(key,basis[key][0],{[key]:1},0,0,basis[key][2])
 if(pKa)species('H'+key,name,{[key]:1,H:1},pKa)
 reagent(key,name,formula,'Organics',{[key]:1},mw,true,'#d3adff',max)
}
reagent('NaBz','Sodium benzoate','C₇H₅NaO₂','Salts',{Na:1,Bz:1},144.11,true)
reagent('NaSal','Sodium salicylate','C₇H₅NaO₃','Salts',{Na:1,Sal:1},160.10,true)
for(let sp of aq)ions[sp.id]=sp

// Vitra aqueous equilibrium. x is log10 of the activity of each free basis component.
// For fixed activity coefficients minimize sum(c_i)/ln(10) - totals dot x
// under linear mineral saturation bounds. Active constraint multipliers are mol/L solid.
// The H component balance follows from electroneutrality and all other material balances.
const LOG=Math.log(10),pow10=x=>10**x,clamp=(x,l,h)=>Math.max(l,Math.min(x,h))
const plus=(a,b,f=1)=>{for(let k in b)a[k]=(a[k]||0)+b[k]*f;return a}
function linear(matrix){
 const n=matrix.length
 for(let i=0;i<n;i++){
  let p=i
  for(let j=i+1;j<n;j++)if(Math.abs(matrix[j][i])>Math.abs(matrix[p][i]))p=j
  if(Math.abs(matrix[p][i])<1e-33)throw Error('Dependent phase constraints. Undo or change the sample.')
  let a=matrix[p];matrix[p]=matrix[i];matrix[i]=a
  for(let j=i+1;j<n;j++){
   let b=matrix[j],f=b[i]/a[i]
   if(f)for(let k=i+1;k<=n;k++)b[k]-=f*a[k]
  }
 }
 let d=[]
 for(let i=n-1;i>=0;i--){
  let a=matrix[i],r=a[n]
  for(let j=i+1;j<n;j++)r-=a[j]*d[j]
  d[i]=r/a[i]
 }
 return d
}
function waterPK(t){
 const T=t+273.15
 return 283.971+.05069842*T-13323/T-102.24447*Math.log10(T)+1119669/(T*T)
}
function logGamma(I,t){
 const y=clamp(I,0,.5),r=Math.sqrt(y)
 const dielectric=87.74-.40008*t+9.398e-4*t*t-1.410e-6*t*t*t
 return -1.82483e6/((t+273.15)*dielectric)**1.5*(r/(1+r)-.3*y)
}
function equilibrium(n,v,t,ideal=false,organicRatio=0,solvent='Oct'){
 if(!(v>0))throw Error('Add solvent before solving.')
 const keys=['H',...Object.keys(n).filter(k=>n[k]/v>1e-16&&k!='H').sort()]
 const N=keys.length,idx=Object.fromEntries(keys.map((k,i)=>[k,i]))
 const total=keys.map(k=>k=='H'?0:n[k]/v)
 for(let i=1;i<N;i++)total[0]-=basis[keys[i]][1]*total[i]
 const pk=waterPK(t),vh=(1/298.15-1/(t+273.15))*1000/(8.314462618*LOG)
 function rows(table){
  let out=[]
  for(let data of table){
   let a=Object.keys(data.nu)
   if(!a.every(k=>Object.hasOwn(idx,k)))continue
   let pairs=a.map(k=>[idx[k],data.nu[k]])
   let K=data.id=='OH'?-pk:data.logK+data.dh*vh+(data.oh||0)*pk
   if(data.points){
    let i=Math.min(9,Math.floor(t/10)),u=t/10-i
    let sol=(data.points[i]*(1-u)+data.points[i+1]*u)*10/data.mw
    let m=data.ions||pairs.length
    K=m*(Math.log10(sol)+(ideal||m==1?0:logGamma(sol,t)))
    if(data.shift){let f=ions[data.shift];K-=f.logK+f.dh*vh}
   }
   out.push({data,pairs,K,b:K})
  }
  return out
 }
 const species=rows(aq),bounds=rows(minerals)
 if(organicRatio>0){
  // Include neutral molecules in a second phase as a volume-weighted population
  // with a separate formation constant, so the common H balance is preserved.
  for(let [k,[,,,pka,logP]] of Object.entries(probes)){
   let form=species.find(r=>r.data.id==(pka?'H'+k:k))
   if(!form)continue
   if(solvent=='Tol'&&k!='Bz')continue
   if(solvent=='Tol'){
    // Empirical C_org = 1.09 C_neutral + 1009 C_neutral². Second term counts two monomer units.
    let K2=2*form.K+Math.log10(organicRatio*1009/2)
    species.push({pairs:form.pairs.map(([i,v])=>[i,2*v]),K:K2,b:K2,data:{id:'orgBz2',nu:{Bz:2,H:2},z:0,lambda:0}})
   }
   let K=form.K+(solvent=='Tol'?Math.log10(1.09):logP)+Math.log10(organicRatio)
   species.push({...form,K,b:K,data:{...form.data,id:'org'+k}})
  }
 }
 function dot(row,d){
  let v=0
  for(let i=0;i<row.pairs.length;i++){let a=row.pairs[i];v+=d[a[0]]*a[1]}
  return v
 }
 let x=total.map((c,i)=>i?Math.log10(c):-pk/2),active=[],lg=0,I=0,iterations=0,err=Infinity
 // A feasible starting point. Every listed mineral has a positive non-H constituent.
 for(let r of [...species,...bounds]){
  let pair=r.pairs.find(([j,y])=>j&&y>0)
  if(!pair)continue
  let [i,y]=pair,excess=dot(r,x)+(r.data.mw?-r.K:r.K-Math.log10(total[i]))
  if(excess>0)x[i]-=excess/y
 }
 for(let outer=0;outer<18;outer++){
  for(let r of species)r.b=r.K-r.data.z*r.data.z*lg
  for(let it=0;it<160;it++){
   iterations++
   let size=N+active.length,mt=Array.from({length:size},()=>new Float64Array(size+1))
   for(let i=0;i<N;i++)mt[i][size]=total[i]
   let held=new Float64Array(N)
   for(let r of species){
    let c=r.c=pow10(r.b+dot(r,x))
    for(let [i,a] of r.pairs){
     held[i]+=Math.abs(a)*c
     mt[i][size]-=a*c
     for(let [j,b] of r.pairs)mt[i][j]+=a*b*LOG*c
    }
   }
   for(let i=0;i<active.length;i++){
    let r=active[i]
    for(let [j,b] of r.pairs)mt[N+i][j]=mt[j][N+i]=b
    mt[N+i][size]=r.K-dot(r,x)
   }
   let d=linear(mt),step=1,hit=null,maxD=0
   // Weight convergence by dissolved amount: a component held almost entirely in a solid
   // (dissolved below 1e-6 M) has a log-step dominated by round-off and no material effect.
   let conv=0
   for(let i=0;i<N;i++){maxD=Math.max(maxD,Math.abs(d[i]));conv=Math.max(conv,Math.abs(d[i])*Math.min(1,held[i]/1e-6))}
   if(!Number.isFinite(maxD))throw Error('Equilibrium is outside the numerical range.')
   if(conv<(it>30?1e-7:1e-10)){
    let min=-1e-14,drop=-1
    for(let i=0;i<active.length;i++)if(d[N+i]<min){min=d[N+i];drop=i}
    if(drop>=0){active.splice(drop,1);continue}
    active.forEach((r,i)=>r.amount=Math.max(0,d[N+i]))
    break
   }
   step=Math.min(1,4/maxD)
   for(let r of bounds){
    if(active.includes(r))continue
    let slope=dot(r,d)
    if(slope<=1e-13)continue
    let limit=Math.max(0,(r.K-dot(r,x))/slope)
    if(limit<step){hit=r;step=limit}
   }
   // Exact difference of the convex objective, using expm1 to protect dilute samples.
   let term=0
   for(let i=0;i<N;i++)term-=total[i]*d[i]
   // Accept a step once the objective change is below the round-off of its own terms.
   let mag=Math.abs(term)
   for(let r of species){r.slope=LOG*dot(r,d);mag+=r.c*Math.abs(r.slope)/LOG}
   for(let tries=0;tries<45&&maxD>1e-4;tries++){
    let diff=term*step
    for(let r of species)diff+=r.c*Math.expm1(step*r.slope)/LOG
    if(diff<=1e-18*(1+Math.abs(term))+1e-12*mag*step||step<1e-18)break
    step*=.5;hit=null
   }
   for(let i=0;i<N;i++)x[i]+=step*d[i]
   if(hit)active.push(hit)
   if(it==159)throw Error('Equilibrium did not converge. The change was rolled back.')
  }
  I=species.reduce((s,r)=>s+.5*r.c*r.data.z**2,0)
  let g=ideal?0:logGamma(I,t)
  err=Math.abs(lg-g)
  if(err<2e-10)break
  lg=g
 }
 let c={},a={},s={},si={},q=0,mass=0,conduct=0,osm=0,aqTotals={},balance={},ksp={}
 for(let r of species){
  let {id,z,lambda,nu}=r.data
  c[id]=r.c;a[id]=r.c*pow10(z*z*lg)
  q+=r.c*z;conduct+=r.c*lambda;osm+=r.c
  plus(aqTotals,nu,r.c*v)
 }
 delete aqTotals.H;plus(balance,aqTotals)
 for(let r of bounds){
  let {id,nu,mw}=r.data
  si[id]=dot(r,x)-r.K;ksp[id]=r.K-(r.data.oh||0)*pk
  if(active.includes(r)&&r.amount>1e-16){
   s[id]=r.amount*v;mass+=s[id]*mw;plus(balance,nu,s[id])
  }
 }
 let residual=Math.abs(q)
 for(let k in n)residual=Math.max(residual,Math.abs((balance[k]||0)-n[k])/v)
 if(!(residual<1e-6)||Object.values(si).some(x=>x>1e-5))throw Error('Material or saturation check failed. No changes applied.')
 return {p:-x[0],pk,lg,I,c,a,s,si,ksp,q,aqTotals,mass,iterations,residual,err,osm,
  ec:conduct*(1+.019*(t-25))/(1+.68*Math.sqrt(I)),ideal}
}

// Physical model. Volumes in mL, time in seconds, heat in joules.
// b.n holds analytical totals including precipitates. At zero volume, cake stores isolated phases.
const types={
 funnel:['Separatory funnel',[60,125,250,500,1000],.35],
 beaker:['Beaker',[50,100,150,250,400,600,1000],1],
 flask:['Erlenmeyer',[50,100,125,250,500,1000],.66],
 tube:['Test tube',[5,10,15,25,50],.14],
 cylinder:['Graduated cylinder',[10,25,50,100,250,500,1000],.28],
 volumetric:['Volumetric flask',[10,25,50,100,200,250,500,1000],.36],
 vial:['Sample vial',[2,5,10,20,40,60],.22],
 dish:['Evaporating dish',[30,50,100,150,250],1.95],
 round:['Round-bottom flask',[50,100,250,500,1000],.43],
 cone:['Centrifuge tube',[1.5,2,15,50],.18],
 cell:['Cuvette',[1,3,4],.06],
 sidearm:['Filter flask',[125,250,500,1000],.7]
}
const fresh=(id,type='beaker',cap=250)=>({id,type,cap,name:'',v:0,t:25,n:{},dye:{},cake:{},el:{},gasOut:{},rx:[],fizz:0,susp:0,rpm:0,target:null,air:false,gas:0,q:0})
const clone=x=>JSON.parse(JSON.stringify(x))
const sum=obj=>Object.values(obj).reduce((a,b)=>a+b,0)
const need=(cond,msg)=>{if(!cond)throw new Error(msg)}
const oknum=(x,min,max,tag='Value')=>{need(Number.isFinite(x)&&x>=min-1e-9&&x<=max+1e-9,tag+' must be between '+(+min.toFixed(5))+' and '+(+max.toFixed(5))+'.');return clamp(x,min,max)}
function evaluate(b,ideal=false){
 if(!b.v)return {p:null,I:0,pk:waterPK(b.t),c:{},a:{},mass:Object.keys(b.cake).reduce((a,k)=>a+b.cake[k]*phases[k].mw,0),si:{},s:b.cake,aqTotals:{},q:0,residual:0,ec:0,osm:0,err:0,iterations:0}
 return equilibrium(b.n,b.v,b.t,ideal)
}
const memo=new WeakMap()
function read(b){
 const key=JSON.stringify([b.n,b.v,b.t,b.cake])
 const value=memo.get(b)
 if(value?.key===key)return value.r
 const r=evaluate(b)
 memo.set(b,{key,r});return r
}
function solids(s){
 let n={}
 for(let k in s)plus(n,phases[k].nu,s[k])
 delete n.H
 return n
}
function clean(b){
 for(let key of ['n','dye','cake','el'])for(let k in b[key]||{}){
  need(b[key][k]>=-1e-7,'Material balance failed.')
  if(b[key][k]<1e-13)delete b[key][k]
 }
 if(b.v<1e-9){
  b.v=0;b.rpm=0;b.target=null;b.susp=0;b.air=false;if(!b.org)b.t=25
 }
}
const elSolids=Object.fromEntries(Object.entries(metals).map(([k,[name,label,mw,color,eta,particulate,passive]])=>[k,{name,label,mw,color,eta:eta??0,particulate:!!particulate,passive}]))
const elMass=b=>Object.entries(b.el||{}).reduce((s,[k,n])=>s+n*elSolids[k].mw,0)
const gasLabel={H2:'H₂',O2:'O₂',NO:'NO'}
// Half-reactions as reductions in the analytical basis. H⁺ and water follow from electroneutrality,
// so only H activity enters the Nernst term. 'm:' marks a stored solid, 'g:' a gas that escapes at 1 atm.
// E° in V at 25 °C; h is the reduction enthalpy in kJ/mol, relative to H⁺/H₂.
const couples=[
 {id:'Mg',n:2,E:-2.372,ox:{Mg:1},red:{'m:Mg':1},h:466.85},
 {id:'Al',n:3,E:-1.662,ox:{Al:1},red:{'m:Al':1},h:531},
 {id:'Zn',n:2,E:-.7618,ox:{Zn:1},red:{'m:Zn':1},h:153.89},
 {id:'FeM',n:2,E:-.447,ox:{Fe:1},red:{'m:Fe':1},h:89.1},
 {id:'Ni',n:2,E:-.257,ox:{Ni:1},red:{'m:Ni':1},h:54},
 {id:'Pb',n:2,E:-.126,ox:{Pb:1},red:{'m:Pb':1},h:-.92},
 {id:'H2',n:2,E:0,ox:{H:2},red:{'g:H2':1},h:0,oxOnly:true,metalsOnly:true},
 {id:'S4O6',n:2,E:.08,ox:{S4O6:1},red:{S2O3:2},h:-80.4},
 {id:'Cu',n:2,E:.34,ox:{Cu:1},red:{'m:Cu':1},h:-64.77},
 {id:'I2',n:2,E:.5355,ox:{I2:1},red:{I:2},h:-132.98},
 {id:'O2',n:2,E:.695,ox:{'g:O2':1,H:2},red:{H2O2:1},h:-191.17,redOnly:true},
 {id:'Fe3',n:1,E:.771,ox:{Fe3:1},red:{Fe:1},h:-40.6},
 {id:'Ag',n:1,E:.7996,ox:{Ag:1},red:{'m:Ag':1},h:-105.58},
 {id:'NO3',n:3,E:.957,ox:{NO3:1,H:4},red:{'g:NO':1},h:-276.41,oxOnly:true,metalsOnly:true,maxPH:.7},
 {id:'IO3',n:10,E:1.195,ox:{IO3:2,H:12},red:{I2:1},h:-1249.78,oxOnly:true},
 {id:'MnO2',n:2,E:1.224,ox:{'m:MnO2':1,H:4},red:{Mn:1},h:-272.38,oxOnly:true,maxPH:4},
 {id:'Cr6',n:3,E:1.4734,ox:{Cr6:1,H:8},red:{Cr:1},h:-426.5,revMinPH:8},
 {id:'MnO4',n:5,E:1.507,ox:{MnO4:1,H:8},red:{Mn:1},h:-822.67,oxOnly:true},
 {id:'MnO4b',n:3,E:1.679,ox:{MnO4:1,H:4},red:{'m:MnO2':1},h:-550.29,oxOnly:true,minPH:3.5},
 {id:'H2O2',n:2,E:1.776,ox:{H2O2:1,H:2},red:{},h:-380.49,oxOnly:true}
]
const termLabel=k=>k.startsWith('m:')?elSolids[k.slice(2)].label:k.startsWith('g:')?gasLabel[k.slice(2)]+'↑':k=='H'?'H⁺':basis[k][0]
function sideAvail(b,side){
 let lim=Infinity
 for(let [k,c] of Object.entries(side)){
  if(k=='H'||k.startsWith('g:'))continue
  lim=Math.min(lim,(k.startsWith('m:')?(b.el?.[k.slice(2)]||0):(b.n[k]||0))/c)
 }
 return lim
}
function couplePotential(cp,r,t){
 let lg=0,act=k=>Math.log10(Math.max(1e-300,r.a[k]||0))
 for(let [k,c] of Object.entries(cp.red))if(!/^[mg]:/.test(k))lg+=c*act(k)
 for(let [k,c] of Object.entries(cp.ox))if(!/^[mg]:/.test(k))lg-=c*act(k)
 return cp.E-1.98428e-4*(t+273.15)/cp.n*lg
}
function redoxPairs(b,r){
 let st=couples.map(cp=>({cp,ox:!cp.redOnly&&sideAvail(b,cp.ox)>1e-12,red:!cp.oxOnly&&sideAvail(b,cp.red)>1e-12}))
 let oxs=st.filter(x=>x.ox),reds=st.filter(x=>x.red),out=[]
 for(let {cp:A} of oxs)for(let {cp:B} of reds){
  if(A===B)continue
  let metal=Object.keys(B.red).find(k=>k.startsWith('m:'))?.slice(2)
  if(A.metalsOnly&&!metal)continue
  if(A.minPH!=null&&!(r.p>=A.minPH))continue
  if(A.maxPH!=null&&!(r.p<=A.maxPH))continue
  if(B.revMinPH!=null&&!(r.p>=B.revMinPH))continue
  // Peroxide disproportionation needs a catalyst surface.
  if(A.id=='H2O2'&&B.id=='O2'&&!(b.el?.MnO2>0))continue
  let gate=.003
  if(A.id=='H2'){
   let e=elSolids[metal]
   if(e.passive&&r.p>=e.passive[0]&&r.p<=e.passive[1])continue
   gate=e.eta
  }
  out.push({A,B,gate})
 }
 return out
}
function applyRedox(b,A,B,xi){
 let move=(side,f,sign)=>{for(let [k,c] of Object.entries(side)){
  if(k=='H')continue
  if(k.startsWith('g:')){if(sign>0){b.gasOut??={};let g=k.slice(2);b.gasOut[g]=(b.gasOut[g]||0)+c*f}continue}
  if(k.startsWith('m:')){b.el??={};let m=k.slice(2);b.el[m]=(b.el[m]||0)+sign*c*f}
  else b.n[k]=(b.n[k]||0)+sign*c*f
 }}
 move(A.ox,xi/A.n,-1);move(A.red,xi/A.n,1);move(B.red,xi/B.n,-1);move(B.ox,xi/B.n,1)
}
function trialGap(b,A,B,xi,gate){
 let t={n:{...b.n},el:{...b.el}}
 applyRedox(t,A,B,xi)
 for(let k in t.n)if(t.n[k]<1e-15)delete t.n[k]
 try{let r=equilibrium(t.n,b.v,b.t);return couplePotential(A,r,b.t)-couplePotential(B,r,b.t)-gate}catch{return -1}
}
function equation(A,B){
 let gcd=(a,c)=>c?gcd(c,a%c):a,L=A.n*B.n/gcd(A.n,B.n),left={},right={}
 for(let [side,m,acc] of [[A.ox,L/A.n,left],[B.red,L/B.n,left],[A.red,L/A.n,right],[B.ox,L/B.n,right]])for(let [k,c] of Object.entries(side))acc[k]=(acc[k]||0)+c*m
 if(left.H&&right.H){let d=Math.min(left.H,right.H);left.H-=d;right.H-=d}
 let text=acc=>Object.entries(acc).filter(([,c])=>c>0).map(([k,c])=>(c==1?'':+c.toFixed(3))+termLabel(k)).join(' + ')
 return {text:text(left)+' → '+text(right),L}
}
function halfText(cp){
 let t=side=>Object.entries(side).map(([k,c])=>(c==1?'':c)+termLabel(k).replace('↑','')).join(' + ')||'H₂O'
 return t(cp.ox)+' + '+cp.n+'e⁻ → '+t(cp.red)
}
// Instantaneous redox equilibrium: repeatedly run the most favourable pair until its cell
// potential falls to zero (or to the kinetic gate), solving the extent by bisection.
function redox(b){
 let notes=[]
 for(let pass=0;pass<24;pass++){
  let r=read(b),best=null
  for(let p of redoxPairs(b,r)){
   let gap=couplePotential(p.A,r,b.t)-couplePotential(p.B,r,b.t)-p.gate
   if(gap>1e-4&&(!best||gap>best.gap))best={...p,gap}
  }
  if(!best)break
  let {A,B,gate}=best,max=Math.min(sideAvail(b,A.ox)*A.n,sideAvail(b,B.red)*B.n)
  if(!(max>1e-12)||!Number.isFinite(max))break
  let xi=max
  if(trialGap(b,A,B,max,gate)<0){
   let lo=0,hi=max
   for(let i=0;i<50;i++){let mid=(lo+hi)/2;if(trialGap(b,A,B,mid,gate)>0)lo=mid;else hi=mid}
   xi=lo
  }
  if(xi<1e-12)break
  applyRedox(b,A,B,xi)
  for(let k in b.n)if(b.n[k]<1e-9)delete b.n[k]
  for(let k in b.el)if(b.el[k]<1e-9)delete b.el[k]
  let q=xi*(B.h/B.n-A.h/A.n),T=b.t+q/cupCapacity(b)
  need(T>=1&&T<=100,'Reaction heat would take the sample outside the 1–100 °C model. Use smaller amounts.')
  b.t=T;b.q=(b.q||0)+q
  let eq=equation(A,B)
  if(xi/eq.L<1e-4)continue
  if(Object.keys(A.red).some(k=>k.startsWith('g:'))||Object.keys(B.ox).some(k=>k.startsWith('g:')))b.fizz=Math.max(b.fizz||0,40)
  notes.push(eq.text+' · '+fmt(xi/eq.L,4)+' mmol')
 }
 if(notes.length)b.rx=[...notes.reverse(),...(b.rx||[])].slice(0,6)
 return notes
}
function space(b){return Math.max(0,b.cap-b.v-(b.org?.v||0))}
function reserve(b,v){
 need(v>0&&Number.isFinite(v),'The delivered volume must be positive.')
 need(v<=space(b)+1e-8,'Insufficient capacity. Free volume is '+(+(space(b)).toFixed(4))+' mL.')
}
function settleAfter(b,oldMass=0){
 clean(b)
 if(b.v)redox(b)
 clean(b)
 let r=read(b)
 b.susp=r.mass>1e-8&&b.v?clamp((oldMass*b.susp+Math.max(0,r.mass-oldMass))/r.mass,0,1):0
 return r
}
function mix(b,v,n,t,dye={},movedMass=0){
 reserve(b,v)
 let old=read(b),incoming={...fresh('_'),v,n,t}
 let h=bindingHeat(b)+bindingHeat(incoming)
 let C=cupCapacity(b),T=(b.t*C+t*v*4.18)/(C+v*4.18)
 b.t=oknum(T,1,100,'Mixing temperature');b.v+=v
 plus(b.n,n);plus(b.dye,dye);b.cake={};balanceTol(b)
 let result=solveHeat(b,b.t,cupCapacity(b),h)
 b.t=result.t;b.q=result.q;balanceTol(b)
 let r=settleAfter(b,old.mass)
 if(movedMass>0||b.rpm)b.susp=r.mass?1:0
}
function dose(b,id,v,M,t=25){
 let a=stock[id]
 need(a&&a.g!='Minerals','Choose a liquid stock.')
 if(id=='Tol')return addTol(b,v,oknum(t,1,95,'Stock temperature'))
 if(id in indicators)M=.001
 if(id=='water')M=0
 else oknum(M,1e-6,a.max,'Stock concentration (M)')
 let dye={}
 if(id in indicators)dye[id]=M*v
 mix(b,v,plus({},a.n,v*M),oknum(t,1,95,'Stock temperature'),dye)
}
function weigh(b,id,mg){
 let p=stock[id];need(p?.powder,'This reagent has no powder form.')
 if(p.metal){
  oknum(mg,.01,100000,'Mass (mg)')
  let m=read(b).mass;b.el??={};b.el[p.metal]=(b.el[p.metal]||0)+mg/p.mw
  settleAfter(b,m);return
 }
 need(b.v>0,'Add solvent to the receiving vessel first.')
 oknum(mg,.01,Math.min(100000,b.v*2500),'Mass (mg)')
 let m=read(b).mass,h=bindingHeat(b)+powderH(id,mg)
 plus(b.n,p.n,mg/p.mw);b.q=0
 if(solutionH[id]!=null||phases[id]){
  let result=solveHeat(b,b.t,cupCapacity(b),h)
  b.t=result.t;b.q=result.q;balanceTol(b)
 }
 settleAfter(b,m)
}
function transfer(b,d,v,mode='mix',retention=1){
 need(b!==d,'Choose a different destination.')
 v=oknum(v,1e-6,b.v,'Transfer volume (mL)')
 reserve(d,v)
 let r=read(b),fraction=v/b.v
 let particle=mode=='mix'?1:mode=='clear'?0:mode=='decant'?b.susp:1-retention
 let f=fraction*particle
 let moved=plus({},b.n,fraction),residue=solids(r.s)
 plus(moved,residue,f-fraction)
 for(let k in moved)moved[k]=Math.max(0,moved[k])
 let dye=plus({},b.dye,fraction)
 mix(d,v,moved,b.t,dye,r.mass*f)
 b.v-=v;plus(b.n,moved,-1);plus(b.dye,dye,-1);b.q=0
 if(b.v<1e-9){
  b.cake=plus({},r.s,1-f);b.n=solids(b.cake);b.dye={}
 }
 if(mode=='decant'&&f<1)b.susp=clamp((b.susp-f)/(1-f),0,1)
 // Fine redox solids (MnO₂) travel with the slurry; metal pieces stay in the source.
 let carried=false
 for(let k in b.el||{})if(elSolids[k].particulate&&f>0){let m=b.el[k]*f;d.el??={};d.el[k]=(d.el[k]||0)+m;b.el[k]-=m;carried=true}
 if(carried)settleAfter(d,read(d).mass)
 balanceTol(b);settleAfter(b,r.mass*(1-f))
}
function moveCake(b,d,f){
 need(!b.v&&(read(b).mass>0||elMass(b)>0),'Filter off the liquid first.')
 need(d!==b,'Choose another receiver.')
 oknum(f,1e-6,1,'Fraction')
 let m=read(d).mass
 plus(d.n,b.n,f);plus(b.n,b.n,-f);plus(d.el??={},b.el||{},f);plus(b.el||{},b.el||{},-f)
 if(!d.v)plus(d.cake,b.cake,f)
 plus(b.cake,b.cake,-f);clean(b);settleAfter(d,m)
}
function henry(t){return .034*Math.exp(2400*(1/(t+273.15)-1/298.15))}
function advance(b,seconds,ppm=425){
 if(!b.v||seconds<=0){if(isTol(b)){b.t+=((b.target??25)-b.t)*(-Math.expm1(-seconds/(b.target==null?1600:140)));balanceTol(b)}return}
 let goal=b.target??25,rest=b.rpm?Math.min(1,b.rpm/450):0
 if(!b.air&&!b.n.Suc&&Math.abs(b.t-goal)<1e-3&&Math.abs(b.susp-rest)<1e-4){if(b.fizz)b.fizz=Math.max(0,b.fizz-seconds);return}
 if(b.fizz)b.fizz=Math.max(0,b.fizz-seconds)
 let oldT=b.t,r=read(b),area=types[b.type][2]*(b.cap/250)**.66
 let spin=Math.sqrt(b.rpm/600)
 let tau=(b.target==null?1750:150)*(b.v/100)**.55/(1+.65*spin)
 let thermal=Object.keys(bulkH).some(k=>r.si[k]!=null&&r.si[k]>-.5)
 let h=thermal?bindingHeat(b):0
 b.t+=( (b.target??25)-b.t )*(-Math.expm1(-seconds/tau))
 if(thermal&&Math.abs(b.t-oldT)>1e-6)b.t=solveHeat(b,b.t,cupCapacity(b),h).t
 balanceTol(b)
 invert(b,r,seconds,(oldT+b.t)/2)
 if(b.air){
  // Finite transfer between solution CO2* and an atmospheric reservoir.
  let target=henry(b.t)*ppm/1e6
  let alpha=.004*area*(100/b.v)*(1+3*spin)
  let delta=(target-(r.c.CO2||0))*b.v*(-Math.expm1(-alpha*seconds))
  delta=Math.max(-(b.n.C||0),delta)
  b.n.C=(b.n.C||0)+delta;b.gas-=delta
 }
 let sus=spin?Math.min(1,b.rpm/450):0
 b.susp=sus+(b.susp-sus)*Math.exp(-seconds/(spin?4:120))
 settleAfter(b,r.mass)
}
function runFor(arr,sec,ppm,record){
 oknum(sec,.01,86400,'Time (s)')
 let n=Math.min(240,Math.max(1,Math.ceil(sec/5)))
 for(let j=1;j<=n;j++){
  for(let b of arr)advance(b,sec/n,ppm)
  if(record)record(j*sec/n)
 }
}
function evaporate(b,v,d=null){
 v=oknum(v,.001,b.v-.05,'Water removed (mL)')
 let m=read(b).mass
 if(d){need(d!==b,'Receiver must be a different vessel.');dose(d,'water',v,0,25)}
 b.v-=v;settleAfter(b,m)
}

// Enthalpies relative to the aqueous basis. kJ/mol = J/mmol.
const solutionH={NH4NO3:25.69,NaCl:3.9,KCl:17.2,KNO3:34.9,NH4Cl:14.8,NaNO3:20.5,CaCl2:-81.3,LiCl:-37,KI:20.3}
const bulkH={Halite:3.9,Sylvite:17.2,Niter:34.9,AmmNit:77.91}
function bindingHeat(b){
 let r=read(b),h=0
 for(let k in r.c)h+=r.c[k]*b.v*ions[k].dh
 for(let k in r.s){
  let p=phases[k]
  h+=r.s[k]*(bulkH[k]!=null?-bulkH[k]:((p.oh||0)*55.91-p.dh))
 }
 return h
}
function cupCapacity(b){return b.v*4.18+(b.org?.v||0)*1.48}
function solveHeat(b,start,capacity,H){
 // Find final T where sensible heat gained equals the decrease in binding enthalpy.
 // First try fixed-point steps for the common weak temperature feedback case.
 let probe={...b,t:start},base=bindingHeat(probe)
 if(Math.abs(H-base)<1e-7)return {t:start,q:0}
 let guess=start
 for(let i=0;i<5;i++){
  let q=H-bindingHeat(probe),t=start+q/capacity
  if(!(t>=1&&t<=100))break
  if(Math.abs(t-guess)<1e-6)return {t,q}
  guess=t;probe.t=t
 }
 let low=1,high=100
 for(let i=0;i<33;i++){
  let mid=(low+high)/2;probe.t=mid
  let residual=(mid-start)*capacity+bindingHeat(probe)-H
  if(Math.abs(residual)<1e-6)return {t:mid,q:(mid-start)*capacity}
  if(residual>0)high=mid;else low=mid
 }
 need(low>1.0000001&&high<99.9999999,'Thermal result is outside the 1–100 °C aqueous model.')
 return {t:probe.t,q:(probe.t-start)*capacity}
}
function powderH(id,mg){
 let m=mg/stock[id].mw
 if(solutionH[id]!=null)return -m*solutionH[id]-(stock[id].n.N||0)*52.22*m
 let p=phases[id]
 if(p)return m*((p.oh||0)*55.91-p.dh)
 return 0
}
function calorimetry(a,src,params){
 let {mode,mg,id,ml,Ccup,loss,ambient,lag,delay,sec,baselinePower}=params
 need(a.v>0&&!a.org,'Select a charged aqueous sample without an upper liquid layer.')
 oknum(Ccup,0,2000);oknum(loss,0,20);oknum(ambient,1,90);oknum(lag,.05,120)
 oknum(sec,5,3600);oknum(delay,0,sec-.1)
 let temp=a.t,reading=a.t,points=[],capacity=cupCapacity(a)+Ccup
 let q=0,leak=0,tBase=a.t,adiabatic=0,elapsed=0,after=false
 function step(dt,power=0){
  if(!dt)return
  let before=temp
  temp=loss>0?before+(ambient+power/loss-before)*(-Math.expm1(-dt*loss/capacity)):before+power*dt/capacity
  oknum(temp,1,100,'Cup temperature')
  // Analytic response of the probe to the cooling curve.
  let k=loss/capacity,F=Math.exp(-dt/lag)
  if(!loss)reading=temp+(reading-before)*F-power/capacity*lag*(1-F)
  else{
   let steady=ambient+power/loss
   let gain=Math.abs(1-lag*k)<1e-7?F*dt/lag:(Math.exp(-dt*k)-F)/(1-lag*k)
   reading=steady+(reading-steady)*F+(before-steady)*gain
  }
  leak+=power*dt-(temp-before)*capacity
  elapsed+=dt
 }
 for(let i=0;i<=400;i++){
  let t=i*sec/400
  if(!after&&t>=delay){
   step(delay-elapsed);a.t=tBase=temp;after=true
   if(mode=='mix'){
    need(a!==src&&src&&!src.org,'Choose another aqueous solution.')
    oknum(ml,.001,src.v,'Aliquot')
    let sourceT=src.t
    tBase=(capacity*temp+ml*4.18*sourceT)/(capacity+ml*4.18)
    let h0=bindingHeat(a),portion=fresh('Q','vial',1000)
    transfer(src,portion,ml,'clear')
    let h1=bindingHeat(portion)
    reserve(a,ml)
    a.v+=ml;plus(a.n,portion.n);plus(a.dye,portion.dye)
    a.t=tBase
    capacity+=ml*4.18
    let result=solveHeat(a,tBase,capacity,h0+h1)
    temp=result.t;q=result.q
   }else if(mode=='solid'){
    let h=bindingHeat(a)+powderH(id,mg)
    oknum(mg,.01,a.v*100,'Mass · mg')
    plus(a.n,stock[id].n,mg/stock[id].mw)
    let result=solveHeat(a,tBase,capacity,h)
    temp=result.t;q=result.q
   }else q=oknum(baselinePower,.1,100)*(sec-delay)
   adiabatic=q/capacity
  }
  step(t-elapsed,after&&mode=='cal'?baselinePower:0)
  points.push({x:t,probe:reading,t:temp,loss:leak})
 }
 a.t=temp;a.q=q;settleAfter(a)
 return {q,points,capacity,adiabatic,leak,temp,reading,tBase}
}

// Four positive-displacement channels. Each inlet excludes solids. Tube inventory is
// a finite stack of liquid plugs (oldest first). Neighboring plugs are merged if needed.
function linkVolume(line){return Math.PI*line.d**2/4*line.length/1000}
function lineHeld(line){return line.plugs.reduce((s,p)=>s+p.v,0)}
function validateLine(l,b){
 need(b.some(v=>v.id===l.from)&&b.some(v=>v.id===l.to)&&l.to!==l.from,'Choose different feed and receiver vessels.')
 oknum(l.d,.2,8,'Tube ID');oknum(l.length,20,10000,'Tube length');oknum(l.rate,.01,500,'Flow')
 oknum(l.press,1,500,'Maximum pressure');oknum(l.target,0,1000,'Cutoff');oknum(l.limit,0,10000,'Dose limit')
 oknum(l.total,0,1e10,'Throughput')
 need(['free','below','above','level'].includes(l.mode)&&typeof l.on=='boolean','Unknown pump mode.')
 if(l.mode=='above'||l.mode=='below')oknum(l.target,0,14,'pH setpoint')
 need(l.plugs.length<=100&&lineHeld(l)<=linkVolume(l)+1e-6,'Check tube inventory.')
 for(let p of l.plugs){
  oknum(p.v,0,1000);oknum(p.t,1,100)
  for(let k in p.n){need(Object.hasOwn(basis,k)&&k!='H','Unknown plug component.');oknum(p.n[k],0,1e6)}
  for(let k in p.dye){need(Object.hasOwn(indicators,k),'Unknown plug indicator.');oknum(p.dye[k],0,1000)}
 }
}
function lineInfo(l,b){
 let src=b.find(x=>x.id==l.from),dst=b.find(x=>x.id==l.to)
 let viscosity=2.414e-5*10**(247.8/(src.t+133.15))
 let pressure=128*viscosity*(l.length*.001)*(l.rate/6e7)/(Math.PI*(l.d*.001)**4)/1000
 let rate=l.rate*Math.min(1,l.press/pressure)
 let Re=4*998*rate/6e7/(Math.PI*l.d*.001*viscosity)
 let head=Math.max(0,linkVolume(l)-lineHeld(l)),remaining=space(dst)
 if(l.mode=='level')remaining=Math.min(remaining,l.target-dst.v)
 let limit=l.limit?l.limit-l.total:Infinity,p=read(dst).p
 let stop=!l.on?'Off':src.v<1e-8?'Feed empty':limit<1e-8?'Dose reached':remaining<1e-8?'Level reached':
  ((l.mode=='below'||l.mode=='above')&&p==null)?'No pH reading':
  ((l.mode=='below'&&p>=l.target)||(l.mode=='above'&&p<=l.target))?'Setpoint':''
 return {src,dst,rate,pressure,Re,head,stop,available:Math.min(src.v,remaining+head,limit)}
}
function combinePlug(a,b){
 a.t=(a.t*a.v+b.t*b.v)/(a.v+b.v);a.v+=b.v
 plus(a.n,b.n);plus(a.dye,b.dye)
}
function drain(l,v,d){
 let mixed={v:0,t:25,n:{},dye:{}}
 while(v>1e-10&&l.plugs.length){
  let plug=l.plugs[0],amount=Math.min(plug.v,v),f=amount/plug.v
  combinePlug(mixed,{v:amount,t:plug.t,n:plus({},plug.n,f),dye:plus({},plug.dye,f)})
  if(f>=1-1e-12)l.plugs.shift()
  else {plug.v-=amount;plus(plug.n,plug.n,-f);plus(plug.dye,plug.dye,-f)}
  v-=amount
 }
 if(mixed.v)mix(d,mixed.v,mixed.n,mixed.t,mixed.dye)
 return mixed.v
}
function pumpStep(l,bench,sec){
 let {src,dst,rate,head,stop,available}=lineInfo(l,bench)
 if(stop)return
 let amount=Math.min(available,rate*sec/60)
 if(amount<1e-8)return
 let plug=fresh('_','vial',1000)
 transfer(src,plug,amount,'clear')
 l.plugs.push({v:amount,t:plug.t,n:plug.n,dye:plug.dye})
 l.total+=amount
 if(amount>head)drain(l,amount-head,dst)
 while(l.plugs.length>64){let p=l.plugs.shift();combinePlug(l.plugs[0],p)}
}
function timedRun(state,sec,record){
 let lines=(state.pumps||[]).filter(l=>l.on)
 if(!lines.length)return runFor(state.b,sec,state.ppm,record)
 oknum(sec,.001,86400,'Time (s)')
 let n=Math.ceil(sec/Math.min(1,...lines.map(l=>Math.max(.05,Math.min(1,linkVolume(l)*15/l.rate)))))
 need(n<=12000,'Use a shorter step for this flow rate. Maximum '+Math.floor(12000*sec/n)+' s.')
 for(let j=1;j<=n;j++){
  for(let l of lines)pumpStep(l,state.b,sec/n)
  for(let b of state.b)advance(b,sec/n,state.ppm)
  if(record&&(j==n||j%Math.ceil(n/300)==0))record(j*sec/n)
 }
}
function invert(b,r,sec,T){
 if(!r.c.Suc||!r.c.H)return
 let rate=.000124*r.c.H*Math.exp(107000/8.3144626*(1/298.15-1/(T+273.15)))
 let m=Math.min(b.n.Suc,r.c.Suc*b.v*(-Math.expm1(-sec*rate)))
 if(m>1e-14)plus(b.n,{Suc:-1,Glc:1,Fru:1},m)
}
function rotation(b,path=1){
 let c=read(b).c
 return path*(66.45*(c.Suc||0)*.34230+52.5*(c.Glc||0)*.18016-92.4*(c.Fru||0)*.18016)
}

// Optional gravimetric calibration. The fixed instrument bias stays attached to its range.
// Pseudorandom scatter is seeded so undo and replay restore the same operation.
function rho(t){return 1-((t+288.9414)/(508929.2*(t+68.12963)))*(t-3.9863)**2}
function newMetrology(){return {active:false,seed:34515234,corrections:{},results:[]}}
function rnd(st){
 st.seed=(Math.imul(st.seed,1664525)+1013904223)>>>0
 return (st.seed+.5)/4294967296
}
function gauss(st){return Math.sqrt(-2*Math.log(rnd(st)))*Math.cos(2*Math.PI*rnd(st))}
function machineKey(m,v){return m+':'+(+v.toFixed(5))}
function trueDispense(st,m,v,t){
 let tol=delivered(m,v),slot=Object.keys(meters).indexOf(m)+1
 let offset=tol*(.61*Math.sin(slot*7.49+Math.log(v+1)*.45)+.025)
 let expansion=['burette','cylinder','bulb'].includes(m)?.0000099:.000046
 return v*(1+expansion*(t-20))+offset+gauss(st)*tol*.16
}
function metered(state,m,v,t){
 let st=state.metrology
 delivered(m,v)
 if(!st?.active)return v
 return Math.max(1e-6,trueDispense(st,m,v,t)-(st.corrections[machineKey(m,v)]||0))
}
function replicate(st,m,v,t,count,readability){
 oknum(t,5,40,'Water temperature')
 oknum(count,3,50,'Replicates');need(Number.isInteger(count),'Replicates must be an integer.')
 oknum(readability,.001,10,'Readability')
 let density=rho(t),air=.0012,weight=8
 let factor=(1-air/weight)/(density-air)
 let data=[]
 for(let j=0;j<count;j++){
  let q=trueDispense(st,m,v,t),mg=Math.round((q*1000/factor+gauss(st)*readability*.25)/readability)*readability
  data.push({mg,vol:mg*factor/1000})
 }
 let mean=data.reduce((s,p)=>s+p.vol,0)/count
 let sd=Math.sqrt(data.reduce((s,p)=>s+(p.vol-mean)**2,0)/(count-1))
 let bias=mean-v
 let u=Math.hypot(sd/Math.sqrt(count),readability/1000*factor/Math.sqrt(12),.00005*mean)
 return {m,v,t,readability,count,mean,bias,sd,u,data,density,factor}
}
function metrology(){
 let st=lab.metrology||newMetrology(),m=lab.meter=='balance'?'bulb':lab.meter
 modal('Gravimetric calibration',`<p>Use simulated water deliveries to estimate bias, standard deviation and uncertainty. Corrections apply to the selected device and nominal volume. Water density and air buoyancy convert mass to volume.</p>
 <div class="between card"><span>Delivery errors · <b class="mint">${st.active?'Enabled':'Off'}</b></span><button id="toggleErrors">${st.active?'Use nominal volumes':'Enable measurement errors'}</button></div>
 <div class="fields">${select('device','Instrument',Object.entries(meters).map(([k,[t]])=>[k,t]),m)}
 ${field('setVol','Nominal volume · mL',lab.meter=='balance'?10:lab.amount)}
 ${field('reps','Replicates',10)}${field('densityT','Water · °C',20)}${select('resolution','Balance readability',[[.001,'1 µg'],[.01,'0.01 mg'],[.1,'0.1 mg'],[1,'1 mg'],[10,'10 mg']],.1)}
 <div class="card" id="calRange"></div></div>
 <button id="calibrate" class="primary">Run weighings</button>
 <p>Errors affect the bench dispenser and separate pipettes. They exclude the hand burette, automatic scans, balance doses and fill-to-mark. Calibration uses a separate reference reservoir. The model assumes 1.2 kg/m³ air and 8 g/mL reference weights.</p>
 <div id="report"></div>`,true)
 $('toggleErrors').onclick=()=>change(()=>{lab.metrology=st;st.active=!st.active;return 'Volume errors '+(st.active?'enabled':'disabled')},metrology)
 function range(){
  let [name,min,max,step,,fixed]=meters[$('device').value]
  $('calRange').textContent=(fixed?fixed.join(', '):min+'–'+max)+' mL'
 }
 $('device').onchange=()=>{let [,lo,hi,,,fixed]=meters[$('device').value];$('setVol').value=fixed?10:hi;range()};range()
 $('calibrate').onclick=()=>{
  try{
   let meta=clone(st)
   let o=replicate(meta,$('device').value,pickNum('setVol'),pickNum('densityT'),pickNum('reps'),pickNum('resolution'))
   lab.metrology=st;st.seed=meta.seed;st.results.unshift(o);st.results=st.results.slice(0,8);save();report(o)
   $('report').scrollIntoView({block:'start'})
  }catch(e){alertUser(e.message)}
 }
 function report(o){
  let key=machineKey(o.m,o.v)
  $('report').innerHTML=`<h3>Latest calibration · ${meters[o.m][0]} · ${o.v} mL</h3>
  <div class="grid"><div class="card">${line('Mean',fixed(o.mean,6)+' mL')}${line('Bias',fixed(o.bias*1000,3)+' µL')}${line('SD',fixed(o.sd*1000,3)+' µL')}</div>
  <div class="card">${line('Density',fixed(o.density,6)+' g/mL')}${line('U (k = 2)',fixed(o.u*2000,3)+' µL')}${line('Stored offset',fixed(1000*(st.corrections[key]||0),3)+' µL')}</div></div>
  <p>Expanded uncertainty includes repeatability of the mean, scale resolution and an assumed 50 ppm density term. The simulated device has a persistent offset and seeded shot-to-shot variation.</p>
  <div class="grid"><button class="primary" id="applyBias">Store correction and enable</button><button id="clearBias">Remove correction</button></div>
  ${table(['Trial','Apparent mass · mg','Volume · mL','Deviation · µL'],o.data.map((p,i)=>[i+1,fixed(p.mg,3),fixed(p.vol,6),fixed((p.vol-o.v)*1000,3)]))}<button id="exportBias">Export calibrations CSV</button>`
  $('applyBias').onclick=()=>change(()=>{st.corrections[key]=o.bias;st.active=true;return 'Applied '+fixed(-o.bias*1000,3)+' µL correction to '+key},metrology)
  $('clearBias').onclick=()=>change(()=>{delete st.corrections[key];return 'Cleared correction '+key},metrology)
  $('exportBias').onclick=()=>csv('calibrations',[['Device','Nominal mL','Temperature C','Trial','mg','mL','Bias mL','SD mL'],...st.results.flatMap(q=>q.data.map((p,i)=>[q.m,q.v,q.t,i+1,p.mg,p.vol,q.bias,q.sd]))])
 }
 if(st.results[0])report(st.results[0])
}

// Solvent inventory. Aqueous Tol in mmol, upper layer in equivalent neat mL.
// IUPAC/NIST mass fractions expressed as mg/kg. Endpoints held outside each fitted range.
// Retain 526 mg/kg at 25 °C within the reported uncertainty. Fixed reference densities.
function satWaterTol(t){
 let interp=data=>{
  for(let i=1;i<data.length;i++){
   let [a,y]=data[i-1],[b,z]=data[i]
   if(t<=b)return y+(z-y)*(t-a)/(b-a)
  }
  return data.at(-1)[1]
 }
 let a=interp([[0,690],[5,630],[10,590],[20,570],[25,526],[30,590],[40,640],[45,660],[55,860]])/1e6
 let w=interp([[0,250],[10,360],[20,470],[25,550],[30,610],[40,740],[50,980],[60,1500],[70,2100],[80,2900]])/1e6
 return {a,w,rt:a/(1-a)/tolDensity,rw:w/(1-w)*tolDensity}
}
const tolMW=92.1384,tolDensity=.8623,tolM=tolDensity*1000/tolMW,tolSat=.526/tolMW
const isTol=b=>b?.org?.kind=='Tol'
const orgName=b=>isTol(b)?'Toluene':'Octanol'
const totalTol=b=>(b.n.Tol||0)+(isTol(b)?(b.org.v-(b.org.water||0))*tolM:0)
function vaporTol(t){
 const T=t+273.15
 return 100*(T<318?10**(4.14157-1377.578/(T-50.507)):10**(4.07827-1343.943/(T-53.773)))
}
function balanceTol(b){
 let inventory=totalTol(b)
 if(!inventory)return
 need(!b.org||isTol(b),'A mixed octanol–toluene phase is not supported. Use another vessel.')
 need(!b.v||!(b.n.Et>1e-10),'Ternary ethanol–water–toluene equilibrium is not modeled. Use another vessel.')
 let water=Math.max(0,b.v-(b.n.Tol||0)/tolM+(b.org?.water||0))
 let {rt,rw}=satWaterTol(b.t)
 let tol=inventory/tolM
 let minWater=Object.keys(b.n).some(k=>k!='Tol'&&b.n[k]>0)||sum(b.dye)>0?Math.min(water,.0001):0
 let waterAq=clamp((water-rw*tol)/(1-rt*rw),minWater,water)
 let dissolved=Math.min(inventory,waterAq*rt*tolM)
 let upper=(inventory-dissolved)/tolM+water-waterAq
 b.v=waterAq+dissolved/tolM
 if(dissolved>1e-13)b.n.Tol=dissolved;else delete b.n.Tol
 if(upper>1e-10){
  b.org={kind:'Tol',v:upper,water:water-waterAq,n:b.org?.n||{}}
 }else if(b.org){plus(b.n,b.org.n);delete b.org}
}
function addTol(b,v,t=25){
 reserve(b,v)
 need(!b.org||isTol(b),'Use a separate vessel for toluene and octanol.')
 need(!(b.n.Et>1e-10),'Ternary ethanol–water–toluene equilibrium is not modeled.')
 let C=b.v*4.18+(b.org?.v||0)*1.48
 b.t=(C*b.t+v*1.48*t)/(C+v*1.48)
 b.org??={kind:'Tol',v:0,n:{}}
 b.org.v+=v
 balanceTol(b);b.q=0
}
function tolInfo(b){
 let content=totalTol(b),ps=vaporTol(b.t),f=isTol(b)?1:clamp((b.n.Tol||0)/(b.v*satWaterTol(b.t).a*1000/tolMW||1),0,1)
 return {content,ps,mass:content*tolMW,partial:ps*f,upper:isTol(b)?b.org.v:0,dissolved:(b.n.Tol||0)*tolMW}
}
function solventView(){
 let b=A(),a=tolInfo(b)
 let points=[]
 for(let t=1;t<=95;t++)points.push({x:t,ps:vaporTol(t),aq:satWaterTol(t).a*1e6,org:satWaterTol(t).w*1e6})
 modal('Toluene · C₇H₈',`<div class="grid"><div class="card">${line('Molar mass',tolMW+' g/mol')}${line('Density · 25 °C','0.8623 g/mL')}${line('In water at '+fixed(b.t,1)+' °C',fmt(satWaterTol(b.t).a*1e6,1)+' mg/kg')}${line('Neat stock',fmt(tolM,4)+' mol/L')}</div>
 <div class="card"><h4>${label(b)}</h4>${line('Total toluene',fmt(a.mass)+' mg')}${line('Dissolved',fmt(a.dissolved,5)+' mg')}${line('Upper layer',fmt(a.upper,5)+' mL')}${line('Water in upper layer',fmt(1000*(b.org?.water||0))+' mg')}${line('Estimated vapor partial pressure',fmt(a.partial)+' kPa')}</div></div>
 <p>The pale upper layer represents clear liquid toluene. Aqueous readings exclude the upper phase. Mutual solubilities interpolate aqueous and organic mass fractions from IUPAC–NIST. Estimates hold the last data point above 55 °C for toluene in water and above 80 °C for water in toluene. Reference densities are fixed. Vapor pressure follows a temperature-dependent Antoine fit. Partial pressure is a saturation estimate, with linear scaling below saturation and no vapor depletion.</p>
 <p>Use Liquid extraction with a separatory funnel for benzoic acid partitioning. Toluene uses a monomer and dimer model. Other markers have no assigned toluene partition data and remain in water. Mixed organic solvents, reactive chemistry of toluene and distillation of this system are outside the model.</p>
 <div class="grid"><button id="vap">Pressure and solubility curves</button><button onclick="tool('extract')">Liquid extraction</button></div>
 <p><a href="https://webbook.nist.gov/cgi/cbook.cgi?ID=C108883&Type=ANTOINE" target="_blank" rel="noopener">NIST vapor data</a> · <a href="https://pubchem.ncbi.nlm.nih.gov/compound/1140" target="_blank" rel="noopener">PubChem properties</a></p>`,true)
 $('vap').onclick=()=>chart({title:'Toluene · saturation pressure',x:'Temperature · °C',axes:{ps:'Vapor pressure · kPa',aq:'Toluene in water · mg/kg',org:'Water in toluene · mg/kg'},points,info:'Use the channel selector to compare vapor pressure and mutual solubilities.'})
}

function addSolvent(b,ml){
 need(b.type=='funnel','Choose a separatory funnel.')
 reserve(b,ml)
 need(!totalTol(b),'Use a separate vessel for octanol.')
 b.org??={kind:'Oct',v:0,n:{}}
 b.org.v+=ml
}
function extract(b,time,intensity){
 need(b.type=='funnel'&&b.v>0&&b.org?.v>0,'Charge both the aqueous and organic phases first.')
 need(!b.n.Et||b.n.Et/b.v<.25,'The binary solvent model does not accept appreciable ethanol.')
 oknum(time,.01,3600,'Contact time');oknum(intensity,.001,2,'Exchange rate')
 let total=plus({...b.n},b.org.n),s=equilibrium(total,b.v,b.t,false,b.org.v/b.v,b.org.kind)
 let f=-Math.expm1(-time*intensity),before=read(b),out=[]
 for(let k of Object.keys(probes)){
  if(!total[k])continue
  let target=((s.c['org'+k]||0)+(k=='Bz'?2*(s.c.orgBz2||0):0))*b.v,current=b.org.n[k]||0
  let amount=clamp(current+(target-current)*f,0,total[k])
  b.org.n[k]=amount;b.n[k]=total[k]-amount
  out.push({k,amount,portion:amount/total[k],moved:amount-current})
 }
 settleAfter(b,before.mass)
 return out
}
function moveOrganic(b,d,ml){
 need(b!==d&&b.org?.v>0,'Select a charged source and a separate receiver.')
 need(isTol(b)||d.type=='funnel'||d.type=='vial','Choose a separatory funnel or a sample vial.')
 oknum(ml,.00001,b.org.v,'Volume');reserve(d,ml)
 need(!d.org||isTol(b)==isTol(d),'Cannot combine two different organic solvents.')
 need(isTol(b)||!totalTol(d),'Toluene is present in the receiver.')
 d.org??={kind:b.org.kind||'Oct',v:0,n:{}}
 let cap=d.v*4.18+d.org.v*1.48
 d.t=(d.t*cap+ml*1.48*b.t)/(cap+ml*1.48)
 let frac=ml/b.org.v
 if(isTol(b)){
  let wat=(b.org.water||0)*frac
  d.org.water=(d.org.water||0)+wat;b.org.water=(b.org.water||0)-wat
 }
 plus(d.org.n,b.org.n,frac);plus(b.org.n,b.org.n,-frac)
 d.org.v+=ml;b.org.v-=ml
 if(b.org.v<1e-8)delete b.org
 balanceTol(d);balanceTol(b)
}
function lcRun(b,settings){
 let {length,diam,particle,flow,phi0,phi1,ramp,ph,run,volume,wave,plates,stationary}=settings
 oknum(length,25,300,'Column length');oknum(diam,1,10,'Column ID')
 oknum(particle,1.5,10,'Particle diameter');oknum(flow,.05,10,'Flow rate')
 oknum(phi0,0,100,'Initial organic %');oknum(phi1,0,100,'Final organic %')
 oknum(ramp,.1,120,'Ramp time');oknum(ph,1,12,'Eluent pH')
 oknum(run,.5,120,'Run time');oknum(volume,.1,100,'Injection volume')
 oknum(wave,200,400,'Detector wavelength');oknum(plates,.25,2,'Efficiency multiplier')
 need(b.v>=volume/1000,'Insufficient sample for the injection volume.')
 let sample=read(b),analytes=Object.keys(probes).filter(k=>sample.aqTotals[k]>1e-13)
 need(analytes.length,'Load a supported marker from the organics shelf.')
 let area=Math.PI*diam**2/4,voidVol=area*length*.68/1000,t0=voidVol/flow,linear=length/(60*t0)
 let H=particle*(1.1+.72/linear+.42*linear)*.001/plates,N=length/H
 let pressure=180*.001*length*.001*(flow/6e7)/(area*1e-6)*(1-.4)**2/(.4**3*(particle*1e-6)**2)/1e5
 let peaks=[],dt=run/4000
 for(let k of analytes){
  let [name,,,pka,,lambda,ext,lmax,K,S]=probes[k]
  let neutral=pka?1/(1+10**(ph-pka)):1
  let dist=0,tr=0
  for(let i=0;i<=4000;i++){
   let t=dt*i,phi=(phi0+(phi1-phi0)*clamp((t-t0*dist)/ramp,0,1))/100
   let retain=10**(K*stationary-S*phi)*(.018+.982*neutral)
   let dx=dt/t0/(1+retain)
   if(dist+dx>=1){tr=t+dt*(1-dist)/dx;break}
   dist+=dx
  }
  if(tr>run)tr=0
  let sd=Math.hypot(tr/Math.sqrt(N),volume/1000/flow/Math.sqrt(12),.005/flow)
  let mmol=sample.aqTotals[k]/b.v*volume/1000
  let epsilon=ext*Math.exp(-.5*((wave-lambda)/23)**2)
  let areaAU=epsilon*mmol/flow
  peaks.push({k,name,tr,sd,mmol,areaAU,height:areaAU/(sd*Math.sqrt(2*Math.PI))})
 }
 peaks.sort((a,b)=>(a.tr||Infinity)-(b.tr||Infinity))
 let prev=null
 for(let peak of peaks){
  if(prev&&peak.tr)peak.rs=(peak.tr-prev.tr)/(2*(peak.sd+prev.sd))
  prev=peak
 }
 let points=[]
 let times=Array.from({length:821},(_,i)=>i*run/820)
 for(let p of peaks)if(p.tr)for(let i=-18;i<=18;i++){let t=p.tr+p.sd*i/4;if(t>0&&t<run)times.push(t)}
 for(let x of times.sort((a,b)=>a-b)){
  let abs=0
  for(let p of peaks)if(p.tr)abs+=p.height*Math.exp(-.5*((x-p.tr)/p.sd)**2)
  points.push({x,mAU:abs*1000,organic:phi0+(phi1-phi0)*clamp(x/ramp,0,1)})
 }
 return {peaks,t0,N,pressure,points}
}
// Gaussian integral approximation for the timed fraction valve.
function normal(x){
 let v=Math.abs(x)/Math.SQRT2,t=1/(1+.3275911*v)
 let erf=1-(((((1.061405429*t-1.453152027)*t)+1.421413741)*t-.284496736)*t+.254829592)*t*Math.exp(-v*v)
 return (1+Math.sign(x)*erf)/2
}
function collectLC(b,d,config,o,start,end){
 oknum(start,0,config.run);oknum(end,start+.001,config.run)
 need(b!==d,'Choose a different fraction vessel.')
 let ml=(end-start)*config.flow,components={}
 reserve(d,ml)
 let lost=fresh('waste','vial',100)
 transfer(b,lost,config.volume/1000,'clear')
 for(let p of o.peaks)if(p.tr){
  let f=normal((end-p.tr)/p.sd)-normal((start-p.tr)/p.sd)
  components[p.k]=Math.max(0,p.mmol*f)
 }
 // The detector exports a mathematical solvent exchange into an equal volume of water.
 mix(d,ml,components,25)
 return components
}

const meters={
 dispenser:['Bottle dispenser',.1,1000,.01,.002],
 drop:['Dropping pipette',.05,2,.05,.08],
 p20:['P20 micropipette',.002,.02,.00001,.01],
 p200:['P200 micropipette',.02,.2,.0001,.008],
 p1000:['P1000 micropipette',.1,1,.001,.008],
 bulb:['Class A pipette',1,50,1,.0012,[1,2,5,10,20,25,50]],
 burette:['50 mL burette',.01,50,.01,.001],
 cylinder:['Graduated cylinder',1,1000,.5,.005]
}
function delivered(id,v){
 let [label,lo,hi,step,e,allowed]=meters[id]
 oknum(v,lo,hi,label+' (mL)')
 if(allowed)need(allowed.includes(v),'Available sizes in mL: '+allowed.join(', '))
 need(Math.abs(v/step-Math.round(v/step))<1e-6,'Set a multiple of '+step+' mL for this instrument.')
 if(id=='bulb')return ({1:.006,2:.006,5:.01,10:.02,20:.03,25:.03,50:.05})[v]
 return Math.max(step/2,e*v,id=='burette'?.05:0)
}
function centrifuge(b,rpm,radius,time,diameter,excess){
 need(b.type=='cone','Load a centrifuge tube first.')
 need(b.v&&read(b).mass>0,'A suspension is required.')
 oknum(rpm,100,15000,'Rotor speed');oknum(radius,3,18,'Radius')
 oknum(diameter,.01,100,'Diameter');oknum(excess,.01,15,'Density contrast')
 oknum(time,1,7200,'Duration')
 let g=1.118e-5*radius*rpm*rpm
 let viscosity=2.414e-5*10**(247.8/(b.t+133.15))
 let speed=excess*1000*9.80665*g*(diameter*1e-6)**2/(18*viscosity)
 let depth=.075*Math.cbrt(b.cap/15)*b.v/b.cap
 let suspended=b.susp
 b.rpm=0;b.target=null;advance(b,time)
 b.susp=clamp(suspended*(1-speed*time/depth),0,1)
 return {g,speed,fraction:1-b.susp}
}
function filtration(b,d,kind,um,diameter,delta,area,v){
 need(b.v,'Select a liquid feed.')
 need(kind!='vacuum'||d.type=='sidearm','Vacuum filtration needs a filter flask as receiver.')
 oknum(um,.02,50,'Pore rating');oknum(diameter,.01,100,'Particle diameter')
 oknum(delta,1,90,'Pressure drop');oknum(area,1,250,'Filter area')
 let capture=1/(1+(um/diameter)**4)
 let load=read(b).mass*v/b.v/area
 // Effective permeability, not manufacturer-calibrated filter constants.
 let resistance=(1+load*.09)/(clamp(um**1.4,.02,30)*area*.035)
 let sec=v*resistance/(kind=='gravity'?1:delta)
 let mass=read(b).mass*v/b.v*capture
 transfer(b,d,v,'filter',capture)
 return {capture,sec,mass}
}
function heatRun(b,sec,power,eff,loss,receiver=null,coolant=1,inlet=15,hold=0){
 need(!b.org&&!totalTol(b),'Separate the organic layer before heating.')
 need(b.v>.1,'Load a sample first.')
 oknum(sec,1,21600,'Duration');oknum(power,0,3000,'Power')
 oknum(eff,.01,1,'Efficiency');oknum(loss,0,50,'Heat loss')
 if(receiver){
  need(receiver!==b,'Choose a different receiver.')
  need(b.type=='round','Select a charged round-bottom flask for distillation.')
  oknum(coolant,0,10,'Coolant flow');oknum(inlet,1,60,'Coolant inlet')
 }
 let v0=b.v,et=b.n.Et||0,w=(v0-et*.05837)/.01807
 need(w>=-1e-7,'Inconsistent solvent inventory.')
 let m=read(b).mass,dt=sec/500,waterOut=0,etOut=0,vent=0,energy=0,elapsed=0,points=[],holdUp=0
 for(let i=0;i<500;i++){
  let x=et/(w+et),[y,boil]=vle(x),heat=(power*eff-loss*(b.t-25))*dt
  let cp=w*.0753+et*.112+hold
  let used=Math.min(heat,cp*(boil-b.t))
  b.t=Math.max(1,b.t+used/cp);heat-=used
  if(heat>0){
   let latent=40.66*(1-y)+38.56*y,dn=Math.min(heat/latent,(w+et)*.025)
   let de=Math.min(et,dn*y),dw=Math.min(w,dn*(1-y))
   if((et-de)*.05837+(w-dw)*.01807<Math.max(.1,v0*.03))break
   let recovered=receiver?clamp(coolant*4180/60*(boil-inlet)*.68*dt/heat,0,1):0
   et-=de;w-=dw;etOut+=recovered*de;waterOut+=recovered*dw
   vent+=(de*.05837+dw*.01807)*(1-recovered);energy+=dn*latent
   holdUp+=dn
  }
  elapsed+=dt
  if(i%5==0||i==499)points.push({x:elapsed,t:b.t,ml:waterOut*.01807+etOut*.05837,frac:x*100,vap:y*100})
 }
 b.v=et*.05837+w*.01807;b.n.Et=et;b.target=null
 let collected=waterOut*.01807+etOut*.05837
 if(receiver&&collected>1e-9)mix(receiver,collected,{Et:etOut},inlet+4)
 settleAfter(b,m)
 return {elapsed,vent,collected,removed:v0-b.v,energy,etOut,points}
}
// Ethanol/water vapor-liquid equilibrium at 1 atm. Piecewise linear in liquid mole fraction.
const xyT=[[0,0,100],[.019,.17,95.5],[.0721,.3891,89],[.0966,.4375,86.7],[.1238,.4704,85.3],[.1661,.5089,84.1],[.2337,.5445,82.7],[.3273,.5826,81.5],[.3965,.6122,80.7],[.5079,.6564,79.8],[.5732,.6841,79.3],[.6763,.7385,78.74],[.7472,.7815,78.41],[.8943,.8943,78.15],[1,1,78.3]]
function vle(x){
 for(let j=1;j<xyT.length;j++){
  let [a,y,t]=xyT[j-1],[b,z,u]=xyT[j]
  if(x<=b){let f=(x-a)/(b-a);return [y+(z-y)*f,t+(u-t)*f]}
 }
 return [1,78.3]
}
const electrodes={Ni:[-.257,2,58.693],Pb:[-.126,2,207.2],Zn:[-.7628,2,65.38],Cu:[.34,2,63.546],Ag:[.7996,1,107.868],Fe:[-.447,2,55.845],Mn:[-1.185,2,54.94]}
function potential(b,m){
 let a=read(b).a[m]
 need(a>0,'Missing '+basis[m][0]+' in vessel '+b.id+'.')
 let [E,z]=electrodes[m]
 return E+.00008617333*(273.15+b.t)/z*Math.log(a)
}
function cellRun(left,right,L,R,load,internal,sec){
 need(left!==right,'Choose two half-cells.')
 oknum(load,.1,1e6,'Load (Ω)');oknum(internal,.1,1e5,'Internal resistance (Ω)');oknum(sec,0,86400,'Duration')
 let initial=potential(right,R)-potential(left,L),sign=Math.sign(initial)
 let charge=0,work=0,points=[],voltage=initial,dt=sec/80
 for(let i=0;i<=80;i++){
  voltage=potential(right,R)-potential(left,L)
  let amps=voltage/(load+internal)
  points.push({x:i*dt,emf:voltage,amp:amps*1000,work})
  if(!sec||sign*voltage<=1e-8||i==80)break
  let an=sign>0?left:right,ca=sign>0?right:left,A=sign>0?L:R,C=sign>0?R:L
  let dn=Math.min(Math.abs(amps)*dt/96.48533,ca.n[C]*electrodes[C][1]*.1)
  if(dn<1e-12)break
  // Ideal KNO3 bridge supplies the charge-compensating ions.
  let ma=read(an).mass,mc=read(ca).mass
  plus(an.n,{[A]:1/electrodes[A][1],NO3:1},dn)
  plus(ca.n,{[C]:-1/electrodes[C][1],K:1},dn)
  settleAfter(an,ma);settleAfter(ca,mc)
  charge+=dn*96.48533;work+=Math.abs(amps)*load*dn*96.48533
 }
 let metal=sign>0?R:L
 return {initial,charge,work,voltage,points,metal,mg:charge/96.48533*electrodes[metal][2]/electrodes[metal][1]}
}

// Approximate chromophores for teaching. Band centres in nm, Gaussian width in nm,
// extinction estimates in L/(mol cm); spectra are synthetic, not calibrated library spectra.
function spectrum(b){
 let r=read(b),c=r.c,bands=[]
 let peak=(m,amp,at,width)=>{if(m&&at)bands.push([m*amp,at,width])}
 peak((c.Cu||0)+(c.CuSO41||0)+(c.CuCl1||0)+(c.CuAc1||0)+(c.CuAc2||0),12,805,128)
 for(let n=1;n<=4;n++)peak(c['CuN'+n],24+9*n,790-46*n,85)
 peak(c.FeSCN,4700,447,46);peak(c.FeSCN,850,520,63)
 peak((c.Fe3||0)+(c.Fe3OH1||0)+(c.Fe3Cl1||0)+(c.Fe3SO41||0),180,362,55)
 peak(c.Fe,2.4,707,75);peak(c.Mn,1.2,530,45)
 peak(c.MnO4,2400,528,32);peak(c.MnO4,1300,556,16)
 peak(c.Cr6,4800,372,45);peak(c.HCr6,1500,350,45);peak(c.Cr2O7,3000,352,50);peak(c.Cr2O7,370,445,60)
 let cr=(c.Cr||0)+(c.CrOH1||0);peak(cr,14,575,55);peak(cr,16,408,45)
 peak(c.I3,26400,353,40);peak(c.I3,1100,460,60);peak(c.I2,750,460,50)
 peak(c.Ni,2.2,720,80);peak(c.Ni,5.2,395,45);for(let n=3;n<=6;n++)peak(c['NiN'+n],6,580,60)
 peak(c.Co,4.8,510,50);peak(c.CuEDTA,90,735,110)
 peak(c.H2EBT,15000,530,60);peak((c.MgEBT||0)+(c.CaEBT||0),15000,530,60);peak(c.HEBT,15000,615,65);peak(c.EBT,12000,470,60)
 if(b.dye.Starch)peak((c.I3||0)+(c.I2||0)*.3,40000,600,85)
 for(let [k,val] of Object.entries(b.dye)){
  if(indicators[k].pKa==null)continue
  let {pKa,acid,base}=indicators[k],baseFrac=1/(1+10**(pKa-r.p))
  peak(val/b.v*(1-baseFrac),32500,acid,37);peak(val/b.v*baseFrac,39000,base,42)
 }
 let scatter=b.v?r.mass*b.susp/b.v*.38:0
 return (nm,path=1,haze=true)=>{
  let sum=haze?scatter*(550/nm)**1.6:0
  for(let [amp,at,width] of bands)sum+=amp*Math.exp(-.5*((nm-at)/width)**2)
  return sum*path
 }
}
function shade(b){
 let r=read(b),spec=spectrum(b),path=clamp(Math.cbrt(b.cap)*.54,.5,5)
 let absorb=[654,536,446].map(l=>spec(l,path,false))
 let rgb=absorb.map((a,i)=>Math.round([172,219,251][i]*10**(-.56*a)))
 let max=Math.max(...absorb),haze=b.v?1-Math.exp(-r.mass*b.susp/b.v):0
 let main=Object.entries(r.s).sort(([a,m],[c,n])=>n*phases[c].mw-m*phases[a].mw)[0]
 let solid=main?phases[main[0]].color:'#e9f0fc'
 let metal=Object.entries(b.el||{}).sort(([a,m],[c,n])=>n*elSolids[c].mw-m*elSolids[a].mw)[0]
 if(metal&&metal[1]*elSolids[metal[0]].mw>(main?main[1]*phases[main[0]].mw:0))solid=elSolids[metal[0]].color
 let col=rgb.map((a,i)=>Math.round(a*(1-haze)+parseInt(solid.slice(1+i*2,3+i*2),16)*haze))
 return {color:'rgb('+col.join(',')+')',alpha:clamp(.2+max*.9+haze*.75,.22,.98),solid}
}
function optics(b,blank,nm,path){
 need(b.v>0,'Load the sample first.')
 oknum(nm,380,900,'Wavelength');oknum(path,.1,10,'Optical path')
 let s=spectrum(b),z=blank?spectrum(blank):()=>0
 let A=(w)=>s(w,path)-z(w,path)
 let points=[]
 for(let w=380;w<=900;w+=2)points.push({x:w,abs:A(w),tr:100*10**-A(w)})
 let peak=points.reduce((a,b)=>a.abs>b.abs?a:b).x
 return {points,abs:A(nm),tr:100*10**-A(nm),peak}
}

// Saved samples are independent virtual references. Splitting a live sample conserves material.
function nextLetter(s){
 let id=Array.from('ABCDEFGHIJKLMNOPQRSTUVWXYZ').find(k=>!s.b.some(b=>b.id==k))
 need(id,'All 26 rack slots are in use.');return id
}
function snapshotMaterial(b){
 let copy=clone(b)
 need(copy.v||copy.org||read(copy).mass||elMass(copy),'Select a sample with material in it.')
 Object.assign(copy,{rpm:0,air:false,target:null,q:0,gas:0})
 return copy
}
function addReference(s,b,name){
 let bank=s.bank??=[]
 need(name.trim().length>0&&name.length<=40,'Enter a sample name.')
 need(bank.length<100,'Up to 100 samples can be saved in one file.')
 bank.unshift({...snapshotMaterial(b),name:name.trim()})
}
function instantiate(s,ref,factor=1){
 let b=snapshotMaterial(ref)
 oknum(factor,.0001,10000,'Scale factor')
 need((b.v+(b.org?.v||0))*factor<=b.cap+1e-8,'Scaled volume exceeds this container’s capacity.')
 b.id=nextLetter(s)
 b.v*=factor
 for(let dict of [b.n,b.dye,b.cake,b.el||{},b.org?.n||{}])for(let key of Object.keys(dict))dict[key]*=factor
 if(b.org){b.org.v*=factor;if(b.org.water)b.org.water*=factor}
 clean(b);read(b)
 s.b.push(b);s.sel=s.b.length-1
 return b
}
function divideSample(s,src,count,vol,mode,type,cap){
 oknum(count,1,26-s.b.length,'Number of portions');need(Number.isInteger(count),'Enter a whole number of portions.')
 need(src.v>0,'A liquid sample is required.')
 need(!src.org,'Separate the liquid layers before splitting. Use the extraction tools to move a layer.')
 oknum(vol,.0001,Math.min(src.v/count,cap),'Portion (mL)')
 need(types[type]?.[1].includes(cap),'Select a container size.')
 let ids=[]
 for(let j=0;j<count;j++){
  let part=fresh(nextLetter(s),type,cap)
  part.name=(src.name||src.id)+' / '+(j+1)
  transfer(src,part,Math.min(src.v,vol),mode)
  s.b.push(part);ids.push(part.id)
 }
 return ids
}
function sampleBank(){
 let bank=lab.bank||[],b=A()
 modal('Saved samples',`<p>Keep a reference to any mixture, including its solids, indicators and liquid layers. Opening a copy adds material to the sandbox. Use Split for a transfer that reduces the original.</p>
 <div class="between"><label style="flex:1">Name for sample ${b.id}<input id="bankName" type="text" maxlength="40" value="${esc(b.name||'Sample '+b.id+' · '+duration(lab.seconds))}"></label><button class="primary" id="capture">Save sample</button></div><h3>Library · ${bank.length} saved</h3>`+
 (bank.length?table(['Name','mL','pH','°C','Solid · mg',''],bank.map((v,i)=>[esc(v.name),fmt(v.v+(v.org?.v||0)),fixed(read(v).p,3),fixed(v.t),fmt(read(v).mass),`<button onclick="referenceView(${i})">Open</button>`])):'<p>Saved samples travel with your lab JSON and stay available when you start a new bench.</p>'),true)
 $('capture').onclick=()=>change(()=>{addReference(lab,b,$('bankName').value);return 'Stored '+lab.bank[0].name+' from '+b.id},sampleBank)
}
function referenceView(i){
 let v=lab.bank[i],r=read(v)
 modal(esc(v.name),`<div class="card">${line('Vessel',types[v.type][0]+' · '+v.cap+' mL')}${line('Water phase',fmt(v.v)+' mL')}${v.org?line(orgName(v),fmt(v.org.v)+' mL'):''}${line('pH',fixed(r.p,4))}${line('Solids',fmt(r.mass)+' mg')}</div>
 <p>Make an independent copy in a new vessel. The saved sample stays unchanged. The original temperature and proportions are preserved. Attached equipment is disconnected.</p>
 ${field('scaleRef','Amount multiplier',1)}<p></p><div class="grid"><button id="spawnCopy" class="primary">Create copy</button><button onclick="compareView('r${i}')">Compare with ${A().id}</button><button onclick="sampleBank()">All saved samples</button><button id="forgetRef">Remove reference</button></div>`)
 $('spawnCopy').onclick=()=>change(()=>{let out=instantiate(lab,v,pickNum('scaleRef'));return 'Sandbox copy · '+v.name+' × '+fmt(pickNum('scaleRef'))+' → '+out.id})
 $('forgetRef').onclick=()=>change(()=>{lab.bank.splice(i,1);return 'Removed reference '+v.name},sampleBank)
}
function splitView(){
 let b=A()
 modal('Split sample '+b.id,`<p>Available aqueous volume · ${fmt(b.v)} mL. Each portion goes into a separate new container. Any remainder stays in ${b.id}.</p><div class="fields">
 ${field('parts','Portions',2)}${field('partVol','Each · mL',+(b.v/3).toFixed(4))}
 ${select('partType','Container',Object.entries(types).map(([k,[t]])=>[k,t]),'vial')}${select('partCap','Capacity · mL',[])}
 ${select('partMode','Solids carried over',[['mix','Homogeneous suspension'],['decant','Suspended fraction only'],['clear','Clear liquid only']],'mix',true)}</div><p id="splitPreview"></p><button class="primary" id="divide">Split into portions</button>`)
 function refreshSizes(){
  let sizes=types[$('partType').value][1]
  $('partCap').innerHTML=opts(sizes.map(n=>[n,n]),sizes.find(n=>n>=+$('partVol').value)||sizes.at(-1))
 }
 function preview(){
  let v=+$('parts').value*+$('partVol').value
  $('splitPreview').textContent=fmt(v,5)+' mL total · '+fmt(b.v-v,5)+' mL remaining · '+(26-lab.b.length)+' rack slots free'
 }
 $('partType').onchange=refreshSizes;$('parts').oninput=preview;$('partVol').oninput=()=>{refreshSizes();preview()};refreshSizes();preview()
 $('divide').onclick=()=>change(()=>{
  let ids=divideSample(lab,b,pickNum('parts'),pickNum('partVol'),$('partMode').value,$('partType').value,+$('partCap').value)
  return 'Split '+b.id+' → '+ids.join(', ')+' · '+fmt(pickNum('partVol'),5)+' mL each'
 })
}
function compareView(key){
 let b=A(),items=[...lab.b.map((v,i)=>['v'+i,v,label(v)]).filter(([,v])=>v!==b),...(lab.bank||[]).map((v,i)=>['r'+i,v,'Saved · '+esc(v.name)])]
 modal('Compare with '+label(b),select('baseline','Reference',items.map(([k,,l])=>[k,l]),key)+'<div id="comparison"></div><p></p><button id="compareCSV">Export comparison CSV</button>',true)
 function update(){
  let [,a,l]=items.find(([k])=>k==$('baseline').value),x=read(a),y=read(b)
  let rows=[['Water phase · mL',a.v,b.v],['Upper layer · mL',a.org?.v||0,b.org?.v||0],['pH',x.p,y.p],['Temperature · °C',a.t,b.t],['Solid · mg',x.mass,y.mass],['Conductivity · mS/cm',a.v?x.ec:null,b.v?y.ec:null],['Ionic strength · M',a.v?x.I:null,b.v?y.I:null]]
  let union=(d,e)=>[...new Set([...Object.keys(d),...Object.keys(e)])]
  for(let k of union(x.s,y.s))rows.push([phases[k].label+' · mg',(x.s[k]||0)*phases[k].mw,(y.s[k]||0)*phases[k].mw])
  for(let k of union(x.c,y.c).sort((i,j)=>Math.abs((y.c[j]||0)-(x.c[j]||0))-Math.abs((y.c[i]||0)-(x.c[i]||0)))){
   if(Math.max(x.c[k]||0,y.c[k]||0)>1e-12)rows.push([ions[k].label+' · mM',a.v?(x.c[k]||0)*1000:null,b.v?(y.c[k]||0)*1000:null])
  }
  let header=['Measurement','Reference',b.id,'Δ vs reference']
  let values=rows.map(([name,m,n])=>[name,m,n,m==null||n==null?null:n-m])
  $('comparison').innerHTML='<p>Differences are selected sample minus reference. Dissolved concentrations refer to the water phase.</p>'+table(header,values.map(([name,m,n,d])=>[name,fmt(m,6),fmt(n,6),'<span style="color:'+(d>0?'#77dec4':d<0?'#ffae9d':'inherit')+'">'+(d>0?'+':'')+fmt(d,6)+'</span>']))
  $('compareCSV').onclick=()=>csv('comparison',[header,...values])
 }
 $('baseline').onchange=update;update()
}

// Protocols: title, domain, objective, method, starting aliquots, stock, nominal volume and molarity, success predicate.
const protocols=[
 ['Open bench','Sandbox','Explore the three prepared samples.','A contains copper sulfate, B contains bromothymol blue in a phosphate buffer, and C contains phenolphthalein in base. Try sodium hydroxide in A. Open Equipment for more tools.',[['CuSO4',120,.06],['NaH2P',45,.05],['NaOH',70,.03]],'NaOH',10,.1],
 ['Clean bench','Sandbox','Start a new investigation.','Use Glassware to add vessels. Search stocks by name or formula. Select a vessel and dispense.',[],'water',50,0],
 ['Find the endpoint','Titrimetry','Bring A to pH 7.00 ± 0.03.','Use the burette on the 25 mL, 0.100 M acid sample. Inspect the derivative curve. Heat of neutralization shifts the endpoint slightly.',[['HCl',25,.1]],'NaOH',25,.1,(a,r)=>a.n.Cl>2.49&&Math.abs(r.p-7)<.03&&a.n.Na>2.49],
 ['Build an acetate buffer','Acid–base','Prepare a buffer in A with pH 4.75 ± 0.03.','Start with 25 mL of 0.1 M acetic acid. Try half-neutralization, then compensate for activity. Compare ideal and corrected pH in Analysis.',[['HAc',25,.1]],'NaOH',12.5,.1,(a,r)=>a.n.Ac>=2.49&&r.c.HAc>.01&&Math.abs(r.p-4.75)<.03],
 ['Recover chalk','Gravimetry','Isolate 490–501 mg of calcium carbonate in A.','Combine carbonate with calcium chloride in A. Filter the full slurry into an empty receiver. The retained solids stay in A. Check the dry mass.',[['CaCl2',50,.1]],'Na2CO3',50,.1,(a,r)=>!a.v&&r.s.CaC>4.89&&r.mass<=501],
 ['Dissolve the precipitate','Coordination','Bind over 65% of the copper in A as tetraammine.','Begin with copper sulfate. Add ammonia in stages. Follow the hydroxide suspension, then inspect the dissolved ammine complexes at high ligand concentration.',[['CuSO4',20,.005]],'NH3',10,1,(a,r)=>a.n.Cu>.099&&r.c.CuN4*a.v/a.n.Cu>.65],
 ['Amphoteric aluminum','Speciation','Convert over 95% of Al in A to Al(OH)₄⁻.','Add base in small portions and inspect the phases after each dose. A solid forms at intermediate pH and dissolves in excess base.',[['AlCl3',25,.02]],'NaOH',5,.1,(a,r)=>a.n.Al>.49&&r.c.AlOH4*a.v/a.n.Al>.95],
 ['Grow crystals','Crystallization','Produce 1–3 g of niter in A at 20 °C.','Weigh 5 g KNO₃ into 10 mL of water. Use a bath to reach 50 °C, then cool to 20 °C. Watch the saturation change.',[['water',10,0]],'KNO3',10,.1,(a,r)=>r.s.Niter>10&&r.s.Niter<29.7&&Math.abs(a.t-20)<.15],
 ['Collect a fraction','Distillation','Collect 10–30 mL in B, enriched to at least 25% ethanol by volume.','The round-bottom flask holds 100 mL of a 2 M ethanol solution. Use the still, set coolant flow and heat input, then look at the head temperature and distillate.',[['Et',100,2]],'water',20,0,(a,r,b)=>b.v>=10&&b.v<=30&&b.n.Et*.05837/b.v>.25&&a.v<91],
 ['Build a Daniell cell','Electrochemistry','Deposit at least 5 mg of Cu from B.','A contains zinc sulfate. B contains copper sulfate. Connect zinc on the left and copper on the right. Set the load and run a discharge. Watch the ion balances and cell potential.',[['ZnSO4',100,.1],['CuSO4',100,.1]],'ZnSO4',10,.1,(a,r,b)=>a.n.Zn>10.0787&&b.n.Cu<9.9213&&b.n.K>.157],
 ['Pellet a suspension','Centrifugation','Recover a pellet with over 99% of solids settled in A.','Add 5 mL of 0.1 M carbonate to the calcium solution. Use a centrifuge to separate the suspension. Decant the supernatant into B.',[['CaCl2',5,.1]],'Na2CO3',5,.1,(a,r,b)=>a.susp<.01&&r.mass>40&&b.v>5],
 ['Dilute a standard','Volumetry','Make exactly 100 mL of 10.00 mM NaCl in B.','Use the Class A pipette to transfer an aliquot from the 0.1 M standard in A. Bring B to its calibration line with water.',[['NaCl',50,.1]],'water',10,0,(a,r,b)=>Math.abs(b.v-100)<1e-6&&Math.abs(b.n.Na-1)<.001&&Math.abs(b.n.Cl-1)<.001],
 ['Red complex','Spectrophotometry','Reach an absorbance of 0.55 ± 0.05 at 447 nm, 1 cm in A.','The cuvette contains dilute acidified ferric nitrate. Dose thiocyanate with a micropipette. Use the spectrometer to read the simulated band.',[['FeNit',2,.002]],'KSCN',.03,.01,(a,r)=>r.c.FeSCN>0&&Math.abs(spectrum(a)(447)-.55)<.05],
 ['Degas a sample','Gas transfer','Release at least 1 mmol of CO₂ from A.','Enable exchange with room air and stir the carbonated sample. Advance time and compare pH with the covered sample B.',[['CO2',100,.025],['CO2',100,.025]],'water',10,0,a=>a.gas>=1],
 ['Invert sugar','Kinetics','Bring the rotation of A below zero at 1 dm.','A contains acidified sucrose. Set the bath to 60 °C, then use the polarimeter to monitor rotation over 1800 seconds. B is a control with no added acid.',[['Suc',50,.2],['Suc',50,.2]],'Suc',10,.1,(a,r)=>a.n.Fru>7&&rotation(a)<0],
 ['Prime a transfer line','Flow systems','Deliver 20.00 ± 0.01 mL of the saline feed into B.','Connect A to B with a pump. Select Fill to target mL and set 20. Advance time far enough to fill the tubing and the receiver. Inspect the tubing inventory before draining.',[['NaCl',50,.1]],'NaCl',10,.1,(a,r,b)=>Math.abs(b.v-20)<.01&&a.v<29.99&&Math.abs(b.n.Cl-2)<.001],
 ['Hand titration','Volumetric analysis','Place A within ± 0.05 pH of neutral by manual addition.','A contains 0.100 M acid. Fill the burette with the solution in B. The tip starts empty. Prime it before resetting the counter. Deliver in coarse strokes and step down near the transition.',[['HCl',10,.1],['NaOH',50,.1]],'NaOH',10,.1,(a,r,b)=>b.v<40&&Math.abs(r.p-7)<.05&&a.n.Na>.99],
 ['Partition a mixture','Solvent extraction','Extract at least 88% of benzoic acid while leaving at least 80% of caffeine in A’s water phase.','A contains 25 mL each of 5 mM benzoic acid and caffeine. Add octanol with Liquid extraction. Compare the aqueous and upper-layer inventories, then change pH and repeat.',[['Bz',25,.005]],'NaOH',2,.1,a=>(a.org?.n.Bz||0)>.11&&a.n.Caf>=.1],
 ['Collect the first peak','Chromatography','Isolate over 2 nmol of caffeine in B at over 99% marker purity.','A contains a four-component marker standard. Preview Liquid chromatography and use the fraction valve to collect the first peak in B. Inspect B in Full analysis.',[['Caf',10,.001]],'Caf',1,.001,(a,r,b)=>b.n.Caf>2e-6&&b.n.Caf/sum(b.n)>.99&&a.v<40],
 ['Explore toluene','Phase equilibrium','Transfer 35–40% of the benzoic acid into the upper layer.','A is a separatory funnel with 100 mL of 0.010 M benzoic acid. Use Toluene from the solvent shelf. After adding it, use Liquid extraction to mix and settle. Inspect both phases and the vapor pressure curve.',[['Bz',100,.01]],'Tol',10,tolM,a=>isTol(a)&&a.org.n.Bz>.35&&a.org.n.Bz<.40],
 ['Resolve a heat pulse','Calorimetry','Transfer 275–285 J to the cup in A, keeping the final temperature above 25.5 °C.','A and B hold 50 mL of 0.1 M acid and base respectively. Use Mix solutions in the calorimeter. Compare probe lag, thermal leakage and the adiabatic prediction.',[['HCl',50,.1],['NaOH',50,.1]],'water',10,0,a=>a.q>275&&a.q<285&&a.t>25.5],
 ['Cool by dissolution','Calorimetry','Measure a cooling pulse of at least 100 J from the salt in A.','Select Dissolve salt in the calorimeter and use potassium chloride in the water sample. Inspect the negative heat pulse and the temperature trace.',[['water',50,0]],'KCl',10,.1,a=>a.q< -100&&a.n.K>6],
 ['Silver tree','Redox','Deposit at least 200 mg of silver metal in A.','A holds 50 mL of 0.05 M silver nitrate. Weigh copper turnings into it. The solution turns blue as copper(II) forms and silver deposits. Inspect the Solids tab and the reaction line under the meter.',[['AgNO3',50,.05]],'mCu',150,0,a=>(a.el?.Ag||0)*107.868>=200],
 ['Zinc meets acid','Redox','Release at least 5 mmol of hydrogen from A.','A holds 50 mL of 1 M hydrochloric acid. Weigh zinc granules into it. Watch the temperature, pH and gas evolved in the Setup tab. Try copper too: it stays unreacted.',[['HCl',50,1]],'mZn',400,0,a=>(a.gasOut?.H2||0)>=5],
 ['Permanganate titration','Redox titration','Oxidize over 99.9% of the iron(II) in A with less than 0.01 mmol excess permanganate.','A holds 25 mL of 0.1 M iron(II) sulfate acidified with sulfuric acid. Titrate with 0.02 M KMnO₄. The first lasting pink marks the end point. Confirm with the spectrometer at 528 nm.',[['FeSO4',25,.1]],'KMnO4',25,.02,a=>(a.n.Fe3||0)>2.4975&&(a.n.Fe||0)<.0025&&(a.n.MnO4||0)<.01],
 ['Iodometric titration','Redox titration','Reduce over 99.9% of the iodine in A with less than 0.05 mmol excess thiosulfate.','A holds 20 mL of 0.05 M iodine in potassium iodide with starch. Titrate with 0.1 M sodium thiosulfate until the blue-black color disappears.',[['I2sol',20,.05]],'Na2S2O3',20,.1,a=>(a.n.I2||0)<.001&&(a.n.S2O3||0)<.05&&(a.n.S4O6||0)>.99],
 ['Water hardness','Complexometry','Reach the EBT end point in A: over 90% of the indicator free, with less than 0.01 mmol excess EDTA.','A holds hard water with calcium and magnesium, buffered near pH 10 with ammonia, plus Eriochrome Black T. Titrate with 0.01 M EDTA until wine red turns blue.',[['CaCl2',50,.002]],'Na2EDTA',15,.01,(a,r)=>{let free=((r.c.HEBT||0)+(r.c.EBT||0)+(r.c.H2EBT||0))*a.v;return a.n.EBT>0&&free/a.n.EBT>.9&&a.n.EDTA>0&&a.n.EDTA-a.n.Ca-a.n.Mg<.01}],
 ['Mohr titration','Precipitation titration','Precipitate over 99% of the chloride in A and stop once red Ag₂CrO₄ appears, with less than 0.05 mmol excess silver.','A holds 25 mL of 0.05 M sodium chloride with potassium chromate indicator. Titrate with 0.05 M silver nitrate. White AgCl forms first, then red-brown silver chromate marks the end point.',[['NaCl',25,.05]],'AgNO3',25,.05,(a,r)=>(r.s.AgCrO4||0)>0&&(r.s.AgCl||0)>.99*a.n.Cl&&a.n.Ag-a.n.Cl<.05],
 ['Catalytic decomposition','Redox','Release at least 2 mmol of oxygen from the peroxide in A.','A holds 50 mL of 0.1 M hydrogen peroxide, which is stable on its own. Weigh in a little manganese dioxide. The catalyst stays unchanged while oxygen bubbles off.',[['H2O2',50,.1]],'mMnO2',50,0,a=>(a.gasOut?.O2||0)>=2]
]
const extraSetup={
 'Permanganate titration':b=>dose(b[0],'H2SO4',10,1),
 'Iodometric titration':b=>dose(b[0],'Starch',.5),
 'Water hardness':b=>{dose(b[0],'MgCl2',1,.05);dose(b[0],'NH4Cl',5,1);dose(b[0],'NH3',5,6);dose(b[0],'EBTind',.5,.002)},
 'Mohr titration':b=>dose(b[0],'K2CrO4',.5,.1)
}
function setup(i){
 let p=protocols[i],b=[fresh('A'),fresh('B','flask'),fresh('C')]
 if(i===19)b[0]=fresh('A','funnel',250)
 if(i===17)b[0]=fresh('A','funnel',125)
 if(i===18)b[1]=fresh('B','vial',5)
 if(i===8)b[0]=fresh('A','round',250)
 if(i===10)b[0]=fresh('A','cone',15)
 if(i===11)b[1]=fresh('B','volumetric',100)
 if(i===12)b[0]=fresh('A','cell',4)
 p[4].forEach((row,j)=>dose(b[j],...row))
 if(i===0){dose(b[1],'Na2HP',65,.05);dose(b[1],'BTB',.7);dose(b[2],'PP',.4)}
 if(i===2)dose(b[0],'BTB',.15)
 if(i===17)dose(b[0],'Caf',25,.005)
 if(i===18)for(let k of ['Bz','Van','MP'])dose(b[0],k,10,.001)
 if(i===14){dose(b[0],"HCl",50,.2);dose(b[1],"water",50,0)}
 if(i===16)dose(b[0],"BTB",.05)
 if(i===12)dose(b[0],'HNO3',.1,.5)
 extraSetup[p[0]]?.(b)
 return {schema:2,b,i,seconds:0,ppm:425,log:[],note:'',scan:null,sel:0,stock:p[5],amount:p[6],M:p[7],meter:i==12?'p200':stock[p[5]].metal?'balance':'dispenser',temp:25}
}

const paths={
 bench:'M3 4h7v7H3zM14 4h7v7h-7zM3 15h7v6H3zM14 15h7v6h-7z',
 book:'M5 3h15v18H5zM3 7h4M3 12h4M3 17h4M10 8h6',
 glass:'M6 3v15q0 3 3 3t3-3V3M4 3h10M6 13h6M16 4v14q0 3 2 3t2-3V4M15 3h6',
 flask:'M8 2h8M10 2v8L3 20q-1 2 2 2h14q3 0 2-2l-7-10V2M7 15h10',
 drop:'M12 2Q4 12 4 15a8 8 0 0 0 16 0Q20 12 12 2Z',
 filter:'M3 4h18l-7 9v6l-4 2v-8zM7 9h10',
 transfer:'M2 8h18l-5-5M22 16H4l5 5',
 trash:'M3 6h18M6 6l1 15h10l1-15M9 6V3h6M10 10v7m4-7v7',
 bath:'M9 14V5a3 3 0 0 1 6 0v9a5 5 0 1 1-6 0M12 10v8',
 graph:'M3 3v18h18M6 16l5-6 4 3 6-8',
 undo:'M4 9h11a6 6 0 0 1 0 12h-4M9 4 4 9l5 5',
 redo:'M20 9H9a6 6 0 0 0 0 12h4M15 4l5 5-5 5',
 play:'M6 3v18l14-9Z',pause:'M7 4v16M17 4v16',next:'M3 5v14l11-7Z M19 4v16',
 rack:'M3 3h18v18H3zM3 12h18M8 7h8M8 16h8',
 weigh:'M4 10h16l2 10H2Z M6 4q6 6 12 0M12 7v3M8 14h8v3H8Z',
 stir:'M4 4v11h16V4M5 9q3-2 7 0t7 0M9 12h6M3 18h18v3H3Z',
 optics:'M2 12h6M16 12h6M9 3h6v18H9zM2 8l5 2M2 16l5-2M17 10l5-2M17 14l5 2',
 titrate:'M9 2v13h6V2M9 6h3M9 10h3M6 17h12M12 15v7',
 kit:'M2 7h20v14H2zM8 7V3h8v4M2 12h20M10 11v3h4v-3',
 search:'M19 10a8 8 0 1 1-16 0 8 8 0 1 1 16 0 M16 16l6 6',
 distill:'M4 3h6M6 3v10a5 5 0 1 0 3 0V6l13 8M12 6l-2 4 8 4 2-4ZM18 17v5h4v-5',
 cell:'M2 10v12h8V10M14 10v12h8V10M6 18V3h4M14 3h4v15M8 15v-5q4-5 8 0v5M11 2l2 2',
 spin:'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0M12 3v4M4 16l4-2M20 16l-4-2',
 probe:'M4 3h12v10H4zM7 6h6M8 13v6q0 3 3 3h6q3 0 3-3V6M18 7h4v9h-4Z',
 air:'M2 8h11a3 3 0 1 0-3-3M1 12h19a2 2 0 1 0-2-2M4 16h10a3 3 0 1 1-3 3',
 pipette:'M4 17l12-12 3 3-12 12-5 2ZM14 4l6 6M16 5l3-3 3 3-3 3M7 15l2 2',
 lamp:'M3 17h18v5H3ZM6 14Q9 11 6 8T6 2M12 14Q15 11 12 8T12 2M18 14Q21 11 18 8T18 2',
 close:'M6 6l12 12M18 6 6 18',more:'M4 5h16M4 12h16M4 19h16',
 time:'M21 13a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 8v5l3 2M10 1h4'
}
function icon(k,w=16){return `<svg aria-hidden="true" width="${w}" height="${w}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.7"><path d="${paths[k]||paths.flask}"/></svg>`}
function bottle(a){
 let c=a.hue||({Salts:'#71d8c3',Acids:'#ff9079',Bases:'#ab99fc',Organics:'#f4cb79'}[a.g]||'#cae4f4')
 return `<svg width="30" height="41" viewBox="0 0 32 44"><rect x="8" y="1" width="16" height="8" rx="2" fill="#adbccc"/><path d="M11 2v6m3-6v6m4-6v6m3-6v6" stroke="#718296"/><path d="M10 9v3Q3 14 3 18v21q0 3 3 3h20q3 0 3-3V18q0-4-7-6V9Z" stroke="#c4d2df" fill="#3b4857"/><rect x="5" y="17" width="22" height="24" rx="3" fill="${c}" opacity=".74"/><path d="M4 22h24v13H4" fill="#f0f3ef"/><path d="M9 25h14v3H9" fill="${c}"/><path d="M9 30h10m-10 2h14" stroke="#869298"/><path d="M7 16v22" stroke="white" stroke-width="2" opacity=".46"/><path d="M25 17v23" stroke="#101923" stroke-width="3" opacity=".3"/></svg>`
}
// Vertical profiles [height from bottom, inside radius]. Calibrate liquid level by integrating frusta.
const shape={
 funnel:[[0,5],[33,5],[44,15],[126,70],[144,76],[162,71],[181,56],[200,20],[220,20]],
 beaker:[[0,63],[3,73],[10,78],[168,78]],
 flask:[[0,69],[4,84],[10,89],[18,88],[133,28],[212,28]],
 sidearm:[[0,69],[4,84],[10,89],[18,88],[133,28],[212,28]],
 tube:[[0,1],[4,13],[12,21],[22,24],[213,24]],
 cylinder:[[0,24],[4,29],[210,29]],
 volumetric:[[0,37],[5,48],[15,56],[35,63],[55,60],[75,51],[101,23],[113,14],[218,14]],
 vial:[[0,32],[4,38],[108,38],[119,27],[144,27]],
 dish:[[0,60],[7,74],[21,85],[58,99]],
 cone:[[0,4],[59,32],[205,32]],
 cell:[[0,25],[154,25]],
 round:[[0,4],[4,24],[15,46],[34,63],[58,73],[75,75],[94,72],[115,63],[135,46],[149,23],[215,23]]
}
function profile(b){
 const points=shape[b.type],height=points.at(-1)[0],scale=clamp((b.cap/250)**.13,.68,1.09)
 let r=h=>{
  for(let i=1;i<points.length;i++){
   let [y,w]=points[i-1],[z,x]=points[i]
   if(h<=z)return w+(x-w)*(h-y)/(z-y)
  }
  return points.at(-1)[1]
 }
 let calibrated=b.type=='volumetric'?172:Math.floor(height*.91),map=[0]
 for(let i=1;i<=calibrated;i++)map.push(map[i-1]+r(i-.5)**2)
 let level=f=>{let amount=map.at(-1)*f,i=map.findIndex(x=>x>=amount)
  return i<0?calibrated:i==0?0:i-1+(amount-map[i-1])/(map[i]-map[i-1])}
 return {height,r,scale,level,points}
}
function drawVessel(b,selected=false,mini=false){
 const {height,r,scale,level,points}=profile(b),{solid,alpha,color}=shade(b),result=read(b)
 let uid=(mini?'m':'g')+b.id,w=r(height),y=230-height,h=level(b.v/b.cap),top=230-h,width=r(h),radius=Math.max(...points.map(x=>x[1]))
 let side=(sign,shrink=1)=>points.map(([z,x])=>[110+x*sign*shrink,230-z])
 let outline='M'+side(-1).reverse().concat(side(1)).join('L')+'Z'
 let depth=b.type=='cell'?2:Math.max(2,width*.108)
 let grad=(k,stops)=>`<linearGradient id="${k+uid}">${stops.map(([pos,a,col])=>`<stop offset="${pos}%" stop-color="${col||'#e1f7ff'}" stop-opacity="${a}"/>`).join('')}</linearGradient>`
 let ticks='',divisions=b.type=='cylinder'?50:b.type=='volumetric'?1:b.type=='flask'||b.type=='sidearm'?5:b.type=='cone'||b.type=='tube'?5:b.type=='beaker'?10:0
 for(let i=1;i<=divisions;i++){
  let f=i/divisions,z=level(f),a=r(z),Y=230-z,major=divisions==1||i%(divisions>=50?10:divisions==10?2:1)==0
  let X=110+a*.74,L=major?Math.min(21,a*.65):a*.2
  ticks+=`<path d="M${X} ${Y}h-${divisions==1?a*1.6:L}" stroke="${divisions==1?'#ff906a':'#fff'}" stroke-opacity=".88" stroke-width="${major?1.4:.8}"/>`
  if(major)ticks+=`<text x="${X-L-4}" y="${Y+3}" font-size="9.8" fill="#fff" text-anchor="end">${+(f*b.cap).toFixed(2)}</text>`
 }
 let sediment=result.mass*(1-b.susp)+elMass(b),bed=230-clamp(Math.cbrt(sediment)*1.15,2,40)
 let oil=b.org?level((b.v+b.org.v)/b.cap):0
 let base=b.type=='funnel'||b.type=='cylinder'||b.type=='cone'||b.type=='tube'||b.type=='round'
 let bubbles=b.air&&result.c.CO2>.0002||b.t>75||b.fizz>0
 return `<svg viewBox="0 0 220 254"><defs><clipPath id="clip${uid}"><path d="${outline}"/></clipPath>
 ${grad('wall',[[0,.7],[1,.18],[4,.36],[6,.04],[12,.12],[16,.32],[18,.09],[35,.02],[62,.01],[79,.08],[88,.21],[92,.06],[96,.35],[98,.1],[100,.6]])}
 ${grad('liq',[[0,.55,'#061834'],[12,.08,'#122642'],[40,.03],[64,.09],[91,.28,'#04102c'],[100,.59,'#071634']])}
 <radialGradient id="sd${uid}"><stop stop-color="#000" stop-opacity=".85"/><stop offset="1" stop-color="#080d10" stop-opacity="0"/></radialGradient></defs>
 <ellipse cx="110" cy="232" rx="105" ry="18" fill="url(#sd${uid})"/>
 ${selected?`<ellipse cx="110" cy="231" rx="99" ry="15" stroke="#64f7d1" opacity=".52" fill="#6bf2c1" fill-opacity=".08"/>`:''}
 <g transform="translate(110 230) scale(${scale}) translate(-110 -230)">
 ${base?'<path d="M57 225l12-9h82l12 9v8H57Z" fill="#5c6e84" stroke="#97aabd"/><path d="M65 227h90" stroke="#283b4d" stroke-width="4"/>':''}
 ${b.type=='sidearm'?'<path d="M138 50l54-22 4 10-58 22Z" fill="#aacbdf44" stroke="#bfd7de"/>':''}
 <path d="${outline}" fill="#9dbedb" fill-opacity=".045" stroke="#bcd5e4" stroke-width="1.8"/>
 <g clip-path="url(#clip${uid})">
 ${oil?`<rect y="${230-oil}" width="220" height="${oil-h}" fill="${isTol(b)?'#cedeef':'#ffc468'}" opacity="${isTol(b)?.44:.68}"/><ellipse cx="110" cy="${230-oil}" rx="${r(oil)}" ry="5" fill="${isTol(b)?'#e6f1ff':'#ffe2ac'}" opacity=".8"/>`:''}
 ${b.v?`<rect y="${top}" width="220" height="235" fill="${color}" opacity="${alpha}"/><rect y="${top}" width="220" height="235" fill="url(#liq${uid})"/>
 <ellipse cx="110" cy="${top}" rx="${width}" ry="${depth}" fill="${color}" fill-opacity="${alpha}" stroke="#d5faff" stroke-opacity=".77"/>
 ${bubbles?Array.from({length:10},(_,i)=>`<circle class="bubble" cx="${110+width*.76*Math.sin(17*i)}" cy="222" r="${1+i%3}" style="animation-delay:-${i*.33}s" stroke="white" fill="none"/>`).join(''):''}`:''}
 ${sediment>.00001?`<path d="M0 238V${bed}q40 -5 88 0t140 0V238Z" fill="${solid}"/>`:''}
 ${b.rpm?'<rect x="88" y="218" width="44" height="9" fill="white" rx="4" class="spin"/>':''}
 <path d="${outline}" fill="url(#wall${uid})"/>
 <path d="M${side(-1,.91).join('L')}M${side(1,.89).join('L')}" stroke="#effaff" opacity=".55" stroke-width="2.6" fill="none"/>
 <ellipse cx="110" cy="224" rx="${r(6)}" ry="6" fill="none" stroke="#d5edff" stroke-width="2.5" opacity=".48"/>
 ${ticks}</g><ellipse cx="110" cy="${y}" rx="${w+3}" ry="${Math.max(3,w*.105)}" fill="#28364799" stroke="#d6e3eb" stroke-width="2.5"/>
 <ellipse cx="110" cy="${y+2}" rx="${w-1}" ry="${Math.max(2,w*.095)}" fill="none" stroke="#98abb9"/>
 ${b.type=='vial'?'<path d="M80 92h60M80 96h60M80 100h60" stroke="#d2e4f1" stroke-width="2"/>':''}
 ${b.type=='funnel'?'<path d="M85 206h50" stroke="#87e5de" stroke-width="6"/><path d="M20 220V90H52M14 220h55" stroke="#92a3b7" stroke-width="7" fill="none"/>':''}
 </g></svg>`
}


const fmt=(x,d=3)=>x==null?'—':Math.abs(x)<10**(-d)&&x!==0?x.toExponential(2):String(+x.toFixed(d))

function samplePoint(b,x){let r=read(b);return {x,rotation:rotation(b),p:r.p,t:b.t,ec:r.ec,mg:r.mass,gas:b.gas,sed:r.mass*(1-b.susp),ml:b.v}}
const lcDefaults={length:150,diam:4.6,particle:5,flow:1,phi0:15,phi1:75,ramp:10,ph:3,run:15,volume:10,wave:260,plates:1,stationary:1}
let a=fresh('A');dose(a,'HCl',25,.1);{let t=clone(a),pts=[samplePoint(t,0)];for(let i=1;i<=60;i++){let x=Math.min(i*.5,30);dose(t,'NaOH',x-pts.at(-1).x,.1,25);pts.push(samplePoint(t,x))}let best=0,slope=-1;pts.forEach((p,i)=>{let q=pts[Math.max(i-1,0)],z=pts[Math.min(i+1,60)];p.der=(z.p-q.p)/(z.x-q.x);if(Math.abs(p.der)>slope){slope=Math.abs(p.der);best=p.x}});console.log('titrate best='+best+' slope='+slope+' p30='+pts.at(-1).p)}
a=fresh('A');let b=fresh('B','flask');dose(a,'HCl',50,.1);dose(b,'NaOH',50,.1);{let o=calorimetry(a,b,{mode:'mix',ml:50,Ccup:20,loss:.4,ambient:25,lag:2,delay:10,sec:120});console.log('cal q='+o.q+' T='+o.temp+' leak='+o.leak)}
a=fresh('A','round',250);b=fresh('B','flask');dose(a,'Et',100,2);{let o=heatRun(a,400,220,.7,.45,b,1,15,65);console.log('still collected='+o.collected+' removed='+o.removed+' etOut='+o.etOut+' Bv='+b.v)}
a=fresh('A','funnel',125);dose(a,'Bz',25,.005);dose(a,'Caf',25,.005);addSolvent(a,10);{let o=extract(a,60,.1);console.log('oct Bz='+o[0].amount+' Caf='+o[1].amount)}
a=fresh('A','funnel',250);dose(a,'Bz',100,.01);dose(a,'Tol',10,9.36);{let o=extract(a,60,.1);console.log('tol Bz='+o[0].amount+' orgV='+a.org.v+' v='+a.v)}
a=fresh('A');for(let k of ['Bz','Van','MP','Caf'])dose(a,k,10,.001);{let o=lcRun(a,{...lcDefaults});console.log('lc t0='+o.t0+' N='+o.N+' P='+o.pressure,o.peaks.map(p=>'['+p.k+' tr='+p.tr+' sd='+p.sd+']').join(' '))}
a=fresh('A');b=fresh('B','flask');dose(a,'ZnSO4',100,.1);dose(b,'CuSO4',100,.1);{let o=cellRun(a,b,'Zn','Cu',20,5,600);console.log('cell E0='+o.initial+' Q='+o.charge+' mg='+o.mg)}
a=fresh('A','cell',4);dose(a,'FeNit',2,.002);dose(a,'HNO3',.1,.5);dose(a,'KSCN',.03,.01);{let o=optics(a,null,447,1);console.log('optics A='+o.abs+' peak='+o.peak);let s=shade(a);console.log('shade',s.color,s.alpha)}
{let st=newMetrology();let o=replicate(st,'bulb',10,20,10,.1);console.log('rep mean='+o.mean+' sd='+o.sd+' seed='+st.seed)}
