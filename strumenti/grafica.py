"""Icone disegnate per i menu, gli oggetti dei menu e le statistiche sotto il nome.
Ogni icona è fatta di poche forme su una griglia 48x48, ridisegnate alla grandezza richiesta
senza sfumature ai bordi, con contorno scuro, luce in alto e ombra in basso."""
import math
from PIL import Image, ImageChops, ImageDraw, ImageFilter

NERO = (24, 18, 26, 255)

ORO = (255, 196, 46)
ORO_SCURO = (214, 138, 20)
LEGNO = (150, 94, 48)
LEGNO_SCURO = (104, 62, 32)
ROSSO = (226, 56, 52)
CARTA = (246, 232, 200)
ARGENTO = (214, 222, 236)
FERRO = (140, 148, 166)
VERDE = (86, 196, 74)
BLU = (70, 144, 232)
BIANCO = (250, 250, 252)
VIOLA = (168, 92, 224)

def tono(c, f):
    """f > 1 schiarisce verso il bianco, f < 1 scurisce."""
    if f >= 1:
        return tuple(round(v + (255 - v) * min(1, f - 1)) for v in c[:3])
    return tuple(max(0, round(v * f)) for v in c[:3])

# ---------------- forme ----------------
def poli(colore, *punti, **k):
    return ('poli', colore, list(punti), k)

def rett(colore, x0, y0, x1, y1, r=0, **k):
    return ('rett', colore, (x0, y0, x1, y1, r), k)

def ovale(colore, x0, y0, x1, y1, **k):
    return ('ovale', colore, (x0, y0, x1, y1), k)

def stella_punti(cx, cy, fuori, dentro, punte=5, giro=-90):
    return [(cx + math.cos(math.radians(giro + i * 180 / punte)) * (dentro if i % 2 else fuori),
             cy + math.sin(math.radians(giro + i * 180 / punte)) * (dentro if i % 2 else fuori))
            for i in range(punte * 2)]

def stella(colore, cx, cy, fuori, dentro, **k):
    return poli(colore, *stella_punti(cx, cy, fuori, dentro), **k)

def maschera(forma, w, h, s):
    tipo, _, d, _ = forma
    m = Image.new('L', (w, h), 0)
    g = ImageDraw.Draw(m)
    if tipo == 'poli':
        g.polygon([(x * s, y * s) for x, y in d], fill=255)
    else:
        x0, y0, x1, y1 = (v * s for v in d[:4])
        box = [round(x0), round(y0), max(round(x0), round(x1) - 1), max(round(y0), round(y1) - 1)]
        if tipo == 'ovale':
            g.ellipse(box, fill=255)
        elif d[4]:
            g.rounded_rectangle(box, radius=d[4] * s, fill=255)
        else:
            g.rectangle(box, fill=255)
    return m

def sposta(m, dx, dy):
    n = Image.new('L', m.size, 0)
    n.paste(m, (dx, dy))
    return n

def disegna(forme, lato, bordo=None, alto=None):
    """L'icona grande lato x alto pixel (alto = lato se non detto)."""
    w, h = lato, alto or lato
    s = lato / 48
    spesso = bordo if bordo is not None else max(1, round(lato / 36))
    rilievo = max(1, round(lato / 26))
    margine = spesso
    img = Image.new('RGBA', (w + margine * 2, h + margine * 2), (0, 0, 0, 0))
    tutto = Image.new('L', img.size, 0)
    for forma in forme:
        colore, k = forma[1], forma[3]
        m = Image.new('L', img.size, 0)
        m.paste(maschera(forma, w, h, s), (margine, margine))
        box = m.getbbox()
        if not box:
            continue
        if k.get('contorno', True) and tutto.getbbox():
            attorno = m.filter(ImageFilter.MaxFilter(spesso * 2 + 1))
            sopra = ImageChops.multiply(ImageChops.subtract(attorno, m), tutto)
            img.paste(Image.new('RGBA', img.size, tono(colore, .38) + (255,)), (0, 0), sopra)
        pieno = Image.new('RGBA', img.size, (0, 0, 0, 0))
        g = ImageDraw.Draw(pieno)
        for y in range(box[1], box[3]):
            t = (y - box[1]) / max(1, box[3] - box[1] - 1)
            f = 1.14 - .28 * t if not k.get('piatto') else 1
            g.line([(0, y), (img.width, y)], fill=tono(colore, f) + (255,))
        img.paste(pieno, (0, 0), m)
        if not k.get('piatto'):
            luce = ImageChops.subtract(m, sposta(m, rilievo, rilievo))
            ombra = ImageChops.subtract(m, sposta(m, -rilievo, -rilievo))
            img.paste(Image.new('RGBA', img.size, tono(colore, 1.45) + (255,)), (0, 0), luce)
            img.paste(Image.new('RGBA', img.size, tono(colore, .68) + (255,)), (0, 0), ombra)
        tutto = ImageChops.lighter(tutto, m)
    fuori = ImageChops.subtract(tutto.filter(ImageFilter.MaxFilter(spesso * 2 + 1)), tutto)
    img.paste(Image.new('RGBA', img.size, NERO), (0, 0), fuori)
    return img

