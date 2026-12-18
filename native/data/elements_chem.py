#!/usr/bin/env python3
"""Curated element data for the Vitra "elements" module.

Run:  python3 native/data/elements_chem.py   (writes native/modules/elements_data.h)

Physical data come from elements_wikipedia.txt, nuclide half-lives from nuclides_wikipedia.txt,
E° from potentials.txt and hydrolysis constants from hydrolysis.txt (all stored copies of the cited
pages). Everything else is labelled with its origin code; the app shows these codes as citations:

  W   Wikipedia, Standard electrode potential (data page)      -> source "wiki-e0"
  S   Saylor / CRC appendix of reduction potentials            -> source "saylor-e0"
  BM  Baes & Mesmer 1976 via Wikipedia "Hydrolysis constant"   -> source "wiki-hydrolysis"
  BE  Brown & Ekberg 2016 via the same page                    -> source "wiki-hydrolysis"
  NBS NBS tables of thermodynamic properties (Wagman 1982), recalled, not re-fetched -> "nbs-recall"
  R   literature value recalled from standard compilations, not re-fetched           -> "lit-recall"
  NU  NUBASE / NNDC decay data, recalled                                              -> "nubase-recall"
  A   estimate by analogy with neighbouring elements                                  -> "vitra-model"
  M   Vitra model parameter (rates calibrated to demonstrations)                      -> "vitra-model"
"""
import math, os, re

HERE = os.path.dirname(os.path.abspath(__file__))
NA = 6.02214076e23

# ---------------------------------------------------------------------------------------------
# Stock form per element.
#  kind: X existing metal reagent | M metal with a couple | I inert element solid | G gas, vented
#        D dissolved radioactive gas | S supplied only as a compound or solution | F fluorine
#        C chlorine | B bromine | J iodine
#  shape: "g0.3" grains/pieces of 0.3 cm, "s0.01" foil/ribbon 0.01 cm thick, "p0.01" fine powder
#  avail: largest amount one dispense may hold, as text with unit (g, mg, ug, ng, atoms)
# ---------------------------------------------------------------------------------------------
E = {}
def el(sym, kind, form, shape="g0.3", avail="100 g", hazard="", note="", existing=None, kH=0, kW=0, oxPassive=0):
    E[sym] = dict(kind=kind, form=form, shape=shape, avail=avail, hazard=hazard, note=note, existing=existing,
                  kH=kH, kW=kW, oxPassive=oxPassive, ion=None, cpd=None, hyd=None, solid=None, E0=None, cplx=[], dfH=None)

def ion(sym, bid, label, z, lam=None, new=True, E0=None, dfH=None, hyd=None, solid=None, cplx=()):
    """E0 = (value, src) for ion/metal; dfH = (kJ/mol, src); hyd = (log*K1, src);
       solid = (label, log*Ks (solid + zH+ = ion), src, nu-per-formula-of-ion, mw) ; cplx = [(id, label, nu, logK, src)]"""
    e = E[sym]
    e['ion'] = dict(id=bid, label=label, z=z, lam=lam if lam is not None else (50 * abs(z) if z > 0 else 70 * max(1, abs(z))), new=new)
    e['E0'] = E0; e['dfH'] = dfH; e['hyd'] = hyd; e['solid'] = solid; e['cplx'] = list(cplx)

def cpd(sym, name, formula, nu, mw, phase=None):
    E[sym]['cpd'] = dict(name=name, formula=formula, nu=nu, mw=mw, phase=phase)

# ---- hydrogen, noble gases, nitrogen, oxygen --------------------------------------------------
el('H', 'G', 'Hydrogen (gas cylinder)', avail='50 g', hazard='Extremely flammable gas; forms explosive mixtures with air (4–75 %).',
   note='Bubbled through the solution. H₂ does not reduce anything here without a catalyst, so it leaves as gas.')
for s, n in [('He', 'Helium'), ('Ne', 'Neon'), ('Ar', 'Argon'), ('Kr', 'Krypton'), ('Xe', 'Xenon')]:
    el(s, 'G', n + ' (gas cylinder)', avail='50 g', hazard='Asphyxiant in enclosed spaces; compressed-gas cylinder.',
       note='Chemically inert under bench conditions: bubbled through and vented.')
el('N', 'G', 'Nitrogen (gas cylinder)', avail='50 g', hazard='Asphyxiant in enclosed spaces.', note='Inert at room temperature: bubbled through and vented.')
el('O', 'G', 'Oxygen (gas cylinder)', avail='50 g', hazard='Strong oxidizer; accelerates fires.',
   note='Bubbled through and vented. Slow oxidations by dissolved O₂ (Fe²⁺, sulfite) are not modelled.')

# ---- alkali metals ------------------------------------------------------------------------------
el('Li', 'M', 'Lithium metal (wire, under oil)', 'g0.3', '25 g', 'Reacts with water releasing H₂; corrosive LiOH forms.', kH=1, kW=.03)
ion('Li', 'Li', 'Li⁺', 1, new=False, E0=(-3.0401, 'W'), dfH=(-278.49, 'NBS'))
el('Na', 'M', 'Sodium metal (cubes, under oil)', 'g0.5', '25 g', 'Reacts vigorously with water: H₂ and heat, may ignite; NaOH forms.', kH=1, kW=.3)
ion('Na', 'Na', 'Na⁺', 1, new=False, E0=(-2.71, 'W'), dfH=(-240.12, 'NBS'))
el('K', 'M', 'Potassium metal (pieces, under oil)', 'g0.4', '10 g', 'Reacts violently with water; the hydrogen usually ignites (lilac flame). Old samples can form explosive superoxide.', kH=1, kW=3)
ion('K', 'K', 'K⁺', 1, new=False, E0=(-2.931, 'W'), dfH=(-252.38, 'NBS'))
el('Rb', 'M', 'Rubidium metal (ampoule, under argon)', 'g0.3', '1 g', 'Ignites in air; explosive reaction with water.', kH=1, kW=10)
ion('Rb', 'Rb', 'Rb⁺', 1, 77.8, E0=(-2.98, 'W'), dfH=(-251.17, 'NBS'), hyd=(-14.5, 'A'))
cpd('Rb', 'Rubidium chloride', 'RbCl', 'Rb:1 Cl:1', 120.92)
el('Cs', 'M', 'Caesium metal (ampoule, under argon)', 'g0.3', '1 g', 'Ignites in air; explosive reaction with water, even with ice.', kH=1, kW=30)
ion('Cs', 'Cs', 'Cs⁺', 1, 77.2, E0=(-3.026, 'W'), dfH=(-258.28, 'NBS'), hyd=(-14.7, 'A'))
cpd('Cs', 'Caesium chloride', 'CsCl', 'Cs:1 Cl:1', 168.36)
el('Fr', 'S', 'Francium-223 in dilute HCl (from an ²²⁷Ac generator)', avail='1e7 atoms',
   hazard='Radioactive (β⁻, 22 min). Only ever handled as trace atoms; no weighable sample has existed.',
   note='Behaves as the heaviest alkali ion, Fr⁺. At atom scale it takes no part in the speciation.')
ion('Fr', 'Fr', 'Fr⁺', 1, 80, E0=(-2.9, 'W'), hyd=(-14.7, 'A'))
cpd('Fr', 'Francium-223 chloride (trace)', '²²³FrCl', 'Fr:1 Cl:1', 258.45)

# ---- alkaline earth -----------------------------------------------------------------------------
el('Be', 'M', 'Beryllium metal (flakes)', 'g0.2', '10 g', 'Very toxic: inhaled dust causes chronic beryllium disease; carcinogen.', kH=1e-4)
ion('Be', 'Be', 'Be²⁺', 2, 90, E0=(-1.847, 'W'), dfH=(-382.8, 'NBS'), hyd=(-5.10, 'BM'), solid=('Be(OH)₂', 6.69, 'BM', 'Be:1 H:-2', 43.03))
cpd('Be', 'Beryllium sulfate tetrahydrate', 'BeSO₄·4H₂O', 'Be:1 SO4:1', 177.14)
el('Mg', 'X', 'Magnesium ribbon', existing='mMg')
el('Ca', 'M', 'Calcium metal (granules)', 'g0.3', '100 g', 'Reacts with water releasing H₂ (steady fizzing); Ca(OH)₂ forms.', kH=1, kW=.01)
ion('Ca', 'Ca', 'Ca²⁺', 2, new=False, E0=(-2.868, 'W'), dfH=(-542.83, 'NBS'))
el('Sr', 'M', 'Strontium metal (pieces, under oil)', 'g0.3', '25 g', 'Reacts with water releasing H₂.', kH=1, kW=.03)
ion('Sr', 'Sr', 'Sr²⁺', 2, new=False, E0=(-2.899, 'W'), dfH=(-545.80, 'NBS'))
el('Ba', 'M', 'Barium metal (pieces, under oil)', 'g0.3', '25 g', 'Reacts with water releasing H₂; soluble barium compounds are toxic.', kH=1, kW=.1)
ion('Ba', 'Ba', 'Ba²⁺', 2, new=False, E0=(-2.912, 'W'), dfH=(-537.64, 'NBS'))
el('Ra', 'S', 'Radium-226 chloride', avail='10 ug',
   hazard='Radioactive (α, 1600 y) with γ-emitting progeny; bone seeker. Releases radon-222 gas continuously.',
   note='Co-precipitates with BaSO₄, as in the Curies\' separation.')
ion('Ra', 'Ra', 'Ra²⁺', 2, 133.6, E0=(-2.8, 'W'), dfH=(-527.6, 'NBS'), hyd=(-13.5, 'A'),
    cplx=[('s:RaSO4', 'RaSO₄', 'Ra:1 SO4:1', -10.38, 'R')])
cpd('Ra', 'Radium-226 chloride', '²²⁶RaCl₂', 'Ra:1 Cl:2', 296.9)

# ---- group 3 and lanthanides ----------------------------------------------------------------------
def ln(sym, name, E0, Esrc, dfH, hyd, hsrc, ks, ksrc, salt, saltF, saltMw, avail='25 g', kW=1e-4):
    el(sym, 'M', name + ' metal (chips)', 'g0.3', avail, 'Flammable as powder; reacts slowly with water and quickly with acids.', kH=1e-3, kW=kW)
    ion(sym, sym, sym + '³⁺', 3, 200, E0=(E0, Esrc), dfH=dfH, hyd=(hyd, hsrc), solid=(sym + '(OH)₃', ks, ksrc, sym + ':1 H:-3', None))
    cpd(sym, salt, saltF, sym + ':1 Cl:3' if 'Cl' in saltF else sym + ':1 NO3:3', saltMw)
el('Sc', 'M', 'Scandium metal (chips)', 'g0.3', '10 g', 'Reacts with acids; powder flammable.', kH=1e-3, kW=1e-5)
ion('Sc', 'Sc', 'Sc³⁺', 3, 192, E0=(-2.077, 'W'), dfH=(-614.2, 'NBS'), hyd=(-4.3, 'BM'), solid=('ScO(OH)', 9.4, 'BM', 'Sc:1 H:-3', 75.96))
cpd('Sc', 'Scandium chloride', 'ScCl₃', 'Sc:1 Cl:3', 151.31)
el('Y', 'M', 'Yttrium metal (chips)', 'g0.3', '25 g', 'Reacts with acids; powder flammable.', kH=1e-3, kW=1e-4)
ion('Y', 'Y', 'Y³⁺', 3, 186, E0=(-2.372, 'W'), dfH=(-723.4, 'NBS'), hyd=(-7.7, 'BM'), solid=('Y(OH)₃', 17.32, 'BE', 'Y:1 H:-3', 139.93))
cpd('Y', 'Yttrium chloride hexahydrate', 'YCl₃·6H₂O', 'Y:1 Cl:3', 303.36)
ln('La', 'Lanthanum', -2.379, 'W', (-707.1, 'NBS'), -8.5, 'BM', 20.3, 'BM', 'Lanthanum nitrate hexahydrate', 'La(NO₃)₃·6H₂O', 433.01)
ln('Ce', 'Cerium', -2.336, 'W', (-696.2, 'NBS'), -8.3, 'BM', 18.5, 'BE', 'Cerium(III) nitrate hexahydrate', 'Ce(NO₃)₃·6H₂O', 434.22)
ln('Pr', 'Praseodymium', -2.353, 'W', (-704.6, 'NBS'), -8.1, 'A', 19.4, 'A', 'Praseodymium chloride heptahydrate', 'PrCl₃·7H₂O', 373.77)
ln('Nd', 'Neodymium', -2.323, 'W', (-696.2, 'NBS'), -8.0, 'BM', 18.6, 'BM', 'Neodymium chloride hexahydrate', 'NdCl₃·6H₂O', 358.69)
el('Pm', 'S', 'Promethium-147 chloride in dilute HCl', avail='1 ug', hazard='Radioactive (β⁻, 2.62 y). No stable isotope exists; once used in luminous paint.')
ion('Pm', 'Pm', 'Pm³⁺', 3, 200, E0=(-2.30, 'S'), hyd=(-7.95, 'A'), solid=('Pm(OH)₃', 17.5, 'A', 'Pm:1 H:-3', None))
cpd('Pm', 'Promethium-147 chloride', '¹⁴⁷PmCl₃', 'Pm:1 Cl:3', 253.35)
ln('Sm', 'Samarium', -2.304, 'W', (-691.6, 'NBS'), -7.9, 'BM', 16.5, 'BM', 'Samarium chloride hexahydrate', 'SmCl₃·6H₂O', 364.81)
ln('Eu', 'Europium', -1.991, 'W', (-605.0, 'NBS'), -7.8, 'A', 16.0, 'A', 'Europium chloride hexahydrate', 'EuCl₃·6H₂O', 366.41, kW=.003)
ln('Gd', 'Gadolinium', -2.279, 'W', (-686.0, 'NBS'), -7.8, 'A', 15.6, 'A', 'Gadolinium chloride hexahydrate', 'GdCl₃·6H₂O', 371.70)
ln('Tb', 'Terbium', -2.28, 'W', (-682.8, 'NBS'), -7.7, 'A', 15.6, 'A', 'Terbium chloride hexahydrate', 'TbCl₃·6H₂O', 373.38)
ln('Dy', 'Dysprosium', -2.295, 'W', (-699.0, 'NBS'), -7.6, 'A', 15.6, 'A', 'Dysprosium chloride hexahydrate', 'DyCl₃·6H₂O', 376.95)
ln('Ho', 'Holmium', -2.33, 'W', (-705.0, 'NBS'), -7.6, 'A', 15.4, 'A', 'Holmium chloride hexahydrate', 'HoCl₃·6H₂O', 379.38)
ln('Er', 'Erbium', -2.331, 'W', (-705.4, 'NBS'), -7.5, 'A', 15.0, 'A', 'Erbium chloride hexahydrate', 'ErCl₃·6H₂O', 381.71)
ln('Tm', 'Thulium', -2.319, 'W', (-697.9, 'NBS'), -7.4, 'A', 14.8, 'A', 'Thulium chloride hexahydrate', 'TmCl₃·6H₂O', 383.38)
ln('Yb', 'Ytterbium', -2.19, 'W', (-674.5, 'NBS'), -7.3, 'A', 14.6, 'A', 'Ytterbium chloride hexahydrate', 'YbCl₃·6H₂O', 387.49)
ln('Lu', 'Lutetium', -2.28, 'W', (-665.0, 'NBS'), -7.3, 'A', 14.5, 'A', 'Lutetium chloride hexahydrate', 'LuCl₃·6H₂O', 389.42)

# ---- actinides (all supplied as compounds or solutions, the way laboratories hold them) ----------
def an(sym, form, avail, hazard, bid, label, z, E0=None, hyd=None, solid=None, salt=None, note='', lam=None):
    el(sym, 'S', form, avail=avail, hazard=hazard, note=note)
    ion(sym, bid, label, z, lam, E0=E0, hyd=hyd, solid=solid)
    if salt: cpd(sym, *salt)
