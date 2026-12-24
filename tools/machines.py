"""Modelos da 1.2: rack de servidor do Jervis e estacao de fabricacao (capsula 3x3x4). y cresce para baixo; o chao e y = 0 e a frente e -z."""
import sys
from pathlib import Path
from PIL import Image
from exomodel import Model, Mat
GO, TE, MI, AM = (255, 206, 116), (84, 232, 255), (70, 255, 200), (255, 158, 60)
B, SH, SV = 'bolts', ('seam', .5), ('seam', .5, True)

def server():
    m = Model('server', dict(case=Mat((34, 37, 45), 2, 14), rail=Mat((64, 70, 82), 2, 20), unit=Mat((48, 53, 64), 2, 16), dark=Mat((15, 17, 22), 2, 6), steel=Mat((150, 158, 170), 3, 24), glass=Mat((40, 58, 70), 1, 6),
        lamp=Mat(GO, glow=GO), cool=Mat(TE, glow=TE), screen=Mat((8, 13, 16), 1, 3), copper=Mat((176, 102, 64), 4, 20)), roots={r: (0, 0, 0) for r in ('body', 'door', 'tag')})
    p = m['body']
    p.box(-7.6, -1.6, -7, 15.2, 1.6, 14.6, 'case', north='vents').box(-7.6, -32, -7, 15.2, 2, 14.6, 'case', top='vents').box(-7.6, -30, 6.8, 15.2, 28.4, .8, 'case', south=['vents'])
    for s in (-1, 1):
        x = -7.6 if s < 0 else 6.8; p.box(x, -30, -7, .8, 28.4, 13.8, 'case', west=[SV, 'vents'], east=[SV, 'vents'])
        p.box(s*6.3-.5, -30, -6.2, 1, 28.4, 1, 'rail', north=B); p.box(s*6.3-.5, -30, 5, 1, 28.4, 1, 'rail')
    U = [(0, 'leds'), (1, 'leds'), (2, 'screen'), (4, 'leds'), (5, 'fan'), (6, 'leds'), (7, 'fan')]
    for i, k in U: # unidades, de cima para baixo, com 3,4 de altura cada
        y = -29.6+i*3.5; h = 6.7 if k == 'screen' else 3.1; p.box(-5.7, y, -5.8, 11.4, h, 10.6, 'unit', north=B if k != 'leds' else ['bolts', 'vents'])
        if k == 'screen': p.box(-4.6, y+.8, -6.05, 9.2, h-1.6, .4, 'screen').box(-4.9, y+.45, -5.95, 9.8, .3, .3, 'steel').box(-4.9, y+h-.75, -5.95, 9.8, .3, .3, 'steel')
        if k == 'fan':
            for x in (-3.4, 0, 3.4): p.box(x-1.2, y+.4, -6, 2.4, 2.3, .4, 'dark', north=('hex', (70, 80, 96), .6))
        for s in (-1, 1): p.box(s*5.1-.25, y+.6, -6.5, .5, min(h, 3.1)-1.2, .9, 'steel') # puxadores
    for i, x in enumerate((-2.6, -1.2, .8, 2.4)): p.box(x, -28, 4.8, .5, 25, .6, 'copper' if i % 2 else 'dark') # cabos atras
    p.box(-6.2, -30.1, -6.6, 12.4, .3, .4, 'lamp')
    d = m['door'] # a dobradica fica em x = -7,4; o renderizador gira em volta dela
    d.box(-.2, -30, -.5, 1.1, 28.4, .8, 'rail', north=B).box(13.9, -30, -.5, 1.1, 28.4, .8, 'rail', north=B).box(.9, -30, -.5, 13, 1.1, .8, 'rail').box(.9, -2.7, -.5, 13, 1.1, .8, 'rail').box(.9, -16.4, -.4, 13, .7, .6, 'rail')
    d.box(13.2, -17.6, -1.1, .7, 3.2, .7, 'steel').box(14.1, -20, -.7, .5, 1.2, .3, 'lamp')
    m['tag'].box(.9, -28.9, -.1, 13, 26.2, .15, 'glass') # vidro da porta, desenhado translucido
    return m

