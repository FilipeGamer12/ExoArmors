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
groups = dict(laser_ion=3, laser_plasma=3, beam_charge=0, beam_ready=0, beam_fire=0, shield_up=0, shield_down=0, shield_hit=2, shield_break=0, lock=3, servo=0, hatch=0)
(A/'sounds.json').write_text(json.dumps({k: dict(subtitle='subtitles.exoarmors.'+k, sounds=[f'exoarmors:{k}{i+1}' for i in range(n)] if n else ['exoarmors:'+k]) for k, n in groups.items()}, indent=1))
