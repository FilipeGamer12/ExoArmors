"""Sintetiza todos os sons do ExoArmors a partir de osciladores e ruido. Nenhuma amostra gravada."""
import json
from pathlib import Path
import numpy as np, soundfile as sf
from scipy.signal import butter, sosfilt
SR = 44100; A = Path(__file__).parent.parent/'src/main/resources/assets/exoarmors'
rng = np.random.default_rng(11)
T = lambda d: np.arange(int(SR*d))/SR
def sweep(f0, f1, d, curve=4.): # queda (ou subida) exponencial de frequencia
    t = T(d); f = f1+(f0-f1)*np.exp(-curve*t/d); return 2*np.pi*np.cumsum(f)/SR
def filt(x, lo=None, hi=None):
    if lo: x = sosfilt(butter(2, lo, 'hp', fs=SR, output='sos'), x)
    if hi: x = sosfilt(butter(2, hi, 'lp', fs=SR, output='sos'), x)
    return x
noise = lambda d: rng.normal(0, 1, int(SR*d))
def env(d, a=.002, k=6.): t = T(d); return np.minimum(1, t/a)*np.exp(-k*t/d)
def echo(x, gaps=((.043, .32), (.071, .2), (.109, .12)), tail=.18):
    y = np.concatenate([x, np.zeros(int(SR*tail))])
    for g, v in gaps: n = int(SR*g); y[n:] += v*np.concatenate([x, np.zeros(int(SR*tail))])[:-n]
    return y
def mix(*xs): n = max(map(len, xs)); return sum(np.pad(x, (0, n-len(x))) for x in xs)
def at(x, d): return np.concatenate([np.zeros(int(SR*d)), x])
def save(name, x, peak=.85):
    x = np.tanh(1.2*x/np.abs(x).max()); f = int(SR*.012); x[-f:] *= np.linspace(1, 0, f); x *= peak/np.abs(x).max()
    p = A/f'sounds/{name}.ogg'; p.parent.mkdir(parents=True, exist_ok=True); sf.write(p, x.astype(np.float32), SR, format='OGG', subtype='VORBIS')
    c = np.abs(np.fft.rfft(x)); print(f'{name:18s} {len(x)/SR:.2f}s  centro {int((c*np.fft.rfftfreq(len(x), 1/SR)).sum()/c.sum())} Hz')
def zap(f0, f1, d, ring, k): # laser classico de ficcao: queda rapida + harmonicos metalicos + estalo
    p = sweep(f0, f1, d, 5); s = np.sin(p+1.6*np.sin(p*ring)*env(d, .001, 5))+.35*np.sign(np.sin(p*.5))*env(d, .001, 9)
    return filt(echo(s*env(d, .0015, k)+.35*filt(noise(d), 2500)*env(d, .0005, 60)), hi=5200)
for i, (a, b) in enumerate(((2300, 190), (2150, 175), (2480, 205))): save(f'laser_ion{i+1}', zap(a, b, .26, 1.502, 5))
for i, (a, b) in enumerate(((1500, 95), (1380, 88), (1620, 102))): # MK3: dois disparos quase juntos, mais graves
    save(f'laser_plasma{i+1}', mix(zap(a, b, .30, 2.01, 4.5), .7*at(zap(a*1.34, b*1.3, .24, .749, 5), .035), .6*np.sin(sweep(170, 48, .22))*env(.22, .002, 5)))