def fab(k):
    """k = 1: aco e ambar; k = 2: vidro negro, prata e menta, com um segundo anel e bracos mais finos."""
    L = AM if k == 1 else MI; two = k == 2
    m = Model(f'fab{k}', dict(deck=Mat((58, 63, 73) if not two else (32, 37, 48), 3, 16), plate=Mat((88, 95, 108) if not two else (52, 59, 74), 3, 20), trim=Mat((178, 108, 60) if not two else (176, 185, 198), 3, 24), dark=Mat((24, 27, 33), 2, 8), pad=Mat((18, 21, 27), 1, 4),
        steel=Mat((150, 158, 170), 3, 24), lamp=Mat(L, glow=L), weld=Mat((230, 250, 255), glow=(230, 250, 255)), glass=Mat((120, 170, 190) if not two else (90, 200, 180), 1, 4)), roots={r: (0, 0, 0) for r in ('body', 'glass', 'arm', 'console')})
    p = m['body']; HX = ('hex', (92, 104, 122), .4)
    def octo(y, h, r, mat, c, **f): # octogono em tres caixas: r de meia largura, c de chanfro
        p.box(-r, y, -(r-c), 2*r, h, 2*(r-c), mat, **f); p.box(-(r-c), y+.03, -r, 2*(r-c), h-.06, c, mat, **f); p.box(-(r-c), y+.03, r-c, 2*(r-c), h-.06, c, mat, **f)
        for sx in (-1, 1):
            for sz in (-1, 1): p.box(sx*(r-c/2)-c/4 if sx > 0 else -(r-c/2)-c/4, y+.05, sz*(r-c/2)-c/4 if sz > 0 else -(r-c/2)-c/4, c/2, h-.1, c/2, mat)
    octo(-3, 3, 23.8, 'dark', 9); octo(-8, 5, 22.6, 'deck', 9, top=HX, north='vents', south='vents', west='vents', east='vents'); octo(-8.8, .8, 20.6, 'plate', 8, top=HX)
    p.box(-11, -9.4, -11, 22, .7, 22, 'plate', top=B).box(-9, -9.7, -9, 18, .5, 18, 'pad', top=('hex', L, .3)) # plataforma
    for s in (-1, 1): p.box(-9.6, -9.8, s*9.4-.2, 19.2, .5, .4, 'lamp').box(s*9.4-.2, -9.8, -9.2, .4, .5, 18.4, 'lamp')
    octo(-64, 3, 21.5, 'dark', 9); octo(-61, 6, 23.2, 'deck', 9, north='vents', south='vents', west='vents', east='vents'); octo(-55, 1, 20.6, 'trim', 8)
    for sx in (-1, 1):
        for sz in (-1, 1): # colunas nos cantos
            x, z = sx*17.4, sz*17.4; p.box(x-1.5, -55, z-1.5, 3, 47, 3, 'plate', north=SV, south=SV, west=SV, east=SV); p.box(x-.35, -52, z-1.75 if sz < 0 else z+1.35, .7, 41, .4, 'lamp')
            if two: p.box(x-2, -34, z-2, 4, 3, 4, 'trim')
    p.box(-14, -54.4, -2, 28, .8, 4, 'steel').box(-2, -54.3, -14, 4, .7, 28, 'steel').box(-4, -54.6, -4, 8, 1.6, 8, 'plate').box(-3.2, -53, -3.2, 6.4, .8, 6.4, 'trim').box(-2.6, -52.3, -2.6, 5.2, .4, 5.2, 'lamp') # trilhos do teto e emissor do feixe
    for s in (-1, 1): p.box(-10, -62.4, s*23.3-.15, 20, .8, .4, 'lamp').box(s*23.3-.15, -62.4, -10, .4, .8, 20, 'lamp')
    g = m['glass'] # paineis entre as colunas
    for s in (-1, 1): g.box(-15.8, -54, s*19-.2, 31.6, 45, .4, 'glass').box(s*19-.2, -54, -15.8, .4, 45, 31.6, 'glass')
    a = m['arm']; w = 1.1 if two else 1.5
    a.box(-2.4, 0, -2.4, 4.8, 2.4, 4.8, 'plate', north=B, south=B).box(-1.7, 2.4, -1.7, 3.4, 1.6, 3.4, 'trim')
    def seg(p, n, y, l, k, col): # articulacao e haste
        q = p.child(n, (0, y, 0)); q.box(-k, -k, -k, 2*k, 2*k, 2*k, 'dark', west=HX, east=HX).box(-k*.72, k*.8, -k*.78, k*1.44, l-k*1.6, k*1.56, col, north=SV, south=SV); return q
    u = seg(a, 'upper', 4, 12, w+.35, 'trim'); u.box(-w*.75-.1, 3, -.3, w*1.5+.2, 6, .6, 'lamp')
    f = seg(u, 'mid', 12, 12, w+.15, 'steel'); f.box(-w*.95, 5, -w*.95, w*1.9, 2, w*1.9, 'trim')
    t = seg(f, 'tip', 12, 4.6, w, 'steel'); t.box(-.8, 3.6, -.8, 1.6, 1, 1.6, 'plate').box(-.25, 4.6, -.25, .5, 1.4, .5, 'weld')
    c = m['console']; c.box(-5, -15, -23.6, 10, 7, 1.6, 'plate', north=B).box(-4.2, -14.3, -23.9, 8.4, 4.4, .4, 'pad').box(-4.2, -9.4, -23.85, 8.4, .5, .4, 'lamp')
    return m

if __name__ == '__main__':
    root = Path(__file__).parent.parent; res = root/'src/main/resources/assets/exoarmors'; prev = Path(sys.argv[1]); im = Image.new('RGBA', (1500, 760), (92, 104, 118, 255))
    s, f1, f2 = server(), fab(1), fab(2)
    def slim(n): # 256 cores bastam para metal e poupam mais da metade do arquivo
        f = res/f'textures/suit/{n}.png'; i = Image.open(f).convert('RGBA'); i.quantize(256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(f, optimize=True)
    for m in (s, f1, f2): m.export(res); slim(m.name); slim(m.name+'_glow'); print(m.name, 'atlas', m.size, 'coincidentes', len(m.fights()))
    im.alpha_composite(s.render(360, 30, -15, only=['body']), (0, 0)); im.alpha_composite(s.render(360, 30, -15, only=['door']), (0, 380))
    for i, f in enumerate((f1, f2)):
        im.alpha_composite(f.render(560, 30, -16, only=['body', 'console']), (330+i*580, 0)); im.alpha_composite(f.render(190, 30, 8, only=['arm']), (400+i*580, 560))
    im.convert('RGB').save(prev/'machines.png')
    icon = lambda m, only, n: m.render(256, 30, -18, only=only).resize((64, 64), Image.LANCZOS).save(res/f'textures/item/{n}.png')
    icon(s, ['body'], 'jervis_server'); icon(f1, ['body', 'console'], 'fab_station')