an('Ac', 'Actinium-227 chloride in dilute HCl', '1 ug', 'Radioactive (β⁻ and α progeny); intensely radiotoxic.', 'Ac3', 'Ac³⁺', 3,
   E0=(-2.20, 'S'), hyd=(-10.4, 'R'), solid=('Ac(OH)₃', 20.5, 'A', 'Ac3:1 H:-3', None), salt=('Actinium-227 chloride', '²²⁷AcCl₃', 'Ac3:1 Cl:3', 333.35),
   note='The most basic trivalent ion: it hydrolyses less than La³⁺.')
an('Th', 'Thorium nitrate pentahydrate', '25 g', 'Weakly radioactive (α, 1.4×10¹⁰ y); keep dust down.', 'Th', 'Th⁴⁺', 4, lam=220,
   E0=(-1.899, 'S'), hyd=(-3.20, 'BM'), solid=('ThO₂', 6.3, 'BM', 'Th:1 H:-4', 264.04),
   salt=('Thorium nitrate pentahydrate', 'Th(NO₃)₄·5H₂O', 'Th:1 NO3:4', 570.13))
an('Pa', 'Protactinium-231 in HCl/HF solution', '1 mg', 'Radioactive (α, 3.28×10⁴ y), highly radiotoxic; very scarce.', 'PaO', 'PaO(OH)²⁺', 2, lam=100,
   salt=('Protactinium(V) chloride solution', '²³¹Pa(V) in HCl', 'PaO:1 Cl:2', 335.4),
   note='Pa(V) hydrolyses and sticks to glass and colloids unless complexed by fluoride; that behaviour is not modelled.')
an('U', 'Uranyl nitrate hexahydrate (depleted uranium)', '25 g', 'Weakly radioactive (α, 4.5×10⁹ y) and chemically toxic to the kidneys.', 'UO2', 'UO₂²⁺', 2, lam=64,
   E0=None, hyd=(-5.25, 'R'), solid=('UO₃·2H₂O (schoepite)', 5.0, 'R', 'UO2:1 H:-2', 322.06),
   salt=('Uranyl nitrate hexahydrate', 'UO₂(NO₃)₂·6H₂O', 'UO2:1 NO3:2', 502.13),
   note='Uranyl fluoresces green under UV light.')
an('Np', 'Neptunium-237 as NpO₂⁺ in dilute HNO₃', '10 mg', 'Radioactive (α, 2.1×10⁶ y); radiotoxic.', 'NpO2', 'NpO₂⁺', 1, lam=50,
   hyd=(-11.3, 'R'), solid=('NpO₂OH(am)', 5.3, 'R', 'NpO2:1 H:-1', 286.0),
   salt=('Neptunium(V) nitrate solution', '²³⁷NpO₂NO₃', 'NpO2:1 NO3:1', 331.0))
an('Pu', 'Plutonium-239 as Pu⁴⁺ in HNO₃', '1 mg', 'Radioactive (α, 24 110 y), extremely radiotoxic if inhaled; fissile and under safeguards.', 'Pu', 'Pu⁴⁺', 4, lam=220,
   hyd=(0.6, 'R'), solid=('PuO₂(am,hyd)', -2.33, 'R', 'Pu:1 H:-4', 271.0),
   salt=('Plutonium(IV) nitrate solution', '²³⁹Pu(NO₃)₄', 'Pu:1 NO3:4', 487.0),
   note='Only Pu(IV) is modelled; Pu(III), Pu(V) and Pu(VI) can coexist in real solutions.')
an('Am', 'Americium-241 chloride in dilute HCl', '100 ug', 'Radioactive (α + 60 keV γ, 432 y); the source in ionization smoke detectors.', 'Am', 'Am³⁺', 3,
   E0=(-2.048, 'S'), hyd=(-7.22, 'BE'), solid=('Am(OH)₃(am)', 16.9, 'BE', 'Am:1 H:-3', 292.0), salt=('Americium-241 chloride', '²⁴¹AmCl₃', 'Am:1 Cl:3', 347.35))
an('Cm', 'Curium-244 chloride in dilute HCl', '10 ug', 'Radioactive (α, 18.1 y) and noticeably self-heating (2.8 W/g).', 'Cm', 'Cm³⁺', 3,
   E0=(-2.04, 'W'), hyd=(-7.6, 'R'), solid=('Cm(OH)₃', 16.9, 'A', 'Cm:1 H:-3', None), salt=('Curium-244 chloride', '²⁴⁴CmCl₃', 'Cm:1 Cl:3', 350.35))
an('Bk', 'Berkelium-249 chloride in dilute HCl', '1 ug', 'Radioactive (β⁻, 330 d); world supply is tens of milligrams.', 'Bk', 'Bk³⁺', 3,
   E0=(-2.01, 'A'), hyd=(-7.5, 'A'), solid=('Bk(OH)₃', 16.5, 'A', 'Bk:1 H:-3', None), salt=('Berkelium-249 chloride', '²⁴⁹BkCl₃', 'Bk:1 Cl:3', 355.35))
an('Cf', 'Californium-252 chloride in dilute HCl', '100 ng', 'Radioactive (α and spontaneous fission, 2.65 y); intense neutron source (2.3×10⁶ n/s per µg).', 'Cf', 'Cf³⁺', 3,
   E0=(-1.94, 'W'), hyd=(-7.5, 'A'), solid=('Cf(OH)₃', 16.5, 'A', 'Cf:1 H:-3', None), salt=('Californium-252 chloride', '²⁵²CfCl₃', 'Cf:1 Cl:3', 358.35))
an('Es', 'Einsteinium-253 chloride in dilute HCl', '10 ng', 'Radioactive (α, 20.5 d); so intense that samples damage their own crystal structure.', 'Es', 'Es³⁺', 3,
   E0=(-1.91, 'S'), hyd=(-7.5, 'A'), solid=('Es(OH)₃', 16.5, 'A', 'Es:1 H:-3', None), salt=('Einsteinium-253 chloride', '²⁵³EsCl₃', 'Es:1 Cl:3', 359.35))
an('Fm', 'Fermium-257 in dilute HCl (reactor-produced)', '1e9 atoms', 'Radioactive (α, 100.5 d). Never produced in weighable amounts.', 'Fm3', 'Fm³⁺', 3,
   E0=(-1.89, 'S'), hyd=(-7.5, 'A'), salt=('Fermium-257 (trace)', '²⁵⁷Fm³⁺', 'Fm3:1 Cl:3', 363.35))
an('Md', 'Mendelevium-258 atoms in dilute HCl', '1e6 atoms', 'Radioactive (α, 51.6 d). Made atom by atom in accelerators.', 'Md', 'Md³⁺', 3,
   E0=(-1.65, 'S'), salt=('Mendelevium-258 (atoms)', '²⁵⁸Md³⁺', 'Md:1 Cl:3', 364.35), note='Md³⁺ can be reduced to Md²⁺ (not modelled).')
an('No', 'Nobelium-259 atoms in dilute HCl', '1000 atoms', 'Radioactive (α, 58 min). Made atom by atom.', 'No', 'No²⁺', 2,
   E0=(-2.50, 'S'), salt=('Nobelium-259 (atoms)', '²⁵⁹No²⁺', 'No:1 Cl:2', 329.9), note='Unlike the other actinides, nobelium is most stable as No²⁺ in water.')
an('Lr', 'Lawrencium-266 atoms', '100 atoms', 'Radioactive (spontaneous fission, 11 h). Made atom by atom.', 'Lr', 'Lr³⁺', 3,
   E0=(-1.96, 'W'), salt=('Lawrencium-266 (atoms)', '²⁶⁶Lr³⁺', 'Lr:1 Cl:3', 372.35))

# ---- superheavy elements: atoms produced on line at heavy-ion accelerators ----------------------
SH = [('Rf', 'Rf⁴⁺', 4, 'Cl:4', 10, 'Behaves like Zr and Hf (group 4) in atom-at-a-time ion-exchange and extraction experiments. Hydrolysis here uses hafnium\'s constants; relativistic calculations predict Rf hydrolyses slightly less than Zr and Hf.',
       [('RfOH', 'RfOH³⁺', 'Rf:1 H:-1', -0.26), ('RfOH4', 'Rf(OH)₄(aq)', 'Rf:1 H:-4', -3.75), ('RfOH5', 'Rf(OH)₅⁻', 'Rf:1 H:-5', -17.2)]),
      ('Db', 'Db(OH)₅(aq)', 0, '', 10, 'Group 5 chemistry like Nb, Ta and Pa in atom-at-a-time experiments (oxo and halide complexes; volatile DbOCl₃). Like tantalum it never exists as a free 5+ ion; hydrolysis here uses Ta(V)\'s constant.',
       [('DbOH6', 'Db(OH)₆⁻', 'Db:1 H:-1', -9.6)]),
      ('SgO4', 'SgO₄²⁻', -2, '', 10, 'Sg(VI) behaves like Mo and W, as neutral or anionic oxo-fluoride complexes (GSI 1997), but forms SgO₄²⁻ less readily than tungsten. Protonation here uses tungstate\'s constants.',
       [('HSgO4', 'HSgO₄⁻', 'SgO4:1 H:1', 3.6), ('H2SgO4', 'H₂SgO₄', 'SgO4:1 H:2', 5.8)]),
      ('BhO4', 'BhO₄⁻', -1, '', 10, 'Forms an oxyanion like perrhenate (group 7); BhO₃Cl was studied in the gas phase (PSI 2000).', []),
      ('HsO4', 'HsO₄', 0, '', 10, 'HsO₄ is volatile like OsO₄ (GSI 2001) and reacts with NaOH to Na₂[HsO₄(OH)₂] as osmium does (2003). Deprotonation here uses OsO₄\'s constant.',
       [('HHsO5', 'HHsO₅⁻', 'HsO4:1 H:-1', -12.2)]),
      ('Mt', 'Mt³⁺', 3, 'Cl:3', 1, 'Predicted chemistry only (group 9, like Ir). No isotope lives long enough for chemistry.', []),
      ('Ds', 'Ds²⁺', 2, 'Cl:2', 1, 'Predicted chemistry only (group 10, like Pt).', []),
      ('Rg', 'Rg³⁺', 3, 'Cl:3', 1, 'Predicted chemistry only (group 11, like Au).', []),
      ('Cn', 'Cn (atom)', 0, '', 10, 'A very volatile, noble metal: in gas-phase experiments (2007) it adsorbs on gold more weakly than mercury. Held here as the neutral atom, since Cn²⁺ is predicted to be much harder to form than Hg²⁺.', []),
      ('Nh', 'Nh⁺', 1, 'Cl:1', 1, 'Gas-chromatography experiments reported in 2024 found Nh less volatile and more reactive than Fl. Aqueous Nh⁺ is predicted to resemble Tl⁺; hydrolysis here uses thallium(I)\'s constant.',
       [('NhOH', 'NhOH', 'Nh:1 H:-1', -13.21)]),
      ('Fl', 'Fl²⁺', 2, 'Cl:2', 10, 'A volatile metal, less reactive than lead, in gas-phase experiments (2009–2022). Aqueous Fl²⁺ is predicted only; constants here are lead(II)\'s.',
       [('FlOH1', 'FlOH⁺', 'Fl:1 H:-1', -7.71), ('FlOH2', 'Fl(OH)₂', 'Fl:1 H:-2', -17.12), ('FlOH3', 'Fl(OH)₃⁻', 'Fl:1 H:-3', -28.06),
        ('FlCl1', 'FlCl⁺', 'Fl:1 Cl:1', 1.6), ('FlCl2', 'FlCl₂', 'Fl:1 Cl:2', 1.8), ('FlCl3', 'FlCl₃⁻', 'Fl:1 Cl:3', 1.7)]),
      ('Mc', 'Mc⁺', 1, 'Cl:1', 1, 'Gas-chromatography experiments reported in 2024 found Mc less volatile and more reactive than Fl. Aqueous Mc⁺ is predicted to resemble Tl⁺; hydrolysis here uses thallium(I)\'s constant.',
       [('McOH', 'McOH', 'Mc:1 H:-1', -13.21)]),
      ('Lv', 'Lv²⁺', 2, 'Cl:2', 1, 'Predicted chemistry only (group 16).', []),
      ('Ts', 'Ts⁻', -1, 'Na:1', 1, 'Predicted chemistry only (group 17); may be more metallic than astatine.', []),
      ('Og', 'Og', 0, '', 1, 'Predicted chemistry only (group 18); relativistic effects may make it a solid rather than a noble gas.', [])]
for bid, label, z, counter, atoms, note, cx in SH:
    sym = re.match(r'[A-Z][a-z]?', bid).group(0)
    el(sym, 'S', f'{sym} atoms from a heavy-ion accelerator', avail=f'{atoms} atoms',
       hazard='Radioactive and short-lived; atoms are made one at a time and decay within seconds to minutes.', note=note)
    ion(sym, bid, label, z, 60, cplx=[(i2, l2, n2, k2, 'A') for i2, l2, n2, k2 in cx])
    nu = f'{bid}:1' + (' ' + counter if counter else '')
    cpd(sym, f'{sym} atoms (as {label})', label, nu, 0)

# ---- accelerator production of the superheavy elements (0.1.4.0) ------------------------------
# sym: (reaction label, target mass number, [(nuclide, cross section pb)], source key)
# Cross sections: Wikipedia "Isotopes of <element>" fusion tables (stored copies 2026), except
# 261Rf (Nagame et al. 2002, 13 nb for the 74 s state; Haba et al. 2011, 11 nb for the 2.1 s state).
# The 248Cm(22Ne,5n) yield (~250 pb) is split equally between the two 265Sg states (assumption).
# 249Bk(48Ca,3n)294Ts has no published cross section on that page: the DNS estimate (2 pb) is used.
PROD = {
    'Rf': ('²⁴⁸Cm(¹⁸O,5n)²⁶¹Rf', 248, [('Rf-261m', 13000), ('Rf-261', 11000)], 'nagame2002'),
    'Db': ('²⁴⁹Bk(¹⁸O,4–5n)²⁶²⁻²⁶³Db', 249, [('Db-262', 6000), ('Db-263', 10000)], 'wiki-isotopes'),
    'Sg': ('²⁴⁸Cm(²²Ne,4–5n)²⁶⁵⁻²⁶⁶Sg', 248, [('Sg-265', 125), ('Sg-265m', 125), ('Sg-266', 25)], 'wiki-isotopes'),
    'Bh': ('²⁴⁹Bk(²²Ne,4n)²⁶⁷Bh', 249, [('Bh-267', 96)], 'wiki-isotopes'),
    'Hs': ('²⁴⁸Cm(²⁶Mg,4–5n)²⁶⁹⁻²⁷⁰Hs', 248, [('Hs-269', 7.0), ('Hs-270', 3.0)], 'wiki-isotopes'),
    'Mt': ('²⁰⁹Bi(⁵⁸Fe,n)²⁶⁶Mt', 209, [('Mt-266', 7.5)], 'wiki-isotopes'),
    'Ds': ('²⁰⁸Pb(⁶⁴Ni,n)²⁷¹Ds', 208, [('Ds-271', 15)], 'wiki-isotopes'),
    'Rg': ('²⁰⁹Bi(⁶⁴Ni,n)²⁷²Rg', 209, [('Rg-272', 3.5)], 'wiki-isotopes'),
    'Cn': ('²³⁸U(⁴⁸Ca,3n)²⁸³Cn', 238, [('Cn-283', 2.5)], 'wiki-isotopes'),
    'Nh': ('²⁴³Am(⁴⁸Ca,3n)²⁸⁸Mc → ²⁸⁴Nh', 243, [('Mc-288', 3.7)], 'wiki-isotopes'),
    'Fl': ('²⁴⁴Pu(⁴⁸Ca,3–4n)²⁸⁸⁻²⁸⁹Fl', 244, [('Fl-288', 5.3), ('Fl-289', 1.7)], 'wiki-isotopes'),
    'Mc': ('²⁴³Am(⁴⁸Ca,3n)²⁸⁸Mc', 243, [('Mc-288', 3.7)], 'wiki-isotopes'),
    'Lv': ('²⁴⁸Cm(⁴⁸Ca,3–4n)²⁹²⁻²⁹³Lv', 248, [('Lv-292', 3.3), ('Lv-293', 1.1)], 'wiki-isotopes'),
    'Ts': ('²⁴⁹Bk(⁴⁸Ca,3n)²⁹⁴Ts', 249, [('Ts-294', 2.0)], 'wiki-isotopes'),
    'Og': ('²⁴⁹Cf(⁴⁸Ca,3n)²⁹⁴Og', 249, [('Og-294', 0.5)], 'wiki-isotopes'),
}