d = 2.0; t = T(d); p = sweep(70, 1150, d, -2.6) if False else 2*np.pi*np.cumsum(70*(1150/70)**((t/d)**1.4))/SR
trem = .7+.3*np.sin(2*np.pi*np.cumsum(5+26*(t/d)**2)/SR)
save('beam_charge', (np.sin(p)+.5*np.sin(1.5*p)+.25*np.sign(np.sin(p*.5))+.25*filt(noise(d), 1500, 6000)*(t/d)**2)*trem*(.12+.88*(t/d)**1.3), .7)
d = 1.0; t = T(d); save('beam_ready', (np.sin(2*np.pi*1150*t)+.5*np.sin(2*np.pi*1725*t+np.sin(2*np.pi*31*t)))*(.75+.25*np.sin(2*np.pi*24*t)), .45)
save('beam_fire', echo(mix(1.2*np.sin(sweep(190, 30, 1.1, 5))*env(1.1, .002, 4), zap(3200, 110, .7, 1.26, 3.2), .8*filt(noise(1.1), 90, 2600)*env(1.1, .003, 5)), ((.09, .35), (.17, .25), (.29, .15)), .5), .95)
save('shield_up', echo((np.sin(sweep(180, 920, .55, -2))+.4*np.sin(sweep(271, 1383, .55, -2)))*env(.55, .08, 2.2), tail=.3), .6)
save('shield_down', echo((np.sin(sweep(900, 150, .5, 3))+.4*np.sin(sweep(1353, 226, .5, 3)))*env(.5, .01, 3), tail=.25), .55)
for i, f in enumerate((620, 700)): save(f'shield_hit{i+1}', echo(mix(sum(np.sin(2*np.pi*f*r*T(.5)+.8*np.sin(2*np.pi*13*T(.5)))/r for r in (1, 1.51, 2.27))*env(.5, .001, 7), .5*np.sin(sweep(240, 60, .16))*env(.16, .001, 5))), .7)
d = 1.3; rg = np.random.default_rng(11); br = [.9*np.sin(sweep(260, 38, .5, 4))*env(.5, .001, 4), 1.1*filt(noise(.35), 1800, 9000)*env(.35, .0005, 7)] # vidro de energia se partindo
for k in range(26): fq = rg.uniform(1700, 6800); br.append(at(rg.uniform(.12, .5)*np.sin(2*np.pi*fq*T(.22))*env(.22, .0005, 9), .015+rg.exponential(.16)))
save('shield_break', echo(mix(*br, .5*np.sin(sweep(900, 90, .9, 3))*env(.9, .01, 3)), tail=.3), .85)
for i, f in enumerate((1, 1.12, .9)): # encaixe metalico
    save(f'lock{i+1}', echo(mix(sum(np.sin(2*np.pi*q*f*T(.28))*env(.28, .0005, k)*v for q, k, v in ((410, 9, 1), (1130, 14, .7), (2370, 20, .5), (3910, 28, .35))), .9*filt(noise(.05), 700, 7000)*env(.05, .0005, 6), .8*np.sin(sweep(150, 55, .12))*env(.12, .001, 4)), ((.03, .22),), .1), .8)