# ---------------- le icone ----------------
def alloro(lato_dx):
    foglie = []
    for i in range(6):
        a = math.radians(112 + i * 25)
        cx, cy = 24 + math.cos(a) * 20 * (-1 if lato_dx else 1), 24 + math.sin(a) * 19
        dire = a + math.radians(70)
        ux, uy = math.cos(dire) * (-1 if lato_dx else 1), math.sin(dire)
        foglie.append(poli(ORO_SCURO, (cx + ux * 6, cy + uy * 6), (cx - uy * 3, cy + ux * 3),
                           (cx - ux * 5, cy - uy * 5), (cx + uy * 3, cy - ux * 3)))
    return foglie

def medaglia():
    return (alloro(False) + alloro(True) + [
        poli(ORO, (24, 3), (38, 9), (38, 27), (24, 41), (10, 27), (10, 9)),
        poli(ORO_SCURO, (24, 8), (33, 12), (33, 26), (24, 35), (15, 26), (15, 12)),
        stella((255, 236, 130), 24, 21, 10.5, 4.6)])

def libro():
    return [poli(ORO_SCURO, (13, 45), (35, 45), (31, 40), (17, 40)), rett(ORO, 21, 29, 27, 41),
            poli(ORO, (15, 34), (33, 34), (29, 29), (19, 29)),
            poli(LEGNO, (2, 11), (22, 15), (24, 18), (26, 15), (46, 11), (46, 31), (26, 35), (24, 37), (22, 35), (2, 31)),
            poli(CARTA, (4, 8), (14, 6), (23, 12), (23, 31), (14, 27), (4, 28)),
            poli(CARTA, (44, 8), (34, 6), (25, 12), (25, 31), (34, 27), (44, 28)),
            rett((176, 146, 112), 7, 13, 19, 15, piatto=True, contorno=False),
            rett((176, 146, 112), 7, 18, 19, 20, piatto=True, contorno=False),
            rett((176, 146, 112), 29, 13, 41, 15, piatto=True, contorno=False),
            rett((176, 146, 112), 29, 18, 41, 20, piatto=True, contorno=False),
            poli(ROSSO, (33, 23), (38, 22), (38, 35), (35.5, 32), (33, 36))]

def corona(oro=ORO):
    return [poli(oro, (5, 36), (3, 12), (14, 22), (24, 7), (34, 22), (45, 12), (43, 36)),
            rett(tono(oro, .82), 5, 34, 43, 42, 2),
            ovale(ROSSO, 20, 24, 28, 32), ovale(BLU, 9, 27, 15, 33), ovale(BLU, 33, 27, 39, 33),
            ovale(oro, 0, 7, 7, 14), ovale(oro, 20.5, 2, 27.5, 9), ovale(oro, 41, 7, 48, 14)]

def bandiera(stoffa=ROSSO):
    return [rett(LEGNO, 7, 5, 12, 46, 1),
            poli(stoffa, (12, 8), (22, 6), (31, 11), (44, 9), (39, 18), (44, 29), (31, 31), (22, 26), (12, 28)),
            ovale(ORO, 4, 0, 15, 10)]

def baule(legno=LEGNO, metallo=ORO):
    return [poli(legno, (5, 20), (8, 10), (14, 7), (34, 7), (40, 10), (43, 20)),
            rett(tono(legno, .82), 5, 20, 43, 42, 2),
            rett(metallo, 10, 7.5, 15, 42), rett(metallo, 33, 7.5, 38, 42),
            rett(metallo, 4, 19, 44, 24, 1),
            rett(metallo, 19, 17, 29, 31, 2), ovale(NERO, 22, 20, 26, 24, piatto=True, contorno=False),
            rett(NERO, 23, 23, 25, 28, piatto=True, contorno=False)]

def regalo(carta=ROSSO, nastro=ORO):
    return [rett(carta, 8, 22, 40, 44, 2), rett(tono(carta, 1.1), 5, 15, 43, 25, 2),
            rett(nastro, 20, 15, 28, 44),
            poli(nastro, (23, 15), (11, 12), (9, 6), (15, 4), (22, 9)),
            poli(nastro, (25, 15), (37, 12), (39, 6), (33, 4), (26, 9)),
            rett(tono(nastro, .85), 20, 8, 28, 16, 3)]