# ---- transition metals --------------------------------------------------------------------------
el('Ti', 'I', 'Titanium metal (sponge)', 'g0.3', '100 g', 'Fine powder is flammable.',
   note='Protected by its oxide film: it does not dissolve in dilute acids or HNO₃ (it does in HF, which is not stocked).')
ion('Ti', 'Ti', 'Ti(OH)₄(aq)', 0, 0, solid=('TiO₂ (hydrous)', -4.8, 'BM', 'Ti:1', 79.87))
cpd('Ti', 'Titanium(IV) chloride', 'TiCl₄', 'Ti:1 Cl:4', 189.68)
E['Ti']['cpdHazard'] = 'Fumes in moist air; hydrolyses violently to TiO₂ and HCl.'
el('V', 'I', 'Vanadium metal (pieces)', 'g0.3', '100 g', 'Vanadium compounds are toxic.', note='The metal resists dilute acids.')
ion('V', 'VO2', 'VO₂⁺', 1, 50, hyd=(-3.3, 'BM'), solid=('V₂O₅', -0.66, 'BM', 'VO2:1 H:-1', 90.94),
    cplx=[('H2VO4', 'H₂VO₄⁻', 'VO2:1 H:-2', -6.9, 'R'), ('HVO4', 'HVO₄²⁻', 'VO2:1 H:-3', -15.1, 'R')])
cpd('V', 'Sodium metavanadate', 'NaVO₃', 'Na:1 VO2:1', 121.93)
el('Cr', 'M', 'Chromium metal (pieces)', 'g0.3', '100 g', 'Cr(VI) compounds formed from it are carcinogenic.', kH=3e-7, oxPassive=1,
   note='Dissolves slowly in HCl; HNO₃ passivates it.')
ion('Cr', 'Cr', 'Cr³⁺', 3, new=False, E0=(-0.744, 'S'))
el('Mn', 'M', 'Manganese metal (flakes)', 'g0.3', '100 g', 'Reacts with acids releasing H₂.', kH=1e-3, kW=1e-6)
ion('Mn', 'Mn', 'Mn²⁺', 2, new=False, E0=(-1.185, 'W'), dfH=(-220.75, 'NBS'))
el('Fe', 'X', 'Iron filings', existing='mFe')
el('Co', 'M', 'Cobalt metal (pieces)', 'g0.3', '100 g', 'Cobalt compounds are suspected carcinogens and sensitizers.', kH=1e-7)
ion('Co', 'Co', 'Co²⁺', 2, new=False, E0=(-0.28, 'W'), dfH=(-58.2, 'NBS'))
el('Ni', 'X', 'Nickel powder', existing='mNi')
el('Cu', 'X', 'Copper turnings', existing='mCu')
el('Zn', 'X', 'Zinc granules', existing='mZn')
el('Zr', 'I', 'Zirconium metal (sponge)', 'g0.3', '100 g', 'Fine powder is pyrophoric.', note='Oxide film makes it inert to dilute acids.')
ion('Zr', 'Zr', 'Zr⁴⁺', 4, 220, hyd=(0.32, 'BM'), solid=('ZrO₂ (hydrous)', -1.9, 'BM', 'Zr:1 H:-4', 123.22))
cpd('Zr', 'Zirconyl chloride octahydrate', 'ZrOCl₂·8H₂O', 'Zr:1 Cl:2', 322.25)
el('Nb', 'I', 'Niobium metal (pieces)', 'g0.3', '100 g', '', note='Oxide film makes it inert to acids other than HF.')
ion('Nb', 'Nb', 'Nb(OH)₅(aq)', 0, 0, solid=('Nb₂O₅ (hydrous)', -10.4, 'A', 'Nb:2', 265.81),
    cplx=[('NbOH6', 'Nb(OH)₆⁻', 'Nb:1 H:-1', -9.6, 'A')])
el('Mo', 'I', 'Molybdenum metal (powder)', 'p0.005', '100 g', '', note='Inert to non-oxidizing acids.')
ion('Mo', 'MoO4', 'MoO₄²⁻', -2, 149, cplx=[('HMoO4', 'HMoO₄⁻', 'MoO4:1 H:1', 3.89, 'BM'), ('H2MoO4', 'H₂MoO₄', 'MoO4:1 H:2', 7.5, 'R')])
cpd('Mo', 'Sodium molybdate dihydrate', 'Na₂MoO₄·2H₂O', 'Na:2 MoO4:1', 241.95)
el('Tc', 'S', 'Ammonium pertechnetate (technetium-99)', avail='100 mg',
   hazard='Radioactive (β⁻, 2.1×10⁵ y); a weak β emitter. No stable isotope exists.', note='Pertechnetate behaves much like perrhenate.')
ion('Tc', 'TcO4', 'TcO₄⁻', -1, 55.5, E0=None)
cpd('Tc', 'Ammonium pertechnetate', 'NH₄⁹⁹TcO₄', 'N:1 TcO4:1', 181.0)
el('Ru', 'I', 'Ruthenium metal (powder)', 'p0.005', '10 g', 'RuO₄, formed by strong oxidants, is volatile and toxic.', note='Inert to acids, even aqua regia.')
ion('Ru', 'Ru', 'Ru³⁺', 3, 150)
cpd('Ru', 'Ruthenium(III) chloride hydrate', 'RuCl₃·xH₂O', 'Ru:1 Cl:3', 207.43)
el('Rh', 'I', 'Rhodium metal (powder)', 'p0.005', '10 g', '', note='Inert to acids, even aqua regia, in bulk form.')
ion('Rh', 'Rh', 'Rh³⁺', 3, 150)
cpd('Rh', 'Rhodium(III) chloride hydrate', 'RhCl₃·xH₂O', 'Rh:1 Cl:3', 209.26)
el('Pd', 'M', 'Palladium metal (sponge)', 'g0.1', '10 g', '', note='Dissolves in hot concentrated HNO₃ and in aqua regia.')
ion('Pd', 'Pd', 'Pd²⁺', 2, 100, E0=(0.915, 'W'), dfH=(149.1, 'NBS'), hyd=(-1.16, 'BE'), solid=('Pd(OH)₂', -3.4, 'BE', 'Pd:1 H:-2', 140.43),
    cplx=[('PdCl4', 'PdCl₄²⁻', 'Pd:1 Cl:4', 11.5, 'R')])
cpd('Pd', 'Palladium(II) chloride', 'PdCl₂', 'Pd:1 Cl:2', 177.33)
el('Ag', 'X', 'Silver', existing='mAg')
el('Cd', 'M', 'Cadmium metal (granules)', 'g0.3', '100 g', 'Toxic and carcinogenic; accumulates in kidneys.', kH=1e-5)
ion('Cd', 'Cd', 'Cd²⁺', 2, 108, E0=(-0.4030, 'S'), dfH=(-75.90, 'NBS'), hyd=(-10.08, 'BM'), solid=('Cd(OH)₂', 13.65, 'BM', 'Cd:1 H:-2', 146.43),
    cplx=[('CdCl', 'CdCl⁺', 'Cd:1 Cl:1', 1.98, 'R'), ('CdCl2', 'CdCl₂', 'Cd:1 Cl:2', 2.6, 'R')])
cpd('Cd', 'Cadmium chloride', 'CdCl₂', 'Cd:1 Cl:2', 183.32)
el('Hf', 'I', 'Hafnium metal (pieces)', 'g0.3', '25 g', 'Fine powder is pyrophoric.', note='Oxide film makes it inert to dilute acids.')
ion('Hf', 'Hf', 'Hf⁴⁺', 4, 220, hyd=(0.2, 'A'), solid=('HfO₂ (hydrous)', -1.9, 'A', 'Hf:1 H:-4', 210.49))
cpd('Hf', 'Hafnium(IV) chloride', 'HfCl₄', 'Hf:1 Cl:4', 320.30)
el('Ta', 'I', 'Tantalum metal (foil)', 's0.01', '100 g', '', note='Among the most corrosion-resistant metals: inert to aqua regia.')
ion('Ta', 'Ta', 'Ta(OH)₅(aq)', 0, 0, solid=('Ta₂O₅', -10.4, 'BM', 'Ta:2', 441.89), cplx=[('TaOH6', 'Ta(OH)₆⁻', 'Ta:1 H:-1', -9.6, 'BM')])
cpd('Ta', 'Tantalum(V) oxide', 'Ta₂O₅', 'Ta:2', 441.89, phase='solid')
el('W', 'I', 'Tungsten metal (powder)', 'p0.005', '100 g', '', note='Inert to non-oxidizing acids.')
ion('W', 'WO4', 'WO₄²⁻', -2, 138)
cpd('W', 'Sodium tungstate dihydrate', 'Na₂WO₄·2H₂O', 'Na:2 WO4:1', 329.85)
el('Re', 'I', 'Rhenium metal (powder)', 'p0.005', '10 g', '', note='Dissolves only in oxidizing acids (to perrhenate), not modelled.')
ion('Re', 'ReO4', 'ReO₄⁻', -1, 54.9)
cpd('Re', 'Potassium perrhenate', 'KReO₄', 'K:1 ReO4:1', 289.30)
el('Os', 'I', 'Osmium metal (powder)', 'p0.005', '5 g', 'The powder slowly forms OsO₄ in air.', note='Inert to acids in the model.')
ion('Os', 'OsO4', 'OsO₄', 0, 0, cplx=[('HOsO5', 'HOsO₅⁻', 'OsO4:1 H:-1', -12.1, 'R')])
cpd('Os', 'Osmium tetroxide', 'OsO₄', 'OsO4:1', 254.23)
E['Os']['cpdHazard'] = 'Volatile and very toxic: the vapour fixes the cornea and can blind. Fume hood only.'
el('Ir', 'I', 'Iridium metal (powder)', 'p0.005', '5 g', '', note='The most corrosion-resistant metal: inert to aqua regia.')
ion('Ir', 'IrCl6', 'IrCl₆²⁻', -2, 140)
cpd('Ir', 'Potassium hexachloroiridate(IV)', 'K₂IrCl₆', 'K:2 IrCl6:1', 483.13)
el('Pt', 'M', 'Platinum metal (foil)', 's0.005', '10 g', '', note='Dissolves only in aqua regia, as the chloro complex.')
ion('Pt', 'PtCl4', 'PtCl₄²⁻', -2, 140, E0=(0.755, 'S'), dfH=(-499.2, 'NBS'))
cpd('Pt', 'Potassium tetrachloroplatinate(II)', 'K₂PtCl₄', 'K:2 PtCl4:1', 415.09)
el('Au', 'M', 'Gold metal (foil)', 's0.005', '10 g', '', note='Dissolves only in aqua regia, as AuCl₄⁻.')
ion('Au', 'AuCl4', 'AuCl₄⁻', -1, 60, E0=(0.93, 'W'), dfH=(-322.2, 'NBS'))
cpd('Au', 'Chloroauric acid trihydrate', 'HAuCl₄·3H₂O', 'AuCl4:1', 393.83)
el('Hg', 'M', 'Mercury (liquid)', 'g0.2', '100 g', 'Toxic vapour (handle in a hood, clean up spills with sulfur or a kit).',
   note='Dissolves in HNO₃, not in HCl. Liquid metal: droplets of about 2 mm.')
ion('Hg', 'Hg', 'Hg²⁺', 2, 127, E0=(0.851, 'S'), dfH=(171.1, 'NBS'), hyd=(-3.40, 'BM'), solid=('HgO', 2.56, 'BM', 'Hg:1 H:-2', 216.59),
    cplx=[('HgCl', 'HgCl⁺', 'Hg:1 Cl:1', 6.74, 'R'), ('HgCl2', 'HgCl₂', 'Hg:1 Cl:2', 13.22, 'R'), ('HgCl4', 'HgCl₄²⁻', 'Hg:1 Cl:4', 15.07, 'R')])
cpd('Hg', 'Mercury(II) chloride', 'HgCl₂', 'Hg:1 Cl:2', 271.52)
E['Hg']['cpdHazard'] = 'Very toxic (corrosive sublimate).'