d = .85; t = T(d); v = np.interp(t, [0, .12, .65, d], [160, 430, 400, 130]); p = 2*np.pi*np.cumsum(v)/SR
save('servo', (.6*np.sign(np.sin(p))*.4+.5*np.sin(2.01*p)+.18*filt(noise(d), 900, 5000))*np.interp(t, [0, .05, .7, d], [0, 1, .8, 0])*(.9+.1*np.sin(2*np.pi*47*t)), .45)
d = 1.1; t = T(d); save('hatch', mix(.8*filt(noise(d), 120, 1400)*np.interp(t, [0, .1, .8, d], [0, 1, .6, 0]), .5*np.sin(2*np.pi*(58+6*np.sin(9*t))*t)*np.interp(t, [0, .1, .9, d], [0, 1, .8, 0]), at(.9*np.sin(sweep(130, 45, .15))*env(.15, .001, 4), .92)), .6)
rg = np.random.default_rng(23); d = 1.15; w = [.5*filt(noise(d), 1200, 7000)*np.interp(T(d), [0, .25, .8, d], [0, 1, .7, 0])*(.6+.4*np.sin(2*np.pi*38*T(d))), .35*np.sin(sweep(140, 520, d, -1.5))*np.interp(T(d), [0, .2, .9, d], [0, 1, .6, 0])] # nanobos: areia metalica
for k in range(64): fq = rg.uniform(1400, 5200); w.append(at(rg.uniform(.05, .22)*np.sin(2*np.pi*fq*T(.05))*env(.05, .0005, 7), rg.uniform(0, d-.1)))
save('nano', echo(mix(*w), tail=.12), .6)
tone = lambda f, d: (np.sin(2*np.pi*f*T(d))+.25*np.sin(4*np.pi*f*T(d)))*env(d, .006, 4)
save('jervis', echo(mix(tone(784, .14), at(tone(1175, .22), .11)), tail=.15), .4)
save('jervis_alert', echo(mix(tone(988, .1), at(tone(988, .1), .14), at(tone(740, .26), .28)), tail=.12), .5)
d = 3; t = T(d); p = 2*np.pi*np.cumsum(60*(900/60)**((t/d)**1.7))/SR; save('space_shift', (np.sin(p)+.6*np.sin(1.503*p+2*np.sin(2*np.pi*3*t))+.3*filt(noise(d), 800, 5000)*(t/d)**2)*(.1+.9*(t/d)**1.6)*(.8+.2*np.sin(2*np.pi*np.cumsum(4+18*(t/d))/SR)), .7)
# ---- corpo da armadura: baixos e curtos, para nao cansar
d = .95; t = T(d); p = 2*np.pi*np.cumsum(np.interp(t, [0, .1, .5, d], [70, 150, 620, 540]))/SR # partida: turbina que sobe e um sopro que se firma
save('flight_start', echo(mix((np.sin(p)+.45*np.sin(2.01*p+.6*np.sin(.5*p))+.2*np.sign(np.sin(p*.5)))*np.interp(t, [0, .06, .45, d], [0, .6, 1, 0]), .75*filt(noise(d), 300, 3800)*np.interp(t, [0, .3, .5, d], [0, .25, 1, 0]), .9*np.sin(sweep(120, 36, .3))*env(.3, .003, 4)), ((.05, .25),), .2), .6)
d = .6; t = T(d); p = 2*np.pi*np.cumsum(np.interp(t, [0, d], [520, 80]))/SR; save('flight_stop', mix((np.sin(p)+.4*np.sin(2.01*p))*np.interp(t, [0, .03, d], [0, 1, 0]), .5*filt(noise(d), 250, 2400)*np.interp(t, [0, .05, d], [0, 1, 0])), .4)
d = 2.; t = T(d); n = filt(rng.normal(0, 1, int(SR*(d+.5))), 90, 1500); f = int(SR*.5); base = n[f:].copy(); k = np.linspace(0, 1, f); base[-f:] = base[-f:]*np.cos(k*np.pi/2)+n[:f]*np.sin(k*np.pi/2) # emenda sem estalo: o fim se funde ao que vem antes do comeco
hum = sum(np.sin(2*np.pi*q*t)*v for q, v in ((62, .9), (124, .5), (186.5, .28), (311, .16)))*(1+.12*np.sin(2*np.pi*3*t)); x = np.tanh(.9*(base/np.abs(base).max()*1.1+hum*.45)); sf.write(A/'sounds/flight_loop.ogg', (x*.6/np.abs(x).max()).astype(np.float32), SR, format='OGG', subtype='VORBIS')
for i, f in enumerate((1, 1.1)): save(f'punch_servo{i+1}', mix(.7*np.sin(sweep(260*f, 780*f, .16, -3))*env(.16, .02, 4), .35*filt(noise(.18), 700, 4200)*env(.18, .03, 6), at(.8*np.sin(sweep(140, 50, .09))*env(.09, .001, 5), .08)), .5)
# ---- metal de verdade: modos que nao sao multiplos uns dos outros, em pares quase iguais que batem entre si
r4 = np.random.default_rng(47); hiss = lambda d, lo, hi: filt(r4.normal(0, 1, int(SR*d)), lo, hi)
def clank(f, d, k=9., top=6): # chapa batendo: pancada, estalo e o resto do som morrendo do agudo para o grave
    m = sum((np.sin(2*np.pi*f*q*T(d)+r4.uniform(0, 6))+.7*np.sin(2*np.pi*f*q*1.017*T(d)))*env(d, .0006, k*(1+.55*i))/(1+.55*i) for i, q in enumerate((1, 1.47, 2.09, 2.56, 3.41, 4.18)[:top]))
    n = min(.05, d); return mix(m, 1.5*hiss(n, 350, 3200)*env(n, .0004, 7))
