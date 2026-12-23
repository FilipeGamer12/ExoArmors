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
groups = dict(punch_piston=2, mk1_boot=0, thermal_on=0, thermal_off=0, shift_end=0, drone_lock=0, flight_start=0, flight_stop=0, flight_loop=0, step_steam=3, step_servo=3, step_nano=3, punch_servo=2, nano=0, jervis=0, jervis_alert=0, space_shift=0, laser_ion=3, laser_plasma=3, beam_charge=0, beam_ready=0, beam_fire=0, shield_up=0, shield_down=0, shield_hit=2, shield_break=0, lock=3, servo=0, hatch=0)
(A/'sounds.json').write_text(json.dumps({k: dict(subtitle='subtitles.exoarmors.'+k, sounds=[f'exoarmors:{k}{i+1}' for i in range(n)] if n else ['exoarmors:'+k]) for k, n in groups.items()}, indent=1))