# ---- post-transition and main group -------------------------------------------------------------
el('B', 'I', 'Boron (amorphous powder)', 'p0.002', '100 g', '', note='Inert to non-oxidizing acids at room temperature.')
el('Al', 'X', 'Aluminum foil', existing='mAl')
el('Ga', 'M', 'Gallium metal (melts at 29.8 °C)', 'g0.3', '25 g', 'Attacks and embrittles aluminium.', kH=1e-6, note='Dissolves slowly in acids.')
ion('Ga', 'Ga', 'Ga³⁺', 3, 150, E0=(-0.549, 'W'), dfH=(-211.7, 'NBS'), hyd=(-2.6, 'BM'), solid=('GaO(OH)', 2.94, 'BM', 'Ga:1 H:-3', 86.73))
cpd('Ga', 'Gallium(III) nitrate', 'Ga(NO₃)₃', 'Ga:1 NO3:3', 255.74)
el('In', 'M', 'Indium metal (shot)', 'g0.3', '25 g', '', kH=1e-5)
ion('In', 'In', 'In³⁺', 3, 150, E0=(-0.3382, 'S'), dfH=(-105.0, 'NBS'), hyd=(-4.00, 'BM'), solid=('In(OH)₃', 5.08, 'BM', 'In:1 H:-3', 165.84))
cpd('In', 'Indium(III) chloride', 'InCl₃', 'In:1 Cl:3', 221.18)
el('Tl', 'M', 'Thallium metal (granules)', 'g0.3', '10 g', 'Extremely toxic (historically "the poisoner\'s poison"); absorbed through skin.', kH=1e-5)
ion('Tl', 'Tl', 'Tl⁺', 1, 74.7, E0=(-0.336, 'S'), dfH=(5.36, 'NBS'), hyd=(-13.21, 'BM'))
cpd('Tl', 'Thallium(I) nitrate', 'TlNO₃', 'Tl:1 NO3:1', 266.39)
E['Tl']['cpdHazard'] = 'Extremely toxic.'
el('C', 'I', 'Carbon (graphite powder)', 'p0.005', '100 g', '', note='Inert in aqueous solution.')
el('Si', 'I', 'Silicon (lumps)', 'g0.3', '100 g', '', note='Covered by SiO₂; inert to acids except HF.')
ion('Si', 'Si', 'Si(OH)₄(aq)', 0, 0, solid=('SiO₂ (amorphous)', -2.71, 'R', 'Si:1', 60.08), cplx=[('SiOOH3', 'SiO(OH)₃⁻', 'Si:1 H:-1', -9.86, 'BM')])
cpd('Si', 'Sodium metasilicate nonahydrate', 'Na₂SiO₃·9H₂O', 'Na:2 Si:1', 284.20)
el('Ge', 'I', 'Germanium (lumps)', 'g0.3', '25 g', '', note='Inert to non-oxidizing acids.')
ion('Ge', 'Ge', 'Ge(OH)₄(aq)', 0, 0, solid=('GeO₂', -1.37, 'R', 'Ge:1', 104.63))
cpd('Ge', 'Germanium dioxide', 'GeO₂', 'Ge:1', 104.63, phase='solid')
el('Sn', 'M', 'Tin metal (granules)', 'g0.3', '100 g', '', kH=1e-6, note='Dissolves slowly in HCl to Sn²⁺.')
ion('Sn', 'Sn', 'Sn²⁺', 2, 100, E0=(-0.1375, 'S'), dfH=(-8.8, 'NBS'), hyd=(-3.40, 'BM'), solid=('SnO', 1.76, 'BM', 'Sn:1 H:-2', 134.71))
cpd('Sn', 'Tin(II) chloride dihydrate', 'SnCl₂·2H₂O', 'Sn:1 Cl:2', 225.63)
el('Pb', 'X', 'Lead shot', existing='mPb')
el('N', 'G', 'Nitrogen (gas cylinder)', avail='50 g', hazard='Asphyxiant in enclosed spaces.', note='Inert at room temperature: bubbled through and vented.')
el('P', 'I', 'Phosphorus (red)', 'p0.005', '25 g', 'Flammable solid; friction can ignite it. (White phosphorus is not stocked.)', note='Inert in water at room temperature.')
el('As', 'I', 'Arsenic (grey, lumps)', 'g0.3', '10 g', 'Toxic and carcinogenic.', note='Inert to non-oxidizing acids.')
ion('As', 'As', 'As(OH)₃', 0, 0, cplx=[('H2AsO3', 'H₂AsO₃⁻', 'As:1 H:-1', -9.29, 'BM')], solid=('As₂O₃ (arsenolite)', -1.36, 'R', 'As:2', 197.84))
cpd('As', 'Arsenic(III) oxide', 'As₂O₃', 'As:2', 197.84, phase='solid')
E['As']['cpdHazard'] = 'Highly toxic (white arsenic); carcinogen.'
el('Sb', 'I', 'Antimony (lumps)', 'g0.3', '25 g', 'Toxic.', note='Inert to non-oxidizing acids.')
ion('Sb', 'Sb', 'Sb(OH)₃', 0, 0, cplx=[('SbOH4', 'Sb(OH)₄⁻', 'Sb:1 H:-1', -11.82, 'BM')], solid=('Sb₂O₃', -8.48, 'BM', 'Sb:2', 291.52))
cpd('Sb', 'Antimony(III) oxide', 'Sb₂O₃', 'Sb:2', 291.52, phase='solid')
el('Bi', 'M', 'Bismuth metal (pieces)', 'g0.3', '100 g', '', note='Needs an oxidizing acid (HNO₃) to dissolve.')
ion('Bi', 'Bi', 'Bi³⁺', 3, 150, E0=(0.308, 'S'), hyd=(-1.0, 'BM'), solid=('BiO₁.₅ (hydrous)', 3.46, 'BM', 'Bi:1 H:-3', 232.98))
cpd('Bi', 'Bismuth(III) nitrate pentahydrate', 'Bi(NO₃)₃·5H₂O', 'Bi:1 NO3:3', 485.07)
el('S', 'I', 'Sulfur (flowers)', 'p0.005', '100 g', 'Flammable dust.', note='Insoluble and inert in water at room temperature.')
el('Se', 'I', 'Selenium (grey pellets)', 'g0.3', '25 g', 'Toxic.', note='Inert to non-oxidizing acids.')
ion('Se', 'SeO3', 'SeO₃²⁻', -2, 150, cplx=[('HSeO3', 'HSeO₃⁻', 'SeO3:1 H:1', 8.50, 'BM'), ('H2SeO3', 'H₂SeO₃', 'SeO3:1 H:2', 11.12, 'R')])
cpd('Se', 'Selenium dioxide', 'SeO₂', 'SeO3:1', 110.96)
E['Se']['cpdHazard'] = 'Toxic.'
el('Te', 'I', 'Tellurium (lumps)', 'g0.3', '25 g', 'Toxic; garlic breath after exposure.', note='Inert to non-oxidizing acids.')
ion('Te', 'Te', 'Te(OH)₆', 0, 0, cplx=[('TeOOH5', 'TeO(OH)₅⁻', 'Te:1 H:-1', -7.68, 'R')])
cpd('Te', 'Telluric acid', 'Te(OH)₆', 'Te:1', 229.64)
el('Po', 'S', 'Polonium-210 in dilute HNO₃', avail='100 ng', hazard='Radioactive (α, 138 d); one of the most radiotoxic substances known. Visibly self-heating in larger amounts (140 W/g).')
ion('Po', 'Po', 'Po⁴⁺', 4, 200, E0=(0.76, 'S'))
cpd('Po', 'Polonium-210 nitrate solution', '²¹⁰Po⁴⁺', 'Po:1 NO3:4', 458.0)

# ---- halogens -----------------------------------------------------------------------------------
el('F', 'F', 'Fluorine (gas, diluted in N₂)', avail='1 g', hazard='Extremely reactive and toxic; reacts violently with water and most materials.',
   note='Reacts at once with water: 2F₂ + 2H₂O → 4HF + O₂. The HF it leaves is itself very hazardous.')
el('Cl', 'C', 'Chlorine (gas cylinder)', avail='25 g', hazard='Toxic, corrosive gas.', note='Dissolves up to about 0.06 M (1 atm); the rest escapes.')
# Chlorine water is modelled on HOCl as the component, so that Cl₂(aq) ⇌ HOCl + H⁺ + Cl⁻ (Kac 4.2×10⁻⁴)
# needs no negative totals. E°(HOCl + H⁺/Cl⁻ pair below) = E°(Cl₂/Cl⁻) + (RT/2F)·ln(1/Kac) = 1.458 V,
# against 1.482 V tabulated for HOCl/Cl⁻: the two sources agree to 0.02 V.
ion('Cl', 'HOCl', 'HOCl', 0, 0, E0=(1.35827 + 0.0295816 * -math.log10(4.2e-4), 'S'))
el('Br', 'B', 'Bromine (liquid)', avail='25 g', hazard='Corrosive liquid; toxic vapour causes severe burns.', note='Soluble to about 0.2 M; with Br⁻ it forms Br₃⁻.')
ion('Br', 'HOBr', 'HOBr', 0, 0, E0=(1.0873 + 0.0295816 * -math.log10(7.2e-9), 'S'),
    # Br₂(l) solubility = Henry constant 7.2×10⁻³ mol/(m³·Pa) (Sander 2023) × vapour pressure 28.4 kPa = 0.20 M
    solid=('Br₂ (liquid)', math.log10(7.2e-3 * 28.4e3 / 1000) + math.log10(7.2e-9), 'HL', 'HOBr:1 H:1 Br:1', 159.81),
    cplx=[('Br2aq', 'Br₂(aq)', 'HOBr:1 H:1 Br:1', -math.log10(7.2e-9), 'WK'), ('Br3', 'Br₃⁻', 'HOBr:1 H:1 Br:2', math.log10(16.73) - math.log10(7.2e-9), 'BR')])
el('I', 'J', 'Iodine (crystals)', avail='100 g', hazard='Corrosive vapour; stains skin.', note='Sparingly soluble in water (0.33 g/L); far more soluble in iodide solution as I₃⁻.')
ion('I', 'I2', 'I₂(aq)', 0, new=False, solid=('I₂ (s)', -2.88, 'R', 'I2:1', 253.81))
cpd('I', 'Iodine', 'I₂', 'I2:1', 253.81, phase='solid')
el('At', 'S', 'Astatine-211 in dilute NaOH (as astatide)', avail='1 ng', hazard='Radioactive (α/EC, 7.2 h); the rarest natural element.',
   note='Astatine chemistry is only known from trace experiments; At⁻ is one of several forms.')
ion('At', 'At', 'At⁻', -1, 70)
cpd('At', 'Sodium astatide-211 (trace)', 'Na²¹¹At', 'Na:1 At:1', 234.0)
el('Rn', 'D', 'Radon-222 gas (from a ²²⁶Ra generator)', avail='1 ng', hazard='Radioactive gas (α, 3.8 d) with short-lived solid progeny; lung carcinogen.',
   note='Dissolved radon escapes from an open vessel over minutes to hours.')
ion('Rn', 'Rn', 'Rn(aq)', 0, 0)
E['Og']['hazard'] = 'Radioactive and short-lived; only five atoms have ever been detected.'


# ---------------------------------------------------------------------------------------------
# VERIFIED OVERRIDES (0.1.3.0). Values checked against fetched sources; see verified.txt and
# hydrolysis_cost.txt. Codes: CB Brown & Ekberg 2016, CM Baes & Mesmer 1976, CN NEA-TDB,
# CF Filella & May, CT Thoenen 2014 (PSI/Nagra), CP Powell (IUPAC) -- all via the COST compilation;
# IU IUPAC Powell 2005/2011 direct; CK Cruywagen & Kriek 2007; CO CODATA key values; OS OpenStax
# appendix; WK the Wikipedia article on the compound; HL henrys-law.org (Sander 2023).
# ---------------------------------------------------------------------------------------------
def hyd(sym, v, src): E[sym]['hyd'] = (v, src)
def sol(sym, label, v, src, nu=None, mw=None):
    old = E[sym]['solid'] or (None, None, None, None, None)
    E[sym]['solid'] = (label, v, src, nu or old[3], mw if mw is not None else old[4])
def dfh(sym, v, src): E[sym]['dfH'] = (v, src)
def sp(sym, sid, label, nu, v, src):
    E[sym]['cplx'] = [c for c in E[sym]['cplx'] if c[0] != sid] + [(sid, label, nu, v, src)]
def clear_sp(sym): E[sym]['cplx'] = [c for c in E[sym]['cplx'] if c[0].startswith('s:')]

for s, v in [('Li', -278.47), ('Na', -240.34), ('K', -252.14), ('Rb', -251.12), ('Cs', -258.00), ('Ca', -543.0), ('Cd', -75.92), ('Hg', 170.21), ('Sn', -8.9)]: dfh(s, v, 'CO')
dfh('Sr', -545.8, 'OS'); dfh('Ba', -537.6, 'OS')
E['Rb']['hyd'] = None; E['Cs']['hyd'] = None; E['Fr']['hyd'] = None   # no hydrolysis constants exist (COST: "No values found")
# alkaline earth
hyd('Be', -5.39, 'CB'); sol('Be', 'α-Be(OH)₂', 6.87, 'CB')
sp('Be', 'BeOH2', 'Be(OH)₂', 'Be:1 H:-2', -11.20, 'CB'); sp('Be', 'BeOH3', 'Be(OH)₃⁻', 'Be:1 H:-3', -23.39, 'CB'); sp('Be', 'BeOH4', 'Be(OH)₄²⁻', 'Be:1 H:-4', -37.41, 'CM')
sp('Be', 'Be2OH', 'Be₂OH³⁺', 'Be:2 H:-1', -3.54, 'CB'); sp('Be', 'Be3OH3', 'Be₃(OH)₃³⁺', 'Be:3 H:-3', -8.83, 'CB')
hyd('Ra', -13.49, 'CB'); sp('Ra', 's:RaSO4', 'RaSO₄', 'Ra:1 SO4:1', -10.44, 'WK')
# group 3 and lanthanides
hyd('Sc', -4.16, 'CB'); sol('Sc', 'Sc(OH)₃', 9.17, 'CB', mw=95.98)
sp('Sc', 'ScOH2', 'Sc(OH)₂⁺', 'Sc:1 H:-2', -9.71, 'CB'); sp('Sc', 'ScOH3', 'Sc(OH)₃(aq)', 'Sc:1 H:-3', -16.08, 'CB'); sp('Sc', 'ScOH4', 'Sc(OH)₄⁻', 'Sc:1 H:-4', -26.7, 'CB')
sp('Sc', 'Sc2OH2', 'Sc₂(OH)₂⁴⁺', 'Sc:2 H:-2', -6.02, 'CB'); sp('Sc', 'Sc3OH5', 'Sc₃(OH)₅⁴⁺', 'Sc:3 H:-5', -16.33, 'CB')
hyd('Y', -7.77, 'CB'); sol('Y', 'Y(OH)₃', 17.32, 'CB'); sp('Y', 'YOH4', 'Y(OH)₄⁻', 'Y:1 H:-4', -36.5, 'CM')
sp('Y', 'Y2OH2', 'Y₂(OH)₂⁴⁺', 'Y:2 H:-2', -14.1, 'CB'); sp('Y', 'Y3OH5', 'Y₃(OH)₅⁴⁺', 'Y:3 H:-5', -32.7, 'CB')
LN = {'La': (-8.89, 19.72), 'Ce': (-8.31, 18.5), 'Pr': (-8.30, 18.57), 'Nd': (-8.13, 17.89), 'Sm': (-7.84, 17.19), 'Eu': (-7.66, 16.48),
      'Gd': (-7.87, 17.20), 'Tb': (-7.60, 16.33), 'Dy': (-7.53, 16.26), 'Ho': (-7.43, 15.60), 'Er': (-7.46, 15.79), 'Tm': (-7.34, 15.56), 'Yb': (-7.31, 15.35)}