def motor(f0, f1, d, grit=.25, top=9, cog=7): # servo: acelera, segura e freia; harmonicos do motor, dentes da engrenagem raspando e o zumbido do comando
    t = T(d); w = np.cumsum(r4.normal(0, 1, len(t))); w = filt(w-w.mean(), 6, 60); w = w/np.abs(w).max()
    f = np.interp(t, [0, .22*d, .7*d, d], [f0, f1, f1*.94, f0*.8])*(1+.012*w); p = 2*np.pi*np.cumsum(f)/SR
    x = sum(np.sin(h*p+.7*h)/h**.75 for h in range(1, top+1))+.5*np.sin(2.74*p)+.3*np.sign(np.sin(.5*p)); teeth = .62+.38*np.sign(np.sin(p/cog))
    x = x*filt(teeth, hi=700)+grit*3*filt(r4.normal(0, 1, len(t)), 900, 3800)*(.5+.5*np.sin(p/cog))
    return filt(np.tanh(.55*x), 160, 4300)*np.interp(t, [0, .07*d, .78*d, d], [0, 1, .8, 0])
thud = lambda f0, f1, d: np.sin(sweep(f0, f1, d))*env(d, .001, 5)
# o pe toca o chao, e o servo ja leva a outra perna, como uma parafusadeira; tres passadas de tons proximos. A MK2 e a base das outras
for i, f in enumerate((1, 1.09, .92)):
    save(f'step_servo{i+1}', mix(.8*thud(125, 48, .1), .3*clank(330*f, .09, 11, 4), at(.75*motor(255*f, 510*f, .25), .025)), .55)
    save(f'step_nano{i+1}', mix(.45*thud(140, 60, .08), .15*clank(430*f, .07, 11, 4), at(.75*motor(345*f, 690*f, .21, .18), .02)), .5)
    save(f'step_steam{i+1}', at(motor(222*f, 430*f, .43, .3), .03), .6) # so o servo, mais lento: a pancada e a do pouso de heroi, tocada junto
for i, f in enumerate((1, 1.1)): save(f'punch_piston{i+1}', mix(.8*hiss(.16, 500, 3400)*np.interp(T(.16), [0, .08, .1, .16], [.1, 1, .5, 0]), at(1.1*thud(130*f, 42, .16), .085)), .6) # pistao; o metal e o do pouso
save('mk1_boot', hiss(.8, 380, 3600)*np.interp(T(.8), [0, .05, .22, .8], [0, 1, .4, 0]), .5) # so a valvula enchendo
# ---- telas e salto: aqui sim, digital
blip = lambda f, d=.07: (np.sin(2*np.pi*f*T(d)+1.3*np.sin(2*np.pi*f*2.01*T(d))*env(d, .001, 5)))*env(d, .003, 4)
def lens(up): # lente despertando: varredura em FM, tres pulsos de leitura e um acorde que se firma
    d = .5; a, b = (240, 1250) if up else (1150, 190); t = T(d); s = 2*np.pi*np.cumsum(a*(b/a)**(t/d))/SR; w = (np.sin(s+1.8*np.sin(s*.501))+.3*np.sin(s*2.003))*np.interp(t, [0, .05, .34, d], [0, 1, .5, 0])*(.72+.28*np.sin(2*np.pi*34*t))
    f = (660, 990, 1320) if up else (880, 587, 392); return echo(mix(.8*w, .22*filt(noise(d), 1500, 5200)*np.interp(t, [0, .25, d], [0, 1, 0]), *[at(.42*blip(q), .1+i*.085) for i, q in enumerate(f)], at(.38*sum(np.sin(2*np.pi*q*T(.34)) for q in ((660, 990) if up else (294, 392)))*env(.34, .02, 4), .36)), ((.06, .3), (.13, .18)), .2)
