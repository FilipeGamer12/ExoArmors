"""Texturas da interface da MK1 (latao, esmalte e valvulas nixie, desenhadas em 4x) e a rachadura do pouso."""
import math, random, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
R = Path(__file__).parent.parent/'src/main/resources/assets/exoarmors/textures'
K = 4  # pixels da textura por pixel de tela
SS = 4 # suavizacao
BRASS, IRON, CREAM, INK, AMBER = (178, 136, 66), (62, 56, 50), (234, 218, 178), (52, 36, 24), (255, 150, 50)
def new(w, h): return Image.new('RGBA', (int(w*K*SS), int(h*K*SS)))
def down(im): return im.resize((im.width//SS, im.height//SS), Image.LANCZOS)
def u(*v): return [q*K*SS for q in v]
def shade(im, seed, noise=5):
    a = np.asarray(im).astype(float).copy(); n = np.random.default_rng(seed).normal(0, noise, (a.shape[0]//SS+1, a.shape[1]//SS+1)).repeat(SS, 0).repeat(SS, 1)[:a.shape[0], :a.shape[1]]
    a[..., :3] += n[..., None]; return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
def metal(w, h, rgb, r=3, seed=1, shine=.22):
    """Chapa arredondada com luz de cima e escovado horizontal."""
    im = new(w, h); d = ImageDraw.Draw(im); d.rounded_rectangle([0, 0, im.width-1, im.height-1], u(r)[0], fill=(*rgb, 255))
    a = np.asarray(im).astype(float).copy(); y = np.linspace(shine, -shine, im.height)[:, None, None]; a[..., :3] *= 1+y
    a[..., :3] += np.repeat(np.random.default_rng(seed).normal(0, 4, (im.height//6+1, 1, 1)), 6, 0)[:im.height]; return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
def rivet(d, x, y, r=1.1, c=BRASS):
    d.ellipse(u(x-r-.2, y-r, x+r+.2, y+r+.5), fill=(20, 16, 12, 170)); d.ellipse(u(x-r, y-r, x+r, y+r), fill=(*c, 255)); d.ellipse(u(x-r*.6, y-r*.7, x+r*.15, y), fill=(*[min(255, v+70) for v in c], 255))
def plate():
    """Chapa de ferro com moldura de latao e rebites nos cantos (48x48, bordas de 8)."""
    im = metal(48, 48, BRASS, 4, 2); d = ImageDraw.Draw(im); d.rounded_rectangle(u(.5, .5, 47.5, 47.5), u(4)[0], outline=(94, 66, 28, 255), width=int(u(.5)[0]))
    im.alpha_composite(metal(44, 44, IRON, 2.6, 3, .12), tuple(int(v) for v in u(2, 2))); d = ImageDraw.Draw(im); d.rounded_rectangle(u(2, 2, 46, 46), u(2.6)[0], outline=(26, 22, 18, 255), width=int(u(.6)[0]))
    for x in (5, 43):
        for y in (5, 43): rivet(d, x, y)
    return shade(im, 4)
def board():
    """Fundo das telas: moldura larga de latao, cantoneiras e nogueira escura (64x64, bordas de 16)."""
    im = metal(64, 64, BRASS, 5, 5); d = ImageDraw.Draw(im); d.rounded_rectangle(u(.4, .4, 63.6, 63.6), u(5)[0], outline=(84, 58, 24, 255), width=int(u(.7)[0]))
    wood = metal(56, 56, (58, 37, 24), 2, 6, .06); im.alpha_composite(wood, tuple(int(v) for v in u(4, 4))); d = ImageDraw.Draw(im); d.rectangle(u(4, 4, 60, 60), outline=(24, 14, 8, 255), width=int(u(.8)[0])); d.rectangle(u(5.6, 5.6, 58.4, 58.4), outline=(122, 88, 42, 255), width=int(u(.4)[0]))
    for sx in (0, 1):
        for sy in (0, 1): # cantoneira com dois rebites
            m = lambda x, y: (64-x if sx else x, 64-y if sy else y); p = [m(0, 3), m(3, 0), m(15, 0), m(15, 4), m(4, 15), m(0, 15)]; q = [v*K*SS for t in p for v in t]
            d.polygon(q, fill=(150, 110, 50, 255), outline=(74, 50, 20, 255)); rivet(d, *m(4.2, 4.2), 1.5, (196, 156, 84)); rivet(d, *m(11, 2.4), .9, (196, 156, 84)); rivet(d, *m(2.4, 11), .9, (196, 156, 84))
    return shade(im, 7, 4)
def well():
    """Rebaixo esmaltado escuro para listas e botoes (24x24, bordas de 4)."""
    im = metal(24, 24, (96, 70, 36), 2, 8); im.alpha_composite(metal(22, 22, (36, 25, 17), 1.4, 9, -.18), tuple(int(v) for v in u(1, 1))); return shade(im, 10, 3)
def button(rgb, seed):
    im = metal(24, 16, (84, 58, 26), 3, seed); im.alpha_composite(metal(22, 14, rgb, 2.4, seed+1, .28), tuple(int(v) for v in u(1, 1))); return shade(im, seed+2, 4)
def paper():
    """Cartao datilografado, gasto nas pontas (48x48, bordas de 6)."""
    im = metal(48, 48, CREAM, 1.5, 11, .04); d = ImageDraw.Draw(im); d.rectangle(u(2.5, 2.5, 45.5, 45.5), outline=(150, 122, 80, 255), width=int(u(.35)[0])); return shade(im, 12, 6)
def gauge(n=44):
    """Manometro: aro de latao, mostrador creme, faixa vermelha no fim da carga."""
    im = new(n, n); d = ImageDraw.Draw(im); c = n/2
    for r, col in ((c-.2, (72, 50, 22)), (c-.8, BRASS), (c-2, (222, 184, 108)), (c-2.8, (120, 88, 40)), (c-3.6, (40, 30, 20)), (c-4.2, CREAM)): d.ellipse(u(c-r, c-r, c+r, c+r), fill=(*col, 255))
    r = c-6.2; box = u(c-r, c-r, c+r, c+r); a0 = 135; d.arc(box, a0, a0+270*.15, fill=(186, 40, 26, 255), width=int(u(1.7)[0])); d.arc(box, a0+270*.15, a0+270*.3, fill=(214, 140, 40, 255), width=int(u(1.7)[0]))
    for i in range(31):
        an = math.radians(a0+i*9); big = i % 5 == 0; r0, r1 = c-(9.6 if big else 8), c-5.3; d.line(u(c+r0*math.cos(an), c+r0*math.sin(an), c+r1*math.cos(an), c+r1*math.sin(an)), fill=(*INK, 255), width=int(u(.75 if big else .35)[0]))
    for s in range(4): rivet(d, c+(c-1.7)*math.cos(math.radians(45+90*s)), c+(c-1.7)*math.sin(math.radians(45+90*s)), .8, (222, 184, 108))
    g = new(n, n); ImageDraw.Draw(g).pieslice(u(c-(c-4.4), c-(c-4.4), c+(c-4.4), c+(c-4.4)), 190, 290, fill=(255, 255, 255, 34)); im.alpha_composite(g.filter(ImageFilter.GaussianBlur(u(1)[0]))) # reflexo do vidro
    return shade(im, 13, 3)
def needle():
    """Ponteiro de 6x20; o eixo fica em (3, 16)."""
    im = new(6, 20); d = ImageDraw.Draw(im); d.polygon(u(3, .5, 3.9, 14, 4.3, 19.5, 1.7, 19.5, 2.1, 14), fill=(40, 26, 18, 255)); d.polygon(u(3, .5, 3.45, 7, 2.55, 7), fill=(186, 40, 26, 255)); d.ellipse(u(.9, 13.9, 5.1, 18.1), fill=(84, 58, 26, 255)); d.ellipse(u(1.5, 14.4, 4.5, 17.4), fill=(206, 166, 92, 255)); return im
def bulb(rgb):
    """Lampada piloto de 12x12 com brilho em volta; rgb nulo = apagada."""
    im = new(12, 12)
    if rgb: g = new(12, 12); ImageDraw.Draw(g).ellipse(u(1, 1, 11, 11), fill=(*rgb, 150)); im.alpha_composite(g.filter(ImageFilter.GaussianBlur(u(1.4)[0])))
    d = ImageDraw.Draw(im); d.ellipse(u(2.6, 2.6, 9.4, 9.4), fill=(84, 58, 26, 255)); d.ellipse(u(3, 2.9, 9, 8.9), fill=(*BRASS, 255)); d.ellipse(u(3.8, 3.8, 8.2, 8.2), fill=(*(rgb or (70, 58, 46)), 255)); d.ellipse(u(4.5, 4.3, 6.3, 5.9), fill=(255, 255, 255, 190 if rgb else 60)); return im
SEG = {0: [('e', 1.6, 1.4, 6.4, 10.6)], 1: [('l', 4, 1.4, 4, 10.6), ('l', 4, 1.4, 2.6, 3)], 2: [('a', 1.7, 1.4, 6.3, 6, 180, 385), ('l', 6, 5, 1.8, 10.6), ('l', 1.8, 10.6, 6.4, 10.6)], 3: [('l', 1.8, 1.4, 6.2, 1.4), ('l', 6.2, 1.4, 3.8, 5), ('a', 1.6, 5, 6.4, 10.6, 270, 510)],
 4: [('l', 5.2, 10.6, 5.2, 1.4), ('l', 5.2, 1.4, 1.5, 7.8), ('l', 1.5, 7.8, 6.6, 7.8)], 5: [('l', 6, 1.4, 2.2, 1.4), ('l', 2.2, 1.4, 2, 5.4), ('a', 1.4, 4.6, 6.4, 10.6, 230, 510)], 6: [('e', 1.6, 5, 6.4, 10.6), ('l', 5, 1.4, 1.9, 6.6)], 7: [('l', 1.6, 1.4, 6.4, 1.4), ('l', 6.4, 1.4, 3.2, 10.6)],
 8: [('e', 2, 1.4, 6, 5.6), ('e', 1.6, 5.6, 6.4, 10.6)], 9: [('e', 1.6, 1.4, 6.4, 7), ('l', 6.1, 5.4, 3, 10.6)]}
def nixie(n):
    """Valvula de 10x16 com o algarismo aceso; n nulo = apagada."""
    im = new(10, 16); d = ImageDraw.Draw(im); d.rounded_rectangle(u(.6, .4, 9.4, 14.2), u(3.4)[0], fill=(22, 14, 10, 235), outline=(120, 96, 66, 255), width=int(u(.35)[0])); d.rectangle(u(1.2, 13, 8.8, 15.8), fill=(*BRASS, 255)); d.rectangle(u(1.2, 15, 8.8, 15.8), fill=(110, 80, 36, 255))
    for x in range(2, 9): d.line(u(x, 1.6, x, 12.6), fill=(70, 48, 34, 90), width=int(u(.15)[0]))
    if n is not None:
        t = new(10, 16); q = ImageDraw.Draw(t)
        def draw(col, w):
            for s in SEG[n]:
                b = u(*[v+1 for v in s[1:5]])
                if s[0] == 'e': q.ellipse(b, outline=col, width=int(u(w)[0]))
                elif s[0] == 'a': q.arc(b, s[5], s[6], fill=col, width=int(u(w)[0]))
                else: q.line(b, fill=col, width=int(u(w)[0]))
        draw((255, 110, 30, 255), 1.5); im.alpha_composite(t.filter(ImageFilter.GaussianBlur(u(.9)[0]))); im.alpha_composite(t.filter(ImageFilter.GaussianBlur(u(.5)[0]))); t.paste((0, 0, 0, 0), (0, 0, t.width, t.height)); draw((255, 214, 150, 255), .75); im.alpha_composite(t)
    ImageDraw.Draw(im).line(u(2.4, 3, 2.4, 10), fill=(255, 255, 255, 60), width=int(u(.5)[0])); return im
def key():
    """Tecla de maquina de escrever, 14x14."""
    im = new(14, 14); d = ImageDraw.Draw(im); d.ellipse(u(.6, .9, 13.4, 13.9), fill=(16, 12, 10, 160))
    for r, c in ((6.2, (92, 66, 30)), (5.9, (208, 168, 94)), (4.9, (40, 30, 22)), (4.6, CREAM)): d.ellipse(u(7-r, 6.9-r, 7+r, 6.9+r), fill=(*c, 255))
    return shade(im, 14, 3)
def enamel():
    """Placa esmaltada de aviso (48x16, bordas de 5)."""
    im = metal(48, 16, (226, 208, 168), 3, 15, .08); im.alpha_composite(metal(46, 14, (150, 30, 20), 2.2, 16, .14), tuple(int(v) for v in u(1, 1))); return shade(im, 17, 4)
def dial(n=28):
    """Mostrador liso para icones."""
    im = new(n, n); d = ImageDraw.Draw(im); c = n/2
    for r, col in ((c-.2, (72, 50, 22)), (c-.7, BRASS), (c-1.5, (222, 184, 108)), (c-2.2, (60, 42, 24)), (c-2.7, CREAM)): d.ellipse(u(c-r, c-r, c+r, c+r), fill=(*col, 255))
    for i in range(12): an = math.radians(i*30); d.line(u(c+(c-4.4)*math.cos(an), c+(c-4.4)*math.sin(an), c+(c-3.1)*math.cos(an), c+(c-3.1)*math.sin(an)), fill=(*INK, 255), width=int(u(.4)[0]))
    return shade(im, 18, 3)
AT = dict(plate=(0, 0, plate), board=(50, 0, board), paper=(116, 0, paper), gauge=(166, 0, gauge), dial=(212, 0, dial), well=(212, 30, well), key=(166, 46, key), needle=(182, 46, needle), enamel=(116, 50, enamel), button=(0, 50, lambda: button((150, 108, 48), 20)), hot=(26, 50, lambda: button((206, 156, 74), 24)))
def crack(n=256):
    """Rachaduras radiais com cratera rasa; o desenho cabe num circulo de raio 0,35."""
    s = 4; im = Image.new('RGBA', (n*s, n*s)); d = ImageDraw.Draw(im); rng = random.Random(9); c = n*s/2; M = n*s*.345
    dust = Image.new('RGBA', im.size); q = ImageDraw.Draw(dust); q.ellipse([c-M*.5, c-M*.5, c+M*.5, c+M*.5], fill=(18, 14, 10, 150)); im.alpha_composite(dust.filter(ImageFilter.GaussianBlur(M*.16)))
    def branch(x, y, an, left, w):
        while left > 0 and w > .6:
            st = min(left, M*rng.uniform(.05, .1)); nx, ny = x+st*math.cos(an), y+st*math.sin(an); d.line([x, y, nx, ny], fill=(14, 11, 9, 235), width=max(1, int(w))); d.line([x+w*.5, y+w*.5, nx+w*.5, ny+w*.5], fill=(150, 140, 126, 70), width=max(1, int(w*.35)))
            x, y, left, w = nx, ny, left-st, w*.88; an += rng.uniform(-.42, .42)
            if rng.random() < .24: branch(x, y, an+rng.choice((-1, 1))*rng.uniform(.5, 1), left*.55, w*.7)
    for i in range(11): branch(c+M*.06*math.cos(i*.571), c+M*.06*math.sin(i*.571), i*.571+rng.uniform(-.18, .18), M*rng.uniform(.6, .98), M*.05)
    for r in (.24, .43):
        for i in range(18):
            if rng.random() < .62: a = i*20+rng.uniform(-5, 5); rr = M*r*rng.uniform(.94, 1.06); d.arc([c-rr, c-rr, c+rr, c+rr], a, a+rng.uniform(10, 20), fill=(14, 11, 9, 210), width=int(M*.016))
    return im.resize((n, n), Image.LANCZOS)
if __name__ == '__main__':
    W, H = 256, 128; im = Image.new('RGBA', (W*K, H*K))
    for x, y, f in AT.values(): im.alpha_composite(down(f()), (x*K, y*K))
    for i, c in enumerate((None, (120, 220, 110), (255, 170, 50), (240, 60, 40))): im.alpha_composite(down(bulb(c)), ((i*14)*K, 68*K))
    for i in range(11): im.alpha_composite(down(nixie(i if i < 10 else None)), (i*12*K, 84*K))
    (R/'gui').mkdir(exist_ok=True); im.save(R/'gui/steam.png'); (R/'gui/steam.png.mcmeta').write_text('{"texture": {"blur": true}}')
    (R/'fx').mkdir(exist_ok=True); crack().save(R/'fx/crack.png'); (R/'fx/crack.png.mcmeta').write_text('{"texture": {"blur": true}}')
    if len(sys.argv) > 1: b = Image.new('RGBA', (W*K+300, H*K), (70, 100, 60, 255)); b.alpha_composite(im); b.alpha_composite(crack(), (W*K+20, 100)); b.convert('RGB').save(Path(sys.argv[1])/'steam.png')