for s, (h, k) in LN.items(): hyd(s, h, 'CB'); sol(s, s + '(OH)₃', k, 'CB')
sp('La', 'La2OH2', 'La₂(OH)₂⁴⁺', 'La:2 H:-2', -17.57, 'CB'); sp('La', 'La3OH5', 'La₃(OH)₅⁴⁺', 'La:3 H:-5', -37.8, 'CB')
sp('Eu', 'EuOH2', 'Eu(OH)₂⁺', 'Eu:1 H:-2', -15.1, 'CB'); sp('Eu', 'EuOH3', 'Eu(OH)₃(aq)', 'Eu:1 H:-3', -23.7, 'CB'); sp('Eu', 'EuOH4', 'Eu(OH)₄⁻', 'Eu:1 H:-4', -36.2, 'CB')
for s, v in [('Gd', -34.4), ('Er', -32.6), ('Yb', -32.7)]: sp(s, s + 'OH4', s + '(OH)₄⁻', s + ':1 H:-4', v, 'CM')
hyd('Lu', -7.3, 'A'); sol('Lu', 'Lu(OH)₃', 15.0, 'A')
# p-block metals
hyd('Ga', -2.897, 'CB'); sol('Ga', 'GaO(OH)', -39.1 + 42, 'CB')
sp('Ga', 'GaOH2', 'Ga(OH)₂⁺', 'Ga:1 H:-2', -6.694, 'CB'); sp('Ga', 'GaOH3', 'Ga(OH)₃(aq)', 'Ga:1 H:-3', -11.96, 'CB'); sp('Ga', 'GaOH4', 'Ga(OH)₄⁻', 'Ga:1 H:-4', -16.588, 'CB')
hyd('In', -3.96, 'CB'); sol('In', 'In(OH)₃', -36.92 + 42, 'CB')
sp('In', 'InOH2', 'In(OH)₂⁺', 'In:1 H:-2', -9.16, 'CB'); sp('In', 'InOH3', 'In(OH)₃(aq)', 'In:1 H:-3', -12.4, 'CM'); sp('In', 'InOH4', 'In(OH)₄⁻', 'In:1 H:-4', -22.05, 'CB')
hyd('Tl', -13.21, 'CB')
hyd('Sn', -3.53, 'CB'); sol('Sn', 'SnO', 1.60, 'CB')
sp('Sn', 'SnOH2', 'Sn(OH)₂(aq)', 'Sn:1 H:-2', -7.68, 'CB'); sp('Sn', 'SnOH3', 'Sn(OH)₃⁻', 'Sn:1 H:-3', -17.56, 'CB'); sp('Sn', 'Sn3OH4', 'Sn₃(OH)₄²⁺', 'Sn:3 H:-4', -5.60, 'CB')
hyd('Hg', -3.40, 'CB'); sol('Hg', 'HgO', 2.37, 'IU'); clear_sp('Hg')
sp('Hg', 'HgOH2', 'Hg(OH)₂(aq)', 'Hg:1 H:-2', -5.96, 'CB'); sp('Hg', 'HgOH3', 'Hg(OH)₃⁻', 'Hg:1 H:-3', -21.1, 'CP')
sp('Hg', 'HgCl', 'HgCl⁺', 'Hg:1 Cl:1', 7.31, 'IU'); sp('Hg', 'HgCl2', 'HgCl₂(aq)', 'Hg:1 Cl:2', 14.00, 'IU'); sp('Hg', 'HgCl3', 'HgCl₃⁻', 'Hg:1 Cl:3', 14.92, 'IU')
sp('Hg', 'HgCl4', 'HgCl₄²⁻', 'Hg:1 Cl:4', 15.53, 'IU'); sp('Hg', 'HgOHCl', 'Hg(OH)Cl(aq)', 'Hg:1 Cl:1 H:-1', 4.27, 'IU')
hyd('Bi', -0.92, 'CB'); sol('Bi', 'BiO₁.₅ (α)', 2.88, 'CB')
sp('Bi', 'BiOH2', 'Bi(OH)₂⁺', 'Bi:1 H:-2', -2.59, 'CB'); sp('Bi', 'BiOH3', 'Bi(OH)₃(aq)', 'Bi:1 H:-3', -8.78, 'CB'); sp('Bi', 'BiOH4', 'Bi(OH)₄⁻', 'Bi:1 H:-4', -22.06, 'CB')
sp('Bi', 'Bi6OH12', 'Bi₆(OH)₁₂⁶⁺', 'Bi:6 H:-12', 0.98, 'CB')
# d-block
clear_sp('Pd'); sp('Pd', 'PdOH2', 'Pd(OH)₂(aq)', 'Pd:1 H:-2', -3.07, 'CB')
for sid, lab, n, v in [('PdCl', 'PdCl⁺', 1, 4.47), ('PdCl2', 'PdCl₂(aq)', 2, 7.80), ('PdCl3', 'PdCl₃⁻', 3, 10.18), ('PdCl4', 'PdCl₄²⁻', 4, 11.53)]: sp('Pd', sid, lab, f'Pd:1 Cl:{n}', v, 'CK')
hyd('Cd', -9.80, 'CP'); sol('Cd', 'Cd(OH)₂', 13.72, 'CP'); clear_sp('Cd')
sp('Cd', 'CdOH2', 'Cd(OH)₂(aq)', 'Cd:1 H:-2', -20.19, 'CP'); sp('Cd', 'CdOH3', 'Cd(OH)₃⁻', 'Cd:1 H:-3', -33.5, 'CP'); sp('Cd', 'CdOH4', 'Cd(OH)₄²⁻', 'Cd:1 H:-4', -47.28, 'CP')
sp('Cd', 'Cd2OH', 'Cd₂OH³⁺', 'Cd:2 H:-1', -8.73, 'CP')
sp('Cd', 'CdCl', 'CdCl⁺', 'Cd:1 Cl:1', 1.98, 'IU'); sp('Cd', 'CdCl2', 'CdCl₂(aq)', 'Cd:1 Cl:2', 2.64, 'IU'); sp('Cd', 'CdCl3', 'CdCl₃⁻', 'Cd:1 Cl:3', 2.3, 'IU')
hyd('Zr', 0.12, 'CB'); sol('Zr', 'Zr(OH)₄ (amorphous)', -2.97, 'CB', mw=159.25)
sp('Zr', 'ZrOH2', 'Zr(OH)₂²⁺', 'Zr:1 H:-2', -0.18, 'CB'); sp('Zr', 'ZrOH4', 'Zr(OH)₄(aq)', 'Zr:1 H:-4', -4.53, 'CB'); sp('Zr', 'ZrOH6', 'Zr(OH)₆²⁻', 'Zr:1 H:-6', -30.5, 'CB')
sp('Zr', 'Zr4OH8', 'Zr₄(OH)₈⁸⁺', 'Zr:4 H:-8', 6.52, 'CB')
hyd('Hf', -0.26, 'CB'); sol('Hf', 'HfO₂ (amorphous)', -3.11, 'CB')
sp('Hf', 'HfOH4', 'Hf(OH)₄(aq)', 'Hf:1 H:-4', -3.75, 'CB'); sp('Hf', 'HfOH5', 'Hf(OH)₅⁻', 'Hf:1 H:-5', -17.2, 'CM')
# actinides
hyd('Th', -2.5, 'CN'); sol('Th', 'ThO₂ (amorphous, hydrous)', 8.8, 'CN')
sp('Th', 'ThOH2', 'Th(OH)₂²⁺', 'Th:1 H:-2', -6.2, 'CN'); sp('Th', 'ThOH4', 'Th(OH)₄(aq)', 'Th:1 H:-4', -17.4, 'CN')
sp('Th', 'Th2OH2', 'Th₂(OH)₂⁶⁺', 'Th:2 H:-2', -5.9, 'CN'); sp('Th', 'Th4OH8', 'Th₄(OH)₈⁸⁺', 'Th:4 H:-8', -20.4, 'CN')
hyd('U', -5.25, 'CN'); sol('U', 'UO₃·2H₂O (metaschoepite)', 5.35, 'CN'); dfh('U', -1019.0, 'CO')
sp('U', 'UO2OH2', 'UO₂(OH)₂(aq)', 'UO2:1 H:-2', -12.15, 'CB'); sp('U', 'UO2OH3', 'UO₂(OH)₃⁻', 'UO2:1 H:-3', -20.25, 'CN'); sp('U', 'UO2OH4', 'UO₂(OH)₄²⁻', 'UO2:1 H:-4', -32.40, 'CN')
sp('U', 'U2O4OH2', '(UO₂)₂(OH)₂²⁺', 'UO2:2 H:-2', -5.62, 'CN'); sp('U', 'U3O6OH5', '(UO₂)₃(OH)₅⁺', 'UO2:3 H:-5', -15.55, 'CN')
hyd('Np', -11.3, 'CN'); sol('Np', 'NpO₂OH (amorphous, fresh)', 5.3, 'CN')
hyd('Pu', 0.6, 'CN'); sol('Pu', 'PuO₂ (amorphous, hydrous)', 56.0 - 58.3, 'CN')
hyd('Am', -7.2, 'CN'); sol('Am', 'Am(OH)₃ (amorphous)', 16.9, 'CN')
sp('Am', 'AmOH2', 'Am(OH)₂⁺', 'Am:1 H:-2', -15.1, 'CN'); sp('Am', 'AmOH3', 'Am(OH)₃(aq)', 'Am:1 H:-3', -26.2, 'CN')
hyd('Cm', -7.66, 'CB'); sol('Cm', 'Cm(OH)₃', 13.9, 'CB'); sp('Cm', 'CmOH2', 'Cm(OH)₂⁺', 'Cm:1 H:-2', -15.9, 'CB')
hyd('Bk', -7.66, 'A'); sol('Bk', 'Bk(OH)₃', 13.5, 'CB')
hyd('Cf', -7.66, 'A'); sol('Cf', 'Cf(OH)₃', 13.0, 'CB')
# oxyanions and neutral acids
hyd('V', -3.25, 'CB'); sol('V', 'V₂O₅', -0.64, 'CB', nu='VO2:2 H:-2', mw=181.88); clear_sp('V')
sp('V', 'H2VO4', 'H₂VO₄⁻', 'VO2:1 H:-2', -7.18, 'CB'); sp('V', 'HVO4', 'HVO₄²⁻', 'VO2:1 H:-3', -15.74, 'CB'); sp('V', 'VO4', 'VO₄³⁻', 'VO2:1 H:-4', -30.03, 'CB')
sp('V', 'V10', 'H₂V₁₀O₂₈⁴⁻ (decavanadate)', 'VO2:10 H:-14', -10.5, 'CB')
clear_sp('Mo'); sp('Mo', 'HMoO4', 'HMoO₄⁻', 'MoO4:1 H:1', 4.47, 'CF'); sp('Mo', 'H2MoO4', 'H₂MoO₄', 'MoO4:1 H:2', 8.12, 'CF')
sp('Mo', 'Mo7O24', 'Mo₇O₂₄⁶⁻ (heptamolybdate)', 'MoO4:7 H:8', 51.93, 'CF'); sol('Mo', 'MoO₃', -12.06, 'CM', nu='MoO4:1 H:2', mw=143.95)
sp('W', 'HWO4', 'HWO₄⁻', 'WO4:1 H:1', 3.6, 'CM'); sp('W', 'H2WO4', 'H₂WO₄', 'WO4:1 H:2', 5.8, 'CM'); sp('W', 'HW6O21', 'HW₆O₂₁⁵⁻', 'WO4:6 H:7', 63.83, 'CM')
sp('Sb', 'SbOH2', 'Sb(OH)₂⁺', 'Sb:1 H:1', 1.41, 'CM')
sp('Te', 'TeO2OH4', 'TeO₂(OH)₄²⁻', 'Te:1 H:-2', -(7.68 + 10.83), 'CM'); sp('Te', 'TeOOH5', 'TeO(OH)₅⁻', 'Te:1 H:-1', -7.68, 'CM')
sol('Ge', 'GeO₂ (hexagonal)', -1.35, 'CM'); sp('Ge', 'GeOOH3', 'GeO(OH)₃⁻', 'Ge:1 H:-1', -9.31, 'CM'); sp('Ge', 'GeO2OH2', 'GeO₂(OH)₂²⁻', 'Ge:1 H:-2', -21.9, 'CM')
sol('Si', 'SiO₂ (amorphous)', -2.714, 'CM'); sp('Si', 'SiOOH3', 'SiO(OH)₃⁻', 'Si:1 H:-1', -9.81, 'CT'); sp('Si', 'SiO2OH2', 'SiO₂(OH)₂²⁻', 'Si:1 H:-2', -23.14, 'CT')
sp('As', 'H2AsO3', 'As(OH)₄⁻', 'As:1 H:-1', -9.24, 'CM'); sol('As', 'As₂O₃ (arsenolite)', 2 * math.log10(20 / 197.84 * 2), 'WK')
sp('Se', 'HSeO3', 'HSeO₃⁻', 'SeO3:1 H:1', 8.36, 'CN'); sp('Se', 'H2SeO3', 'H₂SeO₃', 'SeO3:1 H:2', 8.36 + 2.64, 'CN')
clear_sp('Nb'); sp('Nb', 'NbOH6', 'Nb(OH)₆⁻', 'Nb:1 H:-1', -4.951, 'CF'); sp('Nb', 'NbOH4', 'Nb(OH)₄⁺', 'Nb:1 H:1', 1.603, 'CF')
sol('Nb', 'Nb(OH)₅ (amorphous)', -7.51, 'CF', nu='Nb:1', mw=177.94)
sp('Os', 'HOsO5', 'HOsO₅⁻', 'OsO4:1 H:-1', -12.2, 'CM')
# halogens: chlorine and bromine water hydrolyse (Wikipedia: Chlorine, Bromine, Hypochlorous acid, Hypobromous acid)
sp('Cl', 'Cl2aq', 'Cl₂(aq)', 'HOCl:1 H:1 Cl:1', -math.log10(4.2e-4), 'WK'); sp('Cl', 'OCl', 'OCl⁻', 'HOCl:1 H:-1', -7.53, 'WK')
sp('Br', 'OBr', 'OBr⁻', 'HOBr:1 H:-1', -8.65, 'WK')
sol('I', 'I₂ (s)', math.log10(1 / 3.45 / 253.81), 'WK')


# ---------------------------------------------------------------------------------------------
# EXTRA OXIDATION STATES (0.1.3.0): further aqueous ions with their hydrolysis, solid and the redox
# couple linking them to an ion defined above. Potentials: IUPAC (Kihara et al. 1999) 'KI';
# hydrolysis: NEA-TDB via the COST compilation 'CN'.
# ---------------------------------------------------------------------------------------------
EXTRA = []
def xion(sym, bid, label, z, lam, couple, sp=(), solid=None, color=None):
    """couple = (ox nu, red nu, electrons, E°, src); sp = [(id, label, nu, logK, src)];
       solid = (label, log*Ks, src, nu, mw)"""
    EXTRA.append(dict(sym=sym, id=bid, label=label, z=z, lam=lam, couple=couple, sp=list(sp), solid=solid, color=color))
xion('U', 'U4', 'U⁴⁺', 4, 220, ('UO2:1 H:4', 'U4:1', 2, 0.273, 'KI'),
     [('UOH3', 'UOH³⁺', 'U4:1 H:-1', -0.54, 'CN'), ('UOH2b', 'U(OH)₂²⁺', 'U4:1 H:-2', -1.9, 'CN'), ('UOH3b', 'U(OH)₃⁺', 'U4:1 H:-3', -5.2, 'CN'), ('UOH4', 'U(OH)₄(aq)', 'U4:1 H:-4', -10.0, 'CN')],
     ('UO₂ (amorphous, hydrous)', 1.5, 'CN', 'U4:1 H:-4', 270.03))
xion('Np', 'Np4', 'Np⁴⁺', 4, 220, ('NpO2:1 H:4', 'Np4:1', 1, 0.684, 'KI'),
     [('NpOH3', 'NpOH³⁺', 'Np4:1 H:-1', 0.5, 'CN')], ('NpO₂ (amorphous, hydrous)', 56 - 56.7, 'CN', 'Np4:1 H:-4', 269.0))
xion('Np', 'NpO22', 'NpO₂²⁺', 2, 64, ('NpO22:1', 'NpO2:1', 1, 1.161, 'KI'),
     [('NpO22OH', 'NpO₂OH⁺', 'NpO22:1 H:-1', -5.1, 'CN'), ('Np2O4OH2', '(NpO₂)₂(OH)₂²⁺', 'NpO22:2 H:-2', -6.2, 'CN')])
xion('Np', 'Np3', 'Np³⁺', 3, 200, ('Np4:1', 'Np3:1', 1, 0.218, 'KI'), [('NpOH2', 'NpOH²⁺', 'Np3:1 H:-1', -6.8, 'CN')])
xion('Pu', 'Pu3', 'Pu³⁺', 3, 200, ('Pu:1', 'Pu3:1', 1, 1.026, 'KI'), [('PuOH2', 'PuOH²⁺', 'Pu3:1 H:-1', -6.9, 'CN')],
     ('Pu(OH)₃', 15.8, 'CN', 'Pu3:1 H:-3', 290.0))
xion('Pu', 'PuO2', 'PuO₂⁺', 1, 50, ('PuO2:1 H:4', 'Pu:1', 1, 1.035, 'KI'), [], ('PuO₂OH (amorphous)', 5.0, 'CN', 'PuO2:1 H:-1', 288.0))
xion('Pu', 'PuO22', 'PuO₂²⁺', 2, 64, ('PuO22:1', 'PuO2:1', 1, 0.940, 'KI'), [('PuO22OH', 'PuO₂OH⁺', 'PuO22:1 H:-1', -5.5, 'CN')],
     ('PuO₂(OH)₂ (amorphous, hydrous)', 28 - 22.8, 'CN', 'PuO22:1 H:-2', 305.0))