save('thermal_on', lens(True), .45); save('thermal_off', lens(False), .42)
d = 1.25; t = T(d); s = sweep(1900, 130, d, 5) # chegada do salto: o espaco se fecha num estalo grave e a energia escorre
save('shift_end', echo(mix(1.3*np.sin(sweep(150, 30, .7, 4))*env(.7, .002, 4), .8*hiss(.4, 200, 5200)*env(.4, .001, 7), .7*(np.sin(s+2.4*np.sin(s*.249))+.35*np.sin(1.503*s))*env(d, .004, 4.2), *[at(.16*blip(r4.uniform(700, 2600), .09), r4.uniform(.1, .9)) for _ in range(16)]), ((.08, .35), (.17, .22), (.31, .12)), .45), .85)
save('drone_lock', echo(mix(blip(1180, .06), at(blip(1180, .06), .08), at(blip(1770, .13), .16)), tail=.12), .4)
d = .3; t = T(d); r5 = np.random.default_rng(31) # broca: motor grave com dentes batendo na pedra
for i, f in enumerate((1, 1.06, .94)): save(f'drill{i+1}', mix((np.sign(np.sin(2*np.pi*92*f*t))*.35+.5*np.sin(2*np.pi*184*f*t+.8*np.sin(2*np.pi*31*t)))*(.7+.3*np.sign(np.sin(2*np.pi*27*f*t))), .9*filt(r5.normal(0, 1, len(t)), 500, 3600)*(.35+.65*(np.sin(2*np.pi*27*f*t) > .2)))*np.interp(t, [0, .02, .24, d], [0, 1, .9, 0]), .5)
save('sonar', echo(np.sin(2*np.pi*1040*T(1.1)+.25*np.sin(2*np.pi*7*T(1.1)))*env(1.1, .004, 5), ((.28, .4), (.56, .2), (.84, .1)), .9), .55)
save('overheat', echo(mix(tone(880, .09), at(tone(660, .13), .1)), tail=.08), .5)
# ---- especialistas: nada do jogo base
r6 = np.random.default_rng(47); N6 = lambda d: r6.normal(0, 1, int(SR*d)); ring6 = lambda fs, d, k: sum(np.sin(2*np.pi*f*T(d))*env(d, .0008, k*(1+.35*i))/(1+i*.6) for i, f in enumerate(fs))
save('vent', filt(N6(1.1), 700, 6500)*np.interp(T(1.1), [0, .03, .35, 1.1], [0, 1, .5, 0]), .6)
save('seismic', echo(mix(1.4*np.sin(sweep(120, 26, .9, 5))*env(.9, .003, 4), .4*filt(N6(.3), 80, 900)*env(.3, .001, 8), at(.5*np.sin(sweep(420, 150, .7, 2))*env(.7, .05, 5), .16)), ((.22, .35), (.44, .2)), .6), .85)
save('lamp', mix(ring6((2100, 3300), .09, 8), .5*filt(N6(.03), 1500)*env(.03, .0005, 6), at(.35*np.sin(sweep(300, 900, .16, -1))*env(.16, .02, 5), .02)), .4)
save('tick', mix(ring6((1650, 2475), .07, 7), .3*filt(N6(.02), 2500)*env(.02, .0005, 6)), .35)
save('air_low', mix(tone(620, .16), at(tone(620, .16), .24), at(tone(465, .34), .48)), .5)
save('harpoon_fire', echo(mix(.9*filt(N6(.3), 300, 5200)*np.interp(T(.3), [0, .01, .08, .3], [0, 1, .35, 0]), np.sin(sweep(900, 140, .22, 5))*env(.22, .001, 6), at(.25*filt(N6(.4), 1800, 5000)*(.5+.5*np.sin(2*np.pi*46*T(.4)))*env(.4, .02, 4), .08)), tail=.12), .65)
save('harpoon_hit', echo(mix(np.sin(sweep(260, 70, .16, 4))*env(.16, .001, 6), .7*ring6((740, 1310, 2290), .3, 8), .5*filt(N6(.05), 900, 6000)*env(.05, .0005, 6)), tail=.15), .7)
save('zip_fire', echo(mix(1.1*np.sin(sweep(320, 55, .2, 5))*env(.2, .001, 5), .7*filt(N6(.12), 500, 6000)*env(.12, .0005, 7), at(.4*filt(N6(.7), 1500, 6000)*(.55+.45*np.sign(np.sin(2*np.pi*np.cumsum(np.interp(T(.7), [0, .7], [95, 40]))/SR)))*np.interp(T(.7), [0, .05, .7], [0, 1, 0]), .07)), tail=.15), .75)
save('zip_hook', echo(mix(.9*ring6((520, 1180, 1930, 3050), .5, 9), np.sin(sweep(190, 60, .12))*env(.12, .001, 5)), tail=.25), .7)
save('zip_grab', mix(ring6((880, 1420), .14, 8), .6*np.sin(sweep(240, 110, .1))*env(.1, .001, 5), .3*filt(N6(.06), 1200, 6000)*env(.06, .001, 6)), .5)
d = 1.; t = T(d); f = int(SR*.25); n6 = filt(N6(d+.25), 1400, 5200); k = np.linspace(0, 1, f); b6 = n6[f:].copy(); b6[-f:] = b6[-f:]*np.cos(k*np.pi/2)+n6[:f]*np.sin(k*np.pi/2); x = b6*(.6+.4*np.sin(2*np.pi*38*t))*.5+.35*np.sin(2*np.pi*310*t+1.2*np.sin(2*np.pi*38*t))+.18*np.sin(2*np.pi*620*t); sf.write(A/'sounds/zip_slide.ogg', (.5*x/np.abs(x).max()).astype(np.float32), SR, format='OGG', subtype='VORBIS') # roldana: volta inteira em 1 s, emenda sem estalo
save('zip_break', echo(mix(.9*np.sin(sweep(700, 90, .3, 5))*env(.3, .001, 5), .6*ring6((610, 1490, 2720), .35, 10), .5*filt(N6(.2), 900, 7000)*env(.2, .001, 7)), tail=.2), .65)
def rotor(base, d, det=(1, 1.03, .97, 1.055)): # quatro helices pequenas, quase afinadas: e o batimento delas que soa como drone
    t = T(d); return sum(np.sin(2*np.pi*round(base*q)*t)+.55*np.sin(4*np.pi*round(base*q)*t+.7)+.32*np.sin(6*np.pi*round(base*q)*t+1.9)+.16*np.sin(10*np.pi*round(base*q)*t) for q in det)