def calendario():
    forme = [rett(BIANCO, 5, 9, 43, 44, 4), rett(ROSSO, 5, 9, 43, 19, 3),
             rett(FERRO, 12, 4, 17, 14, 2), rett(FERRO, 31, 4, 36, 14, 2)]
    for r in range(3):
        for c in range(4):
            colore = ORO if (r, c) == (1, 2) else (188, 196, 214)
            forme.append(rett(colore, 9.5 + c * 8, 22.5 + r * 7, 15 + c * 8, 27.5 + r * 7, piatto=True, contorno=False))
    return forme

def spada():
    return [poli(ARGENTO, (43, 3), (45, 5), (43, 14), (20, 37), (11, 28), (34, 5)),
            poli(FERRO, (43, 4), (17, 30), (19, 32), contorno=False, piatto=True),
            poli(ORO, (8, 23), (25, 40), (21, 44), (4, 27)),
            poli(LEGNO, (11, 33), (15, 37), (9, 43), (5, 39)),
            ovale(ORO, 1, 38, 11, 48)]

def zaino():
    return [rett(LEGNO_SCURO, 17, 2, 31, 14, 6), rett((64, 150, 106), 7, 8, 41, 45, 11),
            rett((92, 186, 130), 9, 9, 39, 24, 8), rett((52, 124, 88), 12, 27, 36, 41, 4),
            rett(ORO, 21, 20, 27, 29, 1), rett(LEGNO, 3, 20, 9, 38, 3), rett(LEGNO, 39, 20, 45, 38, 3)]

def chiave():
    return [poli(ORO, (20, 21), (43, 38), (43, 45), (36, 45), (36, 40), (31, 40), (31, 35), (26, 35), (15, 26)),
            ovale(ORO, 3, 3, 27, 27), ovale(ORO_SCURO, 9, 9, 21, 21), ovale((255, 236, 150), 12, 12, 18, 18)]

def moneta():
    return [ovale(ORO, 4, 4, 44, 44), ovale(ORO_SCURO, 10, 10, 38, 38), ovale(ORO, 13, 13, 35, 35),
            rett((255, 236, 140), 21, 17, 27, 31, 2)]

def fiamma():
    return [poli((238, 82, 30), (26, 2), (33, 12), (36, 8), (42, 22), (42, 32), (36, 42), (26, 46), (15, 44), (7, 35),
                 (6, 25), (12, 14), (15, 22), (19, 12)),
            poli((255, 160, 32), (25, 16), (32, 25), (35, 33), (31, 41), (24, 44), (16, 41), (13, 33), (17, 25), (20, 29)),
            poli((255, 232, 110), (24, 29), (29, 36), (27, 42), (21, 42), (19, 36))]

def freccia(destra=False):
    p = [(4, 24), (22, 6), (22, 16), (44, 16), (44, 32), (22, 32), (22, 42)]
    if destra:
        p = [(48 - x, y) for x, y in p]
    return [poli(BIANCO, *p)]

def lucchetto():
    return [rett(FERRO, 12, 5, 36, 30, 11), rett((46, 46, 56), 18, 11, 30, 30, 6, piatto=True),
            rett(ORO, 8, 21, 40, 44, 5), ovale(NERO, 20, 26, 28, 34, piatto=True, contorno=False),
            rett(NERO, 22, 31, 26, 39, piatto=True, contorno=False)]

def blocco_erba():
    """Il blocco d'erba visto di spigolo."""
    erba, terra = (112, 192, 70), (150, 100, 62)
    return [poli(tono(terra, .72), (3, 13), (24, 24), (24, 46), (3, 35), piatto=True),
            poli(terra, (24, 24), (45, 13), (45, 35), (24, 46), piatto=True),
            poli(tono(erba, .74), (3, 13), (24, 24), (24, 31), (19, 27), (15, 29), (11, 22), (7, 24), (3, 19),
                 piatto=True, contorno=False),
            poli(tono(erba, .9), (24, 24), (45, 13), (45, 20), (40, 21), (36, 27), (31, 25), (28, 30), (24, 29),
                 piatto=True, contorno=False),
            poli(erba, (24, 2), (45, 13), (24, 24), (3, 13), piatto=True),
            rett(tono(erba, 1.25), 17, 9, 21, 12, piatto=True, contorno=False),
            rett(tono(erba, 1.25), 29, 12, 33, 15, piatto=True, contorno=False),
            rett(tono(terra, .55), 9, 30, 13, 34, piatto=True, contorno=False),
            rett(tono(terra, 1.2), 33, 31, 37, 35, piatto=True, contorno=False)]