# ---------------------------------------------------------------------------------------------
# 0.2.0.0 DEPTH DATA. Absorption bands, slow redox pairs, isotopic compositions and further stock
# reagents. Source codes as above, plus:
#   NG  NEA-TDB uranium update (Guillaumont et al. 2003), recalled           -> "nea-u-2003"
#   HU  NEA-TDB organic ligands (Hummel et al. 2005), recalled                -> "nea-org-2005"
#   HS  Halpern & Smith, Can. J. Chem. 34, 1419 (1956)                       -> "halpern-1956"
#   IA  IAEA / NUBASE isotopic abundances                                    -> "nubase-recall"
# ---------------------------------------------------------------------------------------------
def xsp(bid, sid, label, nu, lk, src):
    """A complex of an extra oxidation state (registered after that ion exists)."""
    for x in EXTRA:
        if x['id'] == bid: x['sp'].append((sid, label, nu, lk, src)); return
    raise SystemExit('no extra ion ' + bid)
BANDS = []   # (species id, molar absorptivity M⁻¹cm⁻¹, centre nm, width nm, src)
def band(sid, eps, nm, w, src='M'): BANDS.append((sid, eps, nm, w, src))
RATES = []   # (oxidant couple, reductant couple, k, Ea kJ/mol, order in H⁺, src, text): −d[red]/dt = k[ox][red][H⁺]^n
def slow(ox, red, k, ea, nH, src, text): RATES.append((ox, red, k, ea, nH, src, text))
ISO = {}     # sym: (labels, {nuclide: [atom fraction per composition]}), reference isotope takes the rest
def iso(sym, labels, fr): ISO[sym] = (labels, fr)
XRG = []     # further stock compounds: (sym, id, name, formula, nu, mw, color, solid id or '', hazard)
def reag(sym, rid, name, formula, nu, mw, color, solid='', hazard=''): XRG.append((sym, rid, name, formula, nu, mw, color, solid, hazard))
XSOL = []    # further solids: (sym, id, label, nu, log K (dissolution, as written in nu), mw, color, src, γ J/m², k_surf cm/s)
def solid(sym, sid, label, nu, lk, mw, color, src, gamma=0, ksurf=0): XSOL.append((sym, sid, label, nu, lk, mw, color, src, gamma, ksurf))

# ---- uranium --------------------------------------------------------------------------------
# Uranyl complexes (NEA-TDB 2003, I = 0, 25 °C; basis UO₂²⁺ + ligand)
for sid, lab, nu, lk in [
    ('UO2CO3', 'UO₂CO₃(aq)', 'UO2:1 C:1', 9.94), ('UO2CO32', 'UO₂(CO₃)₂²⁻', 'UO2:1 C:2', 16.61), ('UO2CO33', 'UO₂(CO₃)₃⁴⁻', 'UO2:1 C:3', 21.84),
    ('U3CO36', '(UO₂)₃(CO₃)₆⁶⁻', 'UO2:3 C:6', 54.0), ('U2CO3OH3', '(UO₂)₂CO₃(OH)₃⁻', 'UO2:2 C:1 H:-3', -0.855),
    ('CaUO2CO33', 'CaUO₂(CO₃)₃²⁻', 'Ca:1 UO2:1 C:3', 27.18), ('Ca2UO2CO33', 'Ca₂UO₂(CO₃)₃(aq)', 'Ca:2 UO2:1 C:3', 30.70),
    ('UO2SO4', 'UO₂SO₄(aq)', 'UO2:1 SO4:1', 3.15), ('UO2SO42', 'UO₂(SO₄)₂²⁻', 'UO2:1 SO4:2', 4.14), ('UO2SO43', 'UO₂(SO₄)₃⁴⁻', 'UO2:1 SO4:3', 3.02),
    ('UO2F', 'UO₂F⁺', 'UO2:1 F:1', 5.16), ('UO2F2', 'UO₂F₂(aq)', 'UO2:1 F:2', 8.83), ('UO2F3', 'UO₂F₃⁻', 'UO2:1 F:3', 10.90), ('UO2F4', 'UO₂F₄²⁻', 'UO2:1 F:4', 11.84),
    ('UO2Cl', 'UO₂Cl⁺', 'UO2:1 Cl:1', 0.17), ('UO2Cl2', 'UO₂Cl₂(aq)', 'UO2:1 Cl:2', -1.10), ('UO2NO3', 'UO₂NO₃⁺', 'UO2:1 NO3:1', 0.30),
    # phosphate: UO₂²⁺ + HPO₄²⁻ 7.24, + H₃PO₄ − H⁺ 1.12, + H₃PO₄ 0.76, + PO₄³⁻ 13.23 (rewritten on PO₄³⁻ with log K(HPO₄) 12.346, H₂PO₄ 19.553, H₃PO₄ 21.701)
    ('UO2HPO4', 'UO₂HPO₄(aq)', 'UO2:1 P:1 H:1', 7.24 + 12.346), ('UO2H2PO4', 'UO₂H₂PO₄⁺', 'UO2:1 P:1 H:2', 1.12 + 21.701),
    ('UO2H3PO4', 'UO₂H₃PO₄²⁺', 'UO2:1 P:1 H:3', 0.76 + 21.701), ('UO2PO4', 'UO₂PO₄⁻', 'UO2:1 P:1', 13.23)]:
    sp('U', sid, lab, nu, lk, 'NG')
# organic ligands (NEA 2005)
for sid, lab, nu, lk in [('UO2Ox', 'UO₂C₂O₄(aq)', 'UO2:1 Ox:1', 7.13), ('UO2Ox2', 'UO₂(C₂O₄)₂²⁻', 'UO2:1 Ox:2', 11.65), ('UO2Ox3', 'UO₂(C₂O₄)₃⁴⁻', 'UO2:1 Ox:3', 13.8),
                         ('UO2Cit', 'UO₂Cit⁻', 'UO2:1 Cit:1', 8.96), ('U2Cit2', '(UO₂)₂Cit₂²⁻', 'UO2:2 Cit:2', 21.3),
                         ('UO2Ac', 'UO₂(CH₃COO)⁺', 'UO2:1 Ac:1', 2.86), ('UO2Ac2', 'UO₂(CH₃COO)₂(aq)', 'UO2:1 Ac:2', 4.79), ('UO2Ac3', 'UO₂(CH₃COO)₃⁻', 'UO2:1 Ac:3', 6.36)]:
    sp('U', sid, lab, nu, lk, 'HU')
# uranyl solids
solid('U', 'Rutherfordine', 'UO₂CO₃ (rutherfordine)', 'UO2:1 C:1', -14.76, 330.04, '#f2e27a', 'NG')
solid('U', 'NaDiuranate', 'Na₂U₂O₇ (sodium diuranate)', 'Na:2 UO2:2 H:-6', 22.6, 634.03, '#f0c419', 'NG')
# ammonium diuranate ("yellowcake" from ammonia): no critical value; taken as the sodium salt's
# log K, with NH₄⁺ written as NH₃ + H⁺ (pKa 9.252)
solid('U', 'ADU', '(NH₄)₂U₂O₇ (ammonium diuranate)', 'N:2 UO2:2 H:-4', 22.6 - 2 * 9.252, 624.13, '#f3cf2a', 'A')
solid('U', 'UPhos', '(UO₂)₃(PO₄)₂·4H₂O (uranyl phosphate)', 'UO2:3 P:2', -53.32, 1082.1, '#f1ea8c', 'NG')
# studtite, the uranyl peroxide that H₂O₂ precipitates from acid uranyl solutions (Kubatko et al. 2003)
solid('U', 'Studtite', 'UO₂(O₂)·4H₂O (studtite)', 'UO2:1 H2O2:1 H:-2', -2.88, 374.1, '#f6f0c4', 'R')
# Crystalline UO₂ (the weighed powder) is a redox-active solid like MnO₂: it dissolves by oxidation
# at its surface (UO₂ → UO₂²⁺ + 2e⁻). E° = E°(UO₂²⁺/U⁴⁺) + (0.05916/2)·4.85 with log K 4.85 for
# U⁴⁺ + 2H₂O → UO₂(cr) + 4H⁺ (NEA 2003). From solution only amorphous UO₂·xH₂O forms.
OXS = []     # redox-active solids: (sym, id, name, formula, color, mw, ρ, grain cm, couple ox, n, E°, src, hazard)
def oxsolid(sym, sid, name, formula, color, mw, rho, size, ox, n, E0, src, hazard=''): OXS.append((sym, sid, name, formula, color, mw, rho, size, ox, n, E0, src, hazard))
# U₃O₈, what UO₂ becomes when heated in air: 3UO₂²⁺ + 2H₂O + 2e⁻ ⇌ U₃O₈ + 4H⁺, E° = 0.194 V from NEA ΔfG°
# (U₃O₈ −3369.5, UO₂²⁺ −952.6, H₂O −237.14 kJ/mol). Dissolves by oxidation, like UO₂.
oxsolid('U', 'U3O8s', 'Triuranium octoxide (U₃O₈, olive-black)', 'U₃O₈', '#2f3328', 842.08, 8.3, 1e-3, 'UO2:3 H:-4', 2, 0.194, 'NG',
        'What uranium oxides become on strong heating in air; dissolves in nitric acid.')
oxsolid('U', 'UO2s', 'Uranium dioxide (brown-black powder)', 'UO₂', '#2c2a26', 270.03, 10.97, 1e-3, 'UO2:1', 2, 0.273 + 0.029579 * 4.85, 'NG',
        'Weakly radioactive (α) and toxic; dissolves only in oxidizing acids (nitric).')
solid('U', 'UF4', 'UF₄·2.5H₂O', 'U4:1 F:4', -33.5, 359.06, '#4f8a52', 'NG')
solid('U', 'UOx2', 'U(C₂O₄)₂·6H₂O (uranium(IV) oxalate)', 'U4:1 Ox:2', -20.6, 522.1, '#6fa86a', 'A')
# U(IV) complexes (NEA 2003)
for sid, lab, nu, lk in [('UF3p', 'UF³⁺', 'U4:1 F:1', 9.42), ('UF2p', 'UF₂²⁺', 'U4:1 F:2', 16.56), ('UF3m', 'UF₃⁺', 'U4:1 F:3', 21.89), ('UF4aq', 'UF₄(aq)', 'U4:1 F:4', 26.34),
                         ('UCl3p', 'UCl³⁺', 'U4:1 Cl:1', 1.72), ('USO4', 'USO₄²⁺', 'U4:1 SO4:1', 6.58), ('USO42', 'U(SO₄)₂(aq)', 'U4:1 SO4:2', 10.51)]:
    xsp('U4', sid, lab, nu, lk, 'NG')
# colours: uranyl yellow (weak 414 nm band, stronger in carbonate), U(IV) green, U(III) red-brown
for s2 in ['UO2', 'UO2OH', 'U2O4OH2', 'UO2SO4', 'UO2Cl', 'UO2NO3', 'UO2Ac', 'UO2Ac2']: band(s2, 8, 414, 30)
band('U3O6OH5', 60, 425, 35); band('UO2CO33', 24, 449, 30); band('UO2CO32', 18, 440, 30); band('UO2Ox', 30, 420, 35); band('UO2Cit', 40, 420, 40)
for s2 in ['U4', 'UOH3', 'USO4', 'UCl3p', 'UF3p', 'UF2p']: band(s2, 58, 648, 30); band(s2, 20, 548, 20); band(s2, 20, 430, 25); band(s2, 14, 495, 20); band(s2, 40, 380, 50)
band('U3', 1500, 520, 60); band('U3', 1200, 880, 40); band('U3', 600, 360, 50)
# slow pairs: U(IV) + air (Halpern & Smith 1956), U(III) + water and air (estimates: U³⁺ solutions
# turn green over tens of minutes, at once on shaking in air)
slow('O2aq', 'x:U4', 0.015, 92.0, -1, 'HS', 'U(IV) oxidation by dissolved O₂: −d[U(IV)]/dt = k[U(IV)][O₂]/[H⁺], k = 2×10¹⁴·exp(−22 kcal/RT) s⁻¹ = 0.015 s⁻¹ at 25 °C')
slow('H2', 'x:U3', 4e-4, 50.0, 0, 'A', 'U³⁺ reduces water to H₂: −d[U(III)]/dt = k[U(III)], k ≈ 4×10⁻⁴ s⁻¹ (half-life about 30 min, estimate)')
slow('NO3', 'x:U4', 2.4e-5, 70.0, 1, 'A', 'U(IV) oxidation by nitric acid: −d[U(IV)]/dt = k[U(IV)][NO₃⁻][H⁺], k ≈ 2.4×10⁻⁵ M⁻²s⁻¹, Ea 70 kJ/mol (estimate: half an hour in cold 4 M HNO₃, minutes hot; the real reaction is autocatalysed by HNO₂)')
# oxidative dissolution of the UO₂ powder (rates per cm² of surface): nitric acid (estimate giving
# about 20 min for 0.5 g of fine powder in 4 M HNO₃ near 85 °C and a day cold) and dissolved O₂
# (≈10⁻⁹ mol m⁻² s⁻¹ in air-saturated acid, order of the literature on UO₂ corrosion)
slow('NO3', 's:UO2s', 5.9e-9, 60.0, 1, 'A', 'UO₂ + HNO₃ at the surface: rate = k·area·[NO₃⁻][H⁺], k ≈ 6×10⁻⁹ mmol cm⁻² s⁻¹ M⁻², Ea 60 kJ/mol (estimate)')
slow('NO3', 's:U3O8s', 5.9e-9, 60.0, 1, 'A', 'U₃O₈ + HNO₃ at the surface: as for UO₂ (estimate)')
slow('O2aq', 's:U3O8s', 4e-7, 40.0, 0, 'A', 'U₃O₈ + dissolved O₂ at the surface (estimate)')
slow('H2O2', 's:UO2s', 2e-6, 40.0, 0, 'A', 'UO₂ + H₂O₂ at the surface: rate = k·area·[H₂O₂], k ≈ 2×10⁻⁶ mmol cm⁻² s⁻¹ M⁻¹ (estimate: hours for 0.5 g of powder in 0.5 M peroxide)')
slow('H2O2', 's:U3O8s', 2e-6, 40.0, 0, 'A', 'U₃O₈ + H₂O₂ at the surface (estimate)')
slow('x:U4', 's:UO2s', 0, 0, 0, 'A', 'Crystalline UO₂ does not dissolve as U⁴⁺ in non-oxidizing acid at a useful rate (rate set to zero)')
slow('O2aq', 's:UO2s', 4e-7, 40.0, 0, 'A', 'UO₂ + dissolved O₂ at the surface: about 10⁻⁹ mol m⁻² s⁻¹ in air-saturated water (estimate)')
slow('O2aq', 'x:U3', 1e3, 20.0, 0, 'A', 'U³⁺ + O₂: k ≈ 10³ M⁻¹s⁻¹ (estimate: seconds in air-saturated water)')
# isotopes: depleted (0.20 % ²³⁵U) as stocked, or natural (0.7204 % ²³⁵U, 0.0054 % ²³⁴U)
iso('U', ['depleted (0.20 % ²³⁵U)', 'natural (0.720 % ²³⁵U)'], {'U-235': [0.0020, 0.007204], 'U-234': [0.000010, 0.000054]})
reag('U', 'cpd:UAc', 'Uranyl acetate dihydrate (depleted uranium)', 'UO₂(CH₃COO)₂·2H₂O', 'UO2:1 Ac:2', 424.15, '#f3e48a', '',
     'Weakly radioactive (α) and toxic; the electron-microscopy stain.')
reag('U', 'cpd:UO3', 'Uranium trioxide (orange powder)', 'UO₃', 'UO2:1 H:-2', 286.03, '#e8902a', 'xU', 'Weakly radioactive (α) and toxic; dissolves in acids as uranyl.')
xion('U', 'U3', 'U³⁺', 3, 200, ('U4:1', 'U3:1', 1, -0.553, 'NG'), [('UOH2p', 'UOH²⁺', 'U3:1 H:-1', -6.5, 'A')])