d = 1.; t = T(d); n7 = filt(N6(d+.25), 2200, 7500); w7 = n7[f:].copy(); w7[-f:] = w7[-f:]*np.cos(k*np.pi/2)+n7[:f]*np.sin(k*np.pi/2); x = rotor(236, d)*(.85+.15*np.sin(2*np.pi*11*t))+.55*w7*(.7+.3*np.sin(2*np.pi*59*t)); sf.write(A/'sounds/bee_loop.ogg', (.6*x/np.abs(x).max()).astype(np.float32), SR, format='OGG', subtype='VORBIS')
def spin(a, b, d): p = 2*np.pi*np.cumsum(np.interp(T(d), [0, d], [a, b]))/SR; return sum(np.sin(p*q)+.5*np.sin(2*p*q+.7)+.3*np.sin(3*p*q) for q in (1, 1.03, .97))
save('bee_out', mix(spin(60, 300, .7)*np.interp(T(.7), [0, .1, .55, .7], [0, .7, 1, 0]), .5*filt(N6(.7), 1500, 6000)*np.interp(T(.7), [0, .3, .7], [0, .5, 0]), *[at(.7*ring6((1200+140*i, 2100), .06, 7), .05+i*.09) for i in range(4)]), .6)
save('bee_in', mix(spin(280, 50, .6)*np.interp(T(.6), [0, .05, .4, .6], [0, 1, .6, 0]), *[at(.8*ring6((900-90*i, 1700), .07, 7), .2+i*.09) for i in range(4)]), .55)
for i, q in enumerate((1, 1.09, .93)): save(f'bee_drop{i+1}', mix(ring6((1050*q, 1760*q), .06, 7), at(.9*np.sin(sweep(230*q, 85, .09))*env(.09, .001, 5), .025), at(.3*filt(N6(.05), 1200, 5000)*env(.05, .001, 6), .025)), .5)
for i, q in enumerate((1, 1.1)): save(f'bee_take{i+1}', mix(np.sin(sweep(180*q, 620*q, .12, -1))*env(.12, .004, 4), .4*filt(N6(.08), 1500, 6000)*env(.08, .002, 5)), .45)
save('hive_copy', echo(mix(*[at(tone(f, .09), i*.055) for i, f in enumerate((660, 880, 1100, 1320))], .25*np.sin(sweep(300, 1500, .34, -1))*env(.34, .1, 3)), tail=.12), .4)
for k in ('steam', 'servo', 'nano'): # os mesmos passos ouvidos debaixo d'agua: so os graves, com um borbulho no fim
    for i in range(3):
        x, _ = sf.read(A/f'sounds/step_{k}{i+1}.ogg'); x = np.concatenate([x, np.zeros(int(SR*.22))]); d = len(x)/SR; g = filt(N6(d), 120, 420)*np.interp(T(d)[:len(x)], [0, .06, .16, d], [0, 0, .5, 0])[:len(N6(d))]
        n = min(len(x), len(g)); gl = sum(np.sin(2*np.pi*np.cumsum(np.full(n, f0)+np.linspace(0, 160, n))/SR)*np.interp(np.arange(n)/SR, [0, t0, t0+.012, t0+.07], [0, 0, 1, 0]) for f0, t0 in ((300+30*i, .09), (380, .14), (460-20*i, .19))); save(f'step_{k}_wet{i+1}', echo(filt(x[:n], 45, 430)*2.4+.12*g[:n]+.05*gl, ((.05, .3), (.09, .18)), .12), .6)