def casa(tetto=ROSSO, muro=(240, 218, 172), porta=LEGNO_SCURO, vetro=(112, 200, 244)):
    return [rett(tono(tetto, .7), 32, 7, 39, 22, 1),
            rett(muro, 9, 21, 39, 44, 2),
            poli(tetto, (2, 25), (24, 4), (46, 25), (43, 28), (5, 28)),
            rett(porta, 20, 31, 29, 44, 3), ovale(ORO, 25, 37, 28, 40, contorno=False, piatto=True),
            rett(vetro, 12, 31, 18, 37, 1), rett(vetro, 31, 31, 37, 37, 1)]

def casa_libera():
    """Una casa ancora da costruire, col più verde."""
    return casa((150, 160, 172), (206, 212, 220), (112, 120, 134), (170, 180, 194)) + [
        ovale(VERDE, 25, 24, 48, 47), rett(BIANCO, 34, 29, 39, 42, 1, contorno=False),
        rett(BIANCO, 30, 33, 43, 38, 1, contorno=False)]

def casa_chiusa():
    return casa((116, 110, 126), (164, 158, 172), (76, 70, 86), (110, 104, 120)) + [
        rett(FERRO, 29, 20, 43, 36, 7), rett((60, 58, 70), 33, 24, 39, 34, 3, piatto=True),
        rett(ORO, 26, 30, 46, 47, 3), rett(NERO, 34, 35, 38, 43, 2, piatto=True, contorno=False)]

def spunta():
    return [ovale(VERDE, 3, 3, 45, 45),
            poli(BIANCO, (11, 25), (17, 19), (22, 24), (33, 13), (39, 19), (22, 36))]

def stellina(colore=ORO):
    return [stella(colore, 24, 25, 23, 10.5), stella(tono(colore, 1.4), 24, 25, 12, 5.5, contorno=False)]

def premio(carta, nastro):
    return regalo(carta, nastro)

# ---------------- statistiche sotto il nome ----------------
def cuore():
    return [poli((236, 66, 110), (24, 44), (4, 24), (3, 13), (10, 5), (18, 5), (24, 12), (30, 5), (38, 5), (45, 13), (44, 24)),
            ovale((255, 176, 200), 10, 10, 18, 17, contorno=False, piatto=True)]

def banconota():
    return [poli((70, 170, 70), (2, 18), (36, 4), (46, 28), (12, 44)),
            poli((126, 214, 96), (8, 20), (33, 10), (40, 27), (15, 38)),
            ovale(ORO, 17, 17, 31, 31)]

def orologio():
    return [ovale(ORO, 2, 2, 46, 46), ovale(BIANCO, 9, 9, 39, 39),
            rett(NERO, 22, 13, 27, 27, piatto=True, contorno=False), rett(NERO, 22, 22, 34, 27, piatto=True, contorno=False)]

def spada_piccola():
    return [poli(ARGENTO, (46, 2), (46, 14), (22, 36), (12, 26), (34, 2)),
            poli(ORO, (4, 24), (24, 44), (18, 48), (0, 30)), poli(LEGNO, (8, 34), (14, 40), (6, 48), (0, 42))]

def teschio():
    return [rett((236, 232, 214), 5, 3, 43, 35, 16), rett((218, 212, 192), 13, 28, 35, 46, 3),
            rett(NERO, 10, 17, 21, 28, 3, piatto=True, contorno=False), rett(NERO, 27, 17, 38, 28, 3, piatto=True, contorno=False),
            rett(NERO, 22, 37, 26, 46, piatto=True, contorno=False)]

def pugno():
    pelle = (216, 222, 232)
    return [rett(pelle, 10, 4, 18, 26, 4), rett(pelle, 18, 2, 26, 26, 4), rett(pelle, 26, 4, 34, 26, 4),
            rett(pelle, 34, 8, 42, 28, 4), rett(pelle, 10, 20, 42, 38, 8),
            poli(pelle, (2, 22), (9, 18), (22, 30), (16, 36)), rett((150, 160, 180), 14, 36, 38, 47, 3)]

SOTTO_NOME = [('cuore', 0xE120, cuore), ('banconota', 0xE121, banconota), ('orologio', 0xE122, orologio),
              ('lama', 0xE123, spada_piccola), ('teschio', 0xE124, teschio), ('pugno', 0xE125, pugno)]

def icona_sotto_nome(disegno):
    """18x18 pixel, mostrata alta 9: il doppio del dettaglio delle lettere."""
    img = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    img.alpha_composite(disegna(disegno(), 16, bordo=1))
    return img