# ---- precipitates across the table (0.2.0.0) ----------------------------------------------------
# Ksp from ksp_crc.txt (OpenStax appendix, CRC values) -> code 'KC'. Each row: formula ->
# (element, mineral id, label, components, molar mass, colour)
KSPMAP = {
    'BaF2': ('Ba', 'BaF2', 'BaF₂', 'Ba:1 F:2', 175.32, '#f4f4f0'),
    'Ba(IO3)2': ('Ba', 'BaIO3', 'Ba(IO₃)₂', 'Ba:1 IO3:2', 487.13, '#f4f4f0'),
    'SrF2': ('Sr', 'SrF2', 'SrF₂', 'Sr:1 F:2', 125.62, '#f4f4f0'),
    'Sr(IO3)2': ('Sr', 'SrIO3', 'Sr(IO₃)₂', 'Sr:1 IO3:2', 437.43, '#f4f4f0'),
    'CaF2': ('Ca', 'Fluorite', 'CaF₂', 'Ca:1 F:2', 78.07, '#f4f4f0'), 'Ca3(PO4)2': ('Ca', 'CaPhos', 'Ca₃(PO₄)₂', 'Ca:3 P:2', 310.18, '#f4f4f0'),
    'Ca(IO3)2': ('Ca', 'CaIO3', 'Ca(IO₃)₂', 'Ca:1 IO3:2', 389.88, '#f4f4f0'),
    'MgF2': ('Mg', 'Sellaite', 'MgF₂', 'Mg:1 F:2', 62.30, '#f4f4f0'), 'Mg3(PO4)2': ('Mg', 'MgPhos', 'Mg₃(PO₄)₂', 'Mg:3 P:2', 262.86, '#f4f4f0'),
    
    'Co3(PO4)2': ('Co', 'CoPhos', 'Co₃(PO₄)₂', 'Co:3 P:2', 366.74, '#b86aa8'), 'Ni3(PO4)2': ('Ni', 'NiPhos', 'Ni₃(PO₄)₂', 'Ni:3 P:2', 366.02, '#a6d6a0'),
    'CuC2O4': ('Cu', 'CuOx', 'CuC₂O₄', 'Cu:1 Ox:1', 151.56, '#9cc9e6'), 'Cu3(PO4)2': ('Cu', 'CuPhos', 'Cu₃(PO₄)₂', 'Cu:3 P:2', 380.58, '#86bde3'),
    'PbF2': ('Pb', 'PbF2', 'PbF₂', 'Pb:1 F:2', 245.20, '#f4f4f0'), 'Pb(IO3)2': ('Pb', 'PbIO3', 'Pb(IO₃)₂', 'Pb:1 IO3:2', 557.0, '#f4f4f0'),
    'AgIO3': ('Ag', 'AgIO3', 'AgIO₃', 'Ag:1 IO3:1', 282.77, '#f4f4f0'), 'Ag2C2O4': ('Ag', 'AgOx', 'Ag₂C₂O₄', 'Ag:2 Ox:1', 303.76, '#f4f4f0'),
    'CdCO3': ('Cd', 'Otavite', 'CdCO₃', 'Cd:1 C:1', 172.42, '#f4f4f0'), 'CdS': ('Cd', 'Greenockite', 'CdS', 'Cd:1 S:1', 144.48, '#f2c21b'),
    'Cd3(PO4)2': ('Cd', 'CdPhos', 'Cd₃(PO₄)₂', 'Cd:3 P:2', 527.18, '#f4f4f0'),
    'Li2CO3': ('Li', 'Zabuyelite', 'Li₂CO₃', 'Li:2 C:1', 73.89, '#f4f4f0'), 'LiF': ('Li', 'Griceite', 'LiF', 'Li:1 F:1', 25.94, '#f4f4f0'),
    'Li3PO4': ('Li', 'LiPhos', 'Li₃PO₄', 'Li:3 P:1', 115.79, '#f4f4f0'),
    'HgS': ('Hg', 'Metacinnabar', 'HgS (black)', 'Hg:1 S:1', 232.66, '#1c1b1d'), 'HgI2': ('Hg', 'HgI2', 'HgI₂ (scarlet)', 'Hg:1 I:2', 454.40, '#e1371e'),
    'TlCl': ('Tl', 'TlCl', 'TlCl', 'Tl:1 Cl:1', 239.84, '#f4f4f0'), 'TlBr': ('Tl', 'TlBr', 'TlBr', 'Tl:1 Br:1', 284.29, '#f6f1d8'),
    'TlI': ('Tl', 'TlI', 'TlI', 'Tl:1 I:1', 331.29, '#f2df63'), 'Tl2CrO4': ('Tl', 'TlCr', 'Tl₂CrO₄', 'Tl:2 Cr6:1', 524.76, '#f4d53a'),
    'Y2(CO3)3': ('Y', 'YCarb', 'Y₂(CO₃)₃', 'Y:2 C:3', 357.84, '#f4f4f0'), 'YF3': ('Y', 'YF3', 'YF₃', 'Y:1 F:3', 145.90, '#f4f4f0'),
    'Y(IO3)3': ('Y', 'YIO3', 'Y(IO₃)₃', 'Y:1 IO3:3', 613.61, '#f4f4f0'), 'Nd2(CO3)3': ('Nd', 'NdCarb', 'Nd₂(CO₃)₃', 'Nd:2 C:3', 468.51, '#e2d2ea'),
    'La(IO3)3': ('La', 'LaIO3', 'La(IO₃)₃', 'La:1 IO3:3', 663.62, '#f4f4f0'), 'ScF3': ('Sc', 'ScF3', 'ScF₃', 'Sc:1 F:3', 101.95, '#f4f4f0'),
    'SnS': ('Sn', 'Herzenbergite', 'SnS', 'Sn:1 S:1', 150.78, '#5b4632'), 'BiI3': ('Bi', 'BiI3', 'BiI₃', 'Bi:1 I:3', 589.69, '#3b2a25'),
}
for ln in open(os.path.join(HERE, 'ksp_crc.txt'), encoding='utf-8'):
    if ln.startswith('#') or not ln.strip(): continue
    name, formula, ksp = [x.strip() for x in ln.split('|')]
    if formula in ('BaCO3', 'SrCO3', 'MnCO3', 'FeCO3', 'ZnCO3'): continue   # already in the chemistry module (BaC, SrC, MnC, FeC, ZnC)
    if formula not in KSPMAP: raise SystemExit('ksp row without a mapping: ' + formula)
    sym, sid, label, nu, mw, color = KSPMAP[formula]
    solid(sym, sid, label, nu, math.log10(float(ksp)), mw, color, 'KC')
# Hg(II) iodo complexes (scarlet HgI₂ dissolves in excess iodide as colourless HgI₄²⁻; NIST SRD 46)
for sid, lab, n, lk in [('HgI', 'HgI⁺', 1, 12.87), ('HgI2aq', 'HgI₂(aq)', 2, 23.82), ('HgI3', 'HgI₃⁻', 3, 27.6), ('HgI4', 'HgI₄²⁻', 4, 29.83)]:
    sp('Hg', sid, lab, f'Hg:1 I:{n}', lk, 'R')

# ---- further oxidation states with their colours (0.2.0.0) -------------------------------------
# vanadium: V(V) yellow → V(IV) blue → V(III) green → V(II) violet with zinc in acid
xion('V', 'VO', 'VO²⁺', 2, 108, ('VO2:1 H:2', 'VO:1', 1, 0.991, 'W'), [('VOOH', 'VOOH⁺', 'VO:1 H:-1', -5.67, 'CM')],
     ('VO(OH)₂', 5.85, 'CM', 'VO:1 H:-2', 100.96))
xion('V', 'V3', 'V³⁺', 3, 190, ('VO:1 H:2', 'V3:1', 1, 0.337, 'W'), [('VOH2', 'VOH²⁺', 'V3:1 H:-1', -2.26, 'CM')], ('V(OH)₃', 7.65, 'CM', 'V3:1 H:-3', 101.96))
xion('V', 'V2', 'V²⁺', 2, 100, ('V3:1', 'V2:1', 1, -0.255, 'W'), [('VOHp', 'VOH⁺', 'V2:1 H:-1', -6.49, 'CM')])
band('VO', 17, 765, 60); band('VO', 7, 625, 45); band('VOOH', 17, 765, 60)
band('V3', 8, 400, 40); band('V3', 6, 600, 50); band('VOH2', 8, 400, 40); band('VOH2', 6, 600, 50)
band('V2', 4, 850, 60); band('V2', 4.5, 560, 50); band('V2', 8, 360, 40)
slow('O2aq', 'x:V2', 1e3, 20.0, 0, 'A', 'V²⁺ + dissolved O₂: fast (k ≈ 10³ M⁻¹s⁻¹, estimate; V(II) solutions must be kept under nitrogen)')
slow('O2aq', 'x:V3', 0.05, 60.0, 0, 'A', 'V³⁺ + dissolved O₂: slow, hours in air (k ≈ 0.05 M⁻¹s⁻¹, estimate)')
slow('H2', 'x:V2', 1e-6, 60.0, 0, 'A', 'V²⁺ reduces water to H₂ only slowly (k ≈ 10⁻⁶ s⁻¹, estimate)')
# chromium(II): sky blue, from Cr³⁺ with zinc in acid; air turns it back at once
xion('Cr', 'Cr2', 'Cr²⁺', 2, 100, ('Cr:1', 'Cr2:1', 1, -0.407, 'W'), [('CrOHp', 'CrOH⁺', 'Cr2:1 H:-1', -5.5, 'CM')])
band('Cr2', 4.8, 712, 80)
slow('O2aq', 'x:Cr2', 1e3, 20.0, 0, 'A', 'Cr²⁺ + dissolved O₂: fast (k ≈ 10³ M⁻¹s⁻¹, estimate)')
slow('H2', 'x:Cr2', 2e-6, 60.0, 0, 'A', 'Cr²⁺ reduces water to H₂ slowly (days in acid; k ≈ 2×10⁻⁶ s⁻¹, estimate)')
# cerium(IV): orange-yellow oxidant (cerimetry); europium(II) from Eu³⁺ with zinc
xion('Ce', 'Ce4', 'Ce⁴⁺', 4, 220, ('Ce4:1', 'Ce:1', 1, 1.72, 'W'), [('CeOH3', 'CeOH³⁺', 'Ce4:1 H:-1', 1.1, 'A'), ('CeSO4', 'CeSO₄²⁺', 'Ce4:1 SO4:1', 3.5, 'A'), ('CeSO42', 'Ce(SO₄)₂(aq)', 'Ce4:1 SO4:2', 5.8, 'A')],
     ('CeO₂·xH₂O (hydrous ceric oxide)', -8.2, 'A', 'Ce4:1 H:-4', 172.11))
for s2 in ['Ce4', 'CeOH3', 'CeSO4', 'CeSO42']: band(s2, 5600, 320, 40)
reag('Ce', 'cpd:CAN', 'Ceric ammonium nitrate', '(NH₄)₂Ce(NO₃)₆', 'N:2 Ce4:1 NO3:6', 548.22, '#f39c1e', '', 'Strong oxidizer; orange crystals. The cerimetric titrant.')
xion('Eu', 'Eu2', 'Eu²⁺', 2, 100, ('Eu:1', 'Eu2:1', 1, -0.35, 'W'))
slow('O2aq', 'x:Eu2', 1e2, 20.0, 0, 'A', 'Eu²⁺ + dissolved O₂: fast (estimate)')

# ---- radioactive decay of the stocked isotope ---------------------------------------------------
# sym: (mass number, mode, daughter, branch of first mode, second mode, second daughter, MeV deposited per decay)
# Daughters of short-lived progeny are collapsed into the parent decay when the progeny live < 1 h.
DEC = {
    'Tc': (99, 'β⁻', 'Ru', 1, None, None, .085), 'Pm': (147, 'β⁻', 'Sm', 1, None, None, .062),
    'Po': (210, 'α', 'Pb', 1, None, None, 5.41), 'At': (211, 'EC', 'Po', .582, 'α', 'Bi', 2.97),
    'Rn': (222, 'α', 'Po', 1, None, None, 5.59), 'Fr': (223, 'β⁻', 'Ra', 1, None, None, .37),
    'Ra': (226, 'α', 'Rn', 1, None, None, 4.87), 'Ac': (227, 'β⁻', 'Th', .986, 'α', 'Fr', .02),
    'Th': (232, 'α', 'Ra', 1, None, None, 4.08), 'Pa': (231, 'α', 'Ac', 1, None, None, 5.15),
    'U': (238, 'α', 'Th', 1, None, None, 4.27), 'Np': (237, 'α', 'Pa', 1, None, None, 4.96),
    'Pu': (239, 'α', 'U', 1, None, None, 5.24), 'Am': (241, 'α', 'Np', 1, None, None, 5.64),
    'Cm': (244, 'α', 'Pu', 1, None, None, 5.90), 'Bk': (249, 'β⁻', 'Cf', 1, None, None, .033),
    'Cf': (252, 'α', 'Cm', .969, 'SF', 'Ba+Mo', 11.8), 'Es': (253, 'α', 'Bk', 1, None, None, 6.74),
    'Fm': (257, 'α', 'Cf', 1, None, None, 6.86), 'Md': (258, 'α', 'Es', 1, None, None, 7.27),
    'No': (259, 'α', 'Fm', .75, 'EC', 'Md', 7.9), 'Lr': (266, 'SF', 'Sb+Te', 1, None, None, 190),
    'Rf': (267, 'SF', 'Te+Te', 1, None, None, 195), 'Db': (268, 'SF', 'Te+I', 1, None, None, 200),
    'Sg': (269, 'α', 'Rf', 1, None, None, 8.6), 'Bh': (270, 'α', 'Db', 1, None, None, 8.9),
    'Hs': (269, 'α', 'Sg', 1, None, None, 9.2), 'Mt': (278, 'α', 'Bh', 1, None, None, 9.4),
    'Ds': (281, 'SF', 'Cs+Cs', 1, None, None, 210), 'Rg': (282, 'α', 'Mt', 1, None, None, 9.0),
    'Cn': (285, 'α', 'Ds', 1, None, None, 9.2), 'Nh': (286, 'α', 'Rg', 1, None, None, 9.6),
    'Fl': (289, 'α', 'Cn', 1, None, None, 9.9), 'Mc': (290, 'α', 'Nh', 1, None, None, 9.9),
    'Lv': (293, 'α', 'Fl', 1, None, None, 10.5), 'Ts': (294, 'α', 'Mc', 1, None, None, 10.8),
    'Og': (294, 'α', 'Lv', 1, None, None, 11.6),
}
# Long-lived primordial radionuclides in natural elements (activity only, chemistry unchanged).
NATURAL = {'K': '⁴⁰K, 0.0117 % of natural potassium (1.25×10⁹ y)', 'Rb': '⁸⁷Rb, 27.8 % (4.9×10¹⁰ y)', 'Bi': '²⁰⁹Bi (2.0×10¹⁹ y, treated as stable)'}