def chug(d=.42): # vapor saindo do cilindro: um sopro curto e abafado sobre a batida grave do volante
    r = np.random.default_rng(77); n = lambda: r.normal(0, 1, int(SR*d)); t = T(d)
    return mix(1.1*filt(n(), 260, 1500)*np.interp(t, [0, .018, .09, d], [0, 1, .42, 0])**1.3, .35*filt(n(), 1500, 4200)*np.interp(t, [0, .012, .07, d], [0, 1, .18, 0]), .9*np.sin(sweep(92, 44, .2, 4))*env(.2, .004, 5), at(.16*(np.sin(2*np.pi*430*T(.09))+.6*np.sin(2*np.pi*705*T(.09)))*env(.09, .001, 7), .19))
d = 2.2; t = T(d); r8 = np.random.default_rng(78).normal(0, 1, int(SR*d)); wob = 1+.12*np.sin(2*np.pi*3.1*t) # zumbido macio dos geradores sem vapor: entra e sai devagar para emendar no proximo
save('generator_hum', (sum(v*np.sin(2*np.pi*f*t+p) for f, v, p in ((98, 1, 0), (98.7, .7, 1), (196, .5, .4), (294.6, .22, 2), (588, .07, 1)))*wob+.3*filt(r8, 200, 700)*(.6+.4*np.sin(2*np.pi*7*t)))*np.interp(t, [0, .45, 1.75, 2.2], [0, 1, 1, 0]), .5)
save('generator_chug', filt(chug(), 40, 3600), .6)
groups = dict(generator_chug=0, generator_hum=0, step_steam_wet=3, step_servo_wet=3, step_nano_wet=3, vent=0, seismic=0, lamp=0, tick=0, air_low=0, harpoon_fire=0, harpoon_hit=0, zip_fire=0, zip_hook=0, zip_grab=0, zip_slide=0, zip_break=0, bee_loop=0, bee_out=0, bee_in=0, bee_drop=3, bee_take=2, hive_copy=0, drill=3, sonar=0, overheat=0, punch_piston=2, mk1_boot=0, thermal_on=0, thermal_off=0, shift_end=0, drone_lock=0, flight_start=0, flight_stop=0, flight_loop=0, step_steam=3, step_servo=3, step_nano=3, punch_servo=2, nano=0, jervis=0, jervis_alert=0, space_shift=0, laser_ion=3, laser_plasma=3, beam_charge=0, beam_ready=0, beam_fire=0, shield_up=0, shield_down=0, shield_hit=2, shield_break=0, lock=3, servo=0, hatch=0)
(A/'sounds.json').write_text(json.dumps({k: dict(subtitle='subtitles.exoarmors.'+k, sounds=[f'exoarmors:{k}{i+1}' for i in range(n)] if n else ['exoarmors:'+k]) for k, n in groups.items()}, indent=1))