# ---------------------------------------------------------------------------------------------
# NUCLIDES (0.1.3.0): every nuclide the simulator follows, with its decay modes and daughters.
# Chain members come from chains_wikipedia.txt; the stocked isotopes not in that file are below.
# Heat: α and recoil energy is deposited in full; a β⁻ decay deposits about 0.4 Q (the neutrino
# carries the rest, model estimate); a fission about 0.85 of ~200 MeV (fragment kinetic energy).
# ---------------------------------------------------------------------------------------------
EXTRA_NUC = """
Tc-99 | b- | 2.111e5 y | 0.294 | Ru
Pm-147 | b- | 2.6234 y | 0.224 | Sm
At-211 | EC 58.2; a 41.8 | 7.214 h | 0.786; 5.982 | Po-211; Bi
Pu-239 | a | 24110 y | 5.245 | U
Bk-249 | b- | 330 d | 0.125 | Cf-249
Es-253 | a | 20.47 d | 6.739 | Bk-249
Md-258 | a | 51.6 d | 7.27 | Es-254
No-259 | a 75; EC 25 | 58 min | 7.9; 0.5 | Fm-255; Md
Lr-266 | SF | 11 h | 200 | SF
Cm-248 | a 91.61; SF 8.39 | 3.48e5 y | 5.162; 200 | Pu-244; SF
U-235 | a | 7.04e8 y | 4.679 | Th-231
Th-231 | b- | 25.52 h | 0.391 | Pa-231
"""
UNITS_S = {'y': 3.15576e7, 'd': 86400, 'h': 3600, 'min': 60, 's': 1, 'ms': 1e-3, 'us': 1e-6, 'ns': 1e-9}
def parse_nuclides():
    lines = open(os.path.join(HERE, 'chains_wikipedia.txt'), encoding='utf-8').read().splitlines() + EXTRA_NUC.splitlines()
    nucs = {}
    for ln in lines:
        if not ln.strip() or ln.startswith('#'): continue
        f = [x.strip() for x in ln.split('|')]
        nid, modes, hl, energies, prods = f
        v, u = hl.split(); half = float(v) * UNITS_S[u]
        ms = []
        for m, q, d in zip(modes.split(';'), energies.split(';'), prods.split(';')):
            m = m.split(); kind = m[0]; br = float(m[1]) / 100 if len(m) > 1 else 1.0
            ms.append([kind, br, float(q), d.strip()])
        # branches below 1 % are folded into the main branch (Pa-234m IT, Bi-214 α, Bi-211 β⁻, ...)
        main = max(ms, key=lambda x: x[1]); keep = [x for x in ms if x[1] >= 1e-2]
        keep = sorted(keep, key=lambda x: -x[1])[:2]   # the module follows at most two modes (Db-263's 7 % EC is dropped)
        tot = sum(x[1] for x in keep); keep = [[x[0], x[1] / tot, x[2], x[3]] for x in keep]
        nucs[nid] = dict(half=half, modes=keep)   # later entries (isotope pages) override earlier ones
    return nucs
KIND = {'a': 0, 'b-': 1, 'EC': 2, 'SF': 3, 'IT': 4}
DEPOSIT = {'a': 1.0, 'b-': 0.4, 'EC': 1.0, 'SF': 0.85, 'IT': 1.0}

UNIT = {'g': 1e3, 'mg': 1, 'ug': 1e-3, 'ng': 1e-6}

def num(s):
    m = re.search(r'-?\d+(\.\d+)?(e-?\d+)?', s.replace('−', '-'))
    return float(m.group(0)) if m else float('nan')

def half_seconds(text):
    t = text.split('(')[0].strip().replace('×10', 'e')
    v, u = t.split()[0], t.split()[1]
    v = float(v.replace('e3', 'e3'))
    f = {'y': 365.25 * 86400, 'd': 86400, 'h': 3600, 'min': 60, 's': 1, 'ms': 1e-3, 'us': 1e-6}[u]
    return v * f

def availDisplay(text):
    amount, unit = text.split()
    if unit == 'atoms': return amount.replace('e', '×10^') + (' atom' if float(amount) == 1 else ' atoms') if 'e' not in amount else '10' + str(round(math.log10(float(amount)))).translate(str.maketrans('0123456789', '⁰¹²³⁴⁵⁶⁷⁸⁹')) + ' atoms'
    return amount + ' ' + {'ug': 'µg'}.get(unit, unit)

def cstr(s):
    if s is None: return 'NULL'
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'

def cnum(x):
    return 'NAN' if x is None or (isinstance(x, float) and math.isnan(x)) else repr(float(x))

def main():
    phys = {}
    for line in open(os.path.join(HERE, 'elements_wikipedia.txt'), encoding='utf-8'):
        if line.startswith('#') or not line.strip(): continue
        f = line.rstrip('\n').split('|')
        phys[f[1]] = f
    nuc = {}
    for line in open(os.path.join(HERE, 'nuclides_wikipedia.txt'), encoding='utf-8'):
        if line.startswith('#') or not line.strip(): continue
        f = line.rstrip('\n').split('|')
        if len(f) >= 5: nuc[f[0]] = (int(f[3]), half_seconds(f[4]))
        else: nuc[f[0]] = (int(f[1]), half_seconds(f[2]))
    rows = []
    global E_half; E_half = {}
    for sym, f in sorted(phys.items(), key=lambda kv: int(kv[1][0])):
        Z = int(f[0])
        if sym not in E: raise SystemExit('missing element ' + sym)
        e = E[sym]
        mw = num(f[6])
        d = DEC.get(sym)
        A, half = (None, 0.0)
        if d:
            A = d[0]
            if sym in nuc: A, half = nuc[sym]
            else: raise SystemExit('no half-life for ' + sym)
            if A != d[0]: raise SystemExit(f'isotope mismatch {sym} {A} {d[0]}')
            E_half[sym] = half
            mw = float(A)
        amount, unit = e['avail'].split()
        if unit == 'atoms': availMmol = float(amount) / NA * 1e3
        elif e['kind'] == 'S' and e['cpd'] and e['cpd']['mw'] > 0:   # the stock is weighed as its compound
            per = float(e['cpd']['nu'].split()[0].split(':')[1])
            availMmol = float(amount) * UNIT[unit] / e['cpd']['mw'] * per
        else: availMmol = float(amount) * UNIT[unit] / mw
        shape = e['shape']; size = float(shape[1:]); sheet = 1 if shape[0] == 's' else 0
        rho = num(f[7])
        io = e['ion']
        hyd = e['hyd'] or (None, None); sol = e['solid'] or (None, None, None, None, None)
        E0 = e['E0'] or (None, None); dfH = e['dfH'] or (None, None)
        c = e['cpd'] or {}
        cplx = ';'.join(f"{x[0]}|{x[1]}|{x[2]}|{x[3]}|{x[4]}" for x in e['cplx'] if x[1])
        def split2(s):
            if not s: return ('', '')
            a, b = s.split('+'); return (a, b)
        dd = (d[2], d[3], d[4], d[5], d[6], d[1]) if d else None
        q = lambda x: "'%s'" % x
        vals = [str(Z), cstr(sym), cstr(f[2]), cstr(f[3]), cstr(f[4]), cstr(f[5]), cstr(f[6]), cnum(mw), cstr(f[7]), cstr(f[8]), cstr(f[9]), cstr(f[10]), cstr(f[11]),
            q(e['kind']), cstr(e['form']), cnum(rho), cnum(size), str(sheet), cnum(e['kH']), cnum(e['kW']), str(e['oxPassive']),
            cstr(io['id'] if io else None), cstr(io['label'] if io else None), str(io['z'] if io else 0), cnum(io['lam'] if io else None), str(1 if io and io['new'] else 0),
            cnum(E0[0]), cstr(E0[1]), cnum(dfH[0]), cstr(dfH[1]), cnum(hyd[0]), cstr(hyd[1]),
            cstr(sol[0]), cnum(sol[1]), cstr(sol[2]), cstr(sol[3]), cnum(sol[4]), cstr(cplx or None),
            cstr(c.get('name')), cstr(c.get('formula')), cstr(c.get('nu')), cnum(c.get('mw')), cstr(e.get('cpdHazard')),
            cnum(availMmol), cstr(availDisplay(e['avail'])), cstr(e['hazard']), cstr(e['note']), str(A or 0), cnum(half),
            cstr(dd[5] if dd else None), cstr(dd[0] if dd else None), cnum(dd[1] if dd else None), cstr(dd[2] if dd else None), cstr(dd[3] if dd else None),
            cnum(dd[4] if dd else None), cstr(e['existing']), cstr(NATURAL.get(sym)), str(1 if c.get('phase') else 0)]
        assert len(vals) == 58
        rows.append('  {' + ', '.join(vals) + '}')
    nucs = parse_nuclides()
    zof = {f[1]: int(f[0]) for f in phys.values()}
    ref = {}   # element -> reference nuclide id (the stocked isotope)
    for sym, d in DEC.items(): ref[zof[sym]] = f'{sym}-{d[0]}'
    # topological order: every parent before its daughters, so that one clock step can carry
    # short-lived progeny through the chain
    kids = {n: [m[3] for m in nucs[n]['modes'] if m[3] in nucs] for n in nucs}
    order, seen = [], set()
    def visit(n):
        if n in seen: return
        seen.add(n)
        for p2 in nucs:
            if n in kids[p2]: visit(p2)
        order.append(n)
    for n in sorted(nucs, key=lambda n: (-int(re.sub('[^0-9]', '', n.split('-')[1])), zof[n.split('-')[0]])): visit(n)
    idx = {n: i for i, n in enumerate(order)}
    def frag(Z):
        return (Z - 56, 56) if Z <= 100 else (Z // 2, Z - Z // 2)
    nrows = []
    for n in order:
        sym, A = n.split('-'); Z = zof[sym]; nu = nucs[n]
        if ref.get(Z) == n and abs(nu['half'] - E_half[sym]) > 0.02 * E_half[sym]:
            print('note: half-life of', n, 'from chain table', nu['half'], 'vs element table', E_half[sym])
        ms = []
        for kind, br, q, d in nu['modes']:
            if kind == 'SF': z1, z2 = frag(Z); ms.append((KIND[kind], br, q * DEPOSIT[kind], -1, z1, z2))
            elif d in idx: ms.append((KIND[kind], br, q * DEPOSIT[kind], idx[d], zof[d.split('-')[0]], 0))
            else:
                dsym = d.split('-')[0]; ms.append((KIND[kind], br, q * DEPOSIT[kind], -1, zof[dsym], 0))
        while len(ms) < 2: ms.append((0, 0.0, 0.0, -1, 0, 0))
        mstr = ', '.join('{%d, %r, %r, %d, %d, %d}' % m for m in ms)
        nrows.append('  {"%s", %d, %s, %r, %d, %d, {%s}}' % (n, Z, A.rstrip('m') if not A.endswith('m') else A[:-1], nu['half'], 1 if ref.get(Z) == n else 0, len(nu['modes']), mstr))
    out = os.path.join(HERE, '..', 'modules', 'elements_data.h')
    with open(out, 'w', encoding='utf-8') as fh:
        fh.write('/* Generated by native/data/elements_chem.py from the stored data files. Do not edit. */\n')
        fh.write('static const ElRow ROWS[] = {\n' + ',\n'.join(rows) + '\n};\n')
        fh.write('/* Nuclides: id, Z, A, half-life s, is the element\'s reference (stocked) isotope, modes {kind 0 a 1 b- 2 EC 3 SF 4 IT, branch, MeV deposited, daughter nuclide index or -1, daughter element, second fission fragment} */\n')
        fh.write('static const Nuclide NUCS[] = {\n' + ',\n'.join(nrows) + '\n};\n#define NNUC %d\n' % len(nrows))
        pr = []
        for sym2, (label, tA, chans, src) in PROD.items():
            for nid, _ in chans:
                if nid not in idx: raise SystemExit('production nuclide missing from chains: ' + nid)
            cs = ', '.join('{%d, %r}' % (idx[nid], pb) for nid, pb in chans)
            pr.append('  {%d, %s, %d, %d, {%s}, %s}' % (zof[sym2], cstr(label), tA, len(chans), cs, cstr(src)))
        fh.write('/* Accelerator production: Z, reaction, target mass number, channels {nuclide index, cross section pb}, source */\n')
        fh.write('static const Prod PRODS[] = {\n' + ',\n'.join(pr) + '\n};\n#define NPROD %d\n' % len(pr))
        xr = []
        for x in EXTRA:
            sp = ';'.join(f"{a}|{b}|{c}|{d}|{e}" for a, b, c, d, e in x['sp'])
            so = x['solid'] or (None, None, None, None, None)
            ox, red, ne, E0, src = x['couple']
            xr.append('  {%s, %s, %s, %d, %s, %s, %s, %s, %s, %s, %s, %s, %s, %d, %s, %s}' % (cstr(x['sym']), cstr(x['id']), cstr(x['label']), x['z'], cnum(x['lam']),
                cstr(sp or None), cstr(so[0]), cnum(so[1]), cstr(so[2]), cstr(so[3]), cnum(so[4]), cstr(ox), cstr(red), ne, cnum(E0), cstr(src)))
        fh.write('/* Extra oxidation states: element, id, label, charge, λ, species, solid (label, log*Ks, src, nu, mw), couple (ox, red, n, E°, src) */\n')
        fh.write('static const XIon XIONS[] = {\n' + ',\n'.join(xr) + '\n};\n#define NXION %d\n' % len(xr))
        q2 = lambda v: cstr(v) if isinstance(v, str) or v is None else cnum(v)
        fh.write('/* 0.2.0.0 depth data: bands, slow pairs, isotopic compositions, further solids and stock compounds */\n')
        fh.write('static const BandRow BANDROWS[] = {\n' + ',\n'.join('  {%s, %r, %r, %r, %s}' % (cstr(a), float(b), float(c), float(d), cstr(e)) for a, b, c, d, e in BANDS) + '\n};\n#define NBANDROW %d\n' % len(BANDS))
        fh.write('static const RateRow RATEROWS[] = {\n' + ',\n'.join('  {%s, %s, %r, %r, %r, %s, %s}' % (cstr(a), cstr(b), float(c), float(d), float(e), cstr(f), cstr(g)) for a, b, c, d, e, f, g in RATES) + '\n};\n#define NRATEROW %d\n' % len(RATES))
        isr = []
        for sym2, (labels, fr) in ISO.items():
            for nid, fs in fr.items():
                if nid not in idx: raise SystemExit('isotope nuclide missing: ' + nid)
                fs = list(fs) + [0.0] * (4 - len(fs))
                isr.append('  {%s, %s, {%s}, %d, {%s}}' % (cstr(sym2), cstr(nid), ', '.join(repr(float(x)) for x in fs), len(labels), ', '.join(cstr(l) for l in labels + [''] * (4 - len(labels)))))
        fh.write('static const IsoRow ISOROWS[] = {\n' + ',\n'.join(isr) + '\n};\n#define NISOROW %d\n' % len(isr))
        fh.write('static const SolRow SOLROWS[] = {\n' + ',\n'.join('  {%s, %s, %s, %s, %r, %r, %s, %s, %r, %r}' % (cstr(a), cstr(b), cstr(c), cstr(d), float(e), float(f), cstr(g), cstr(h), float(i), float(j)) for a, b, c, d, e, f, g, h, i, j in XSOL) + '\n};\n#define NSOLROW %d\n' % len(XSOL))
        fh.write('static const OxRow OXROWS[] = {\n' + ',\n'.join('  {%s, %s, %s, %s, %s, %r, %r, %r, %s, %d, %r, %s, %s}' % (cstr(a), cstr(b), cstr(c), cstr(d), cstr(e), float(f), float(g), float(h), cstr(i), j, float(k), cstr(l), cstr(m)) for a, b, c, d, e, f, g, h, i, j, k, l, m in OXS) + '\n};\n#define NOXROW %d\n' % len(OXS))
        fh.write('static const RgRow RGROWS[] = {\n' + ',\n'.join('  {%s, %s, %s, %s, %s, %r, %s, %s, %s}' % (cstr(a), cstr(b), cstr(c), cstr(d), cstr(e), float(f), cstr(g), cstr(h), cstr(i)) for a, b, c, d, e, f, g, h, i in XRG) + '\n};\n#define NRGROW %d\n' % len(XRG))
    print('wrote', len(rows), 'elements to', out)

if __name__ == '__main__':
    main()
