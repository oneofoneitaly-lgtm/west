"""I menu disegnati (pass, premi, missioni, VIP) e il cartellone VIP dello spawn.
Usato da genera_pack.py."""
import os, re
from PIL import Image, ImageDraw

RADICE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')

# lettere e segni che mancano alle taghette
ALTRE = {
 'C':".###./#...#/#..../#..../#..../#...#/.###.",
 'J':"..###/...#./...#./...#./...#./#..#./.##..",
 'K':"#...#/#..#./#.#../##.../#.#../#..#./#...#",
 'Q':".###./#...#/#...#/#...#/#.#.#/#..#./.##.#",
 'X':"#...#/#...#/.#.#./..#../.#.#./#...#/#...#",
 'Z':"#####/....#/...#./..#../.#.../#..../#####",
 '0':".###./#...#/#..##/#.#.#/##..#/#...#/.###.",
 '1':"..#../.##../..#../..#../..#../..#../.###.",
 '2':".###./#...#/....#/...#./..#../.#.../#####",
 '3':"####./....#/....#/.###./....#/....#/####.",
 '4':"...#./..##./.#.#./#..#./#####/...#./...#.",
 '5':"#####/#..../####./....#/....#/#...#/.###.",
 '6':".###./#..../#..../####./#...#/#...#/.###.",
 '7':"#####/....#/...#./..#../.#.../.#.../.#...",
 '8':".###./#...#/#...#/.###./#...#/#...#/.###.",
 '9':".###./#...#/#...#/.####/....#/....#/.###.",
 '€':"..###/.#.../####./.#.../####./.#.../..###",
 '/':"....#/....#/...#./..#../.#.../#..../#....",
 ',':"../../../../../.#/#.",
 '.':"./././././././#",
 ' ':".../.../.../.../.../.../...",
}
LETTERE = {}

BIANCO = (255, 255, 255, 255)
OMBRA = (30, 20, 28, 255)
ORO = (255, 200, 52, 255)

def larghezza(testo, sx=1):
    return sum(len(LETTERE[c].split('/')[0]) * sx + sx for c in testo) - sx

def scrivi(d, testo, x, y, colore=BIANCO, sx=1, sy=1, ombra=OMBRA, centro=True):
    """Scritta a pixel con contorno scuro; x è il centro (o il bordo sinistro)."""
    if centro:
        x -= larghezza(testo, sx) // 2
    punti = []
    for ch in testo:
        righe = LETTERE[ch].split('/')
        for r, riga in enumerate(righe):
            for c, p in enumerate(riga):
                if p == '#':
                    punti.append((x + c * sx, y + r * sy))
        x += len(righe[0]) * sx + sx
    if ombra:
        for px, py in punti:
            d.rectangle([px - 1, py - 1, px + sx, py + sy], fill=ombra)
    for px, py in punti:
        d.rectangle([px, py, px + sx - 1, py + sy - 1], fill=colore)

def scuro(c, f):
    return tuple(max(0, min(255, round(v * f))) for v in c[:3]) + (255,)

def pixel(d, righe, x, y, tavolozza, scala=1):
    """Disegnino a pixel: ogni lettera è un colore della tavolozza, il punto è vuoto."""
    for r, riga in enumerate(righe):
        for c, ch in enumerate(riga):
            if ch != '.':
                d.rectangle([x + c*scala, y + r*scala, x + (c+1)*scala - 1, y + (r+1)*scala - 1],
                            fill=tavolozza[ch])

def con_contorno(img, righe, x, y, tavolozza, scala=1):
    d = ImageDraw.Draw(img)
    for r, riga in enumerate(righe):
        for c, ch in enumerate(riga):
            if ch != '.':
                d.rectangle([x + c*scala - 1, y + r*scala - 1, x + (c+1)*scala, y + (r+1)*scala], fill=OMBRA)
    pixel(d, righe, x, y, tavolozza, scala)

# ---------------- disegnini ----------------

TAV = {'o': (255, 200, 52, 255), 'O': (200, 130, 20, 255), 'w': (255, 255, 255, 255), 'g': (196, 200, 214, 255),
       'r': (226, 48, 52, 255), 'R': (150, 20, 30, 255), 'b': (60, 120, 220, 255), 'B': (30, 70, 150, 255),
       'm': (130, 76, 36, 255), 'M': (86, 48, 22, 255), 'c': (176, 112, 58, 255), 'y': (255, 240, 150, 255),
       'v': (90, 200, 80, 255), 'p': (170, 90, 220, 255), 'n': (40, 26, 30, 255)}

CORONA = ["o...y...o", "oo.ooo.oo", "ooooooooo", "oorooorOo", "ooooooooo", "OOOOOOOOO"]
STELLA = ["......y......", ".....yoy.....", ".....yoo.....", "....yoooo....", "yyyyyooooooOO",
          ".ooooooooooO.", "..ooooooooO..", "...ooooooO...", "...oooooOO...", "..oooo.oOOO..",
          "..ooo...OOO..", ".oo.......OO.", "............."]
NASTRO = ["rrrr...bbbb", "rrrr...bbbb", ".rrrr.bbbb.", "..rrrrbbb..", "...rrrbb..."]
LIBRO = [
    "..MMMMMMMMM.MMMMMMMMM..",
    ".MwwwwwwwwwMwwwwwwwwwM.",
    ".MwggggggwwMwwggggggwM.",
    ".MwwwwwwwwwMwwwwwwwwwM.",
    ".MwgggggwwwMwwgggggwwM.",
    ".MwwwwwwwwwMwwwwwwwwwM.",
    ".MwggggggwwMwwggggwwwM.",
    ".MwwwwwwwwwMwwwwwwrrwM.",
    ".MwggggwwwwMwwgggwrrwM.",
    ".MwwwwwwwwwMwwwwwwrrwM.",
    ".MMMMMMMMMMMMMMMMMMrMM.",
    "..........MMM.....r....",
    "..........oOO..........",
    "..........oOO..........",
    "........ooooOOO........",
    "......OOOOOOOOOOO......",
]
BANDIERA = ["Mrrrrrrr...", "MrrrrrrrRR.", "MrrrrrrrrRR", "MrrrrrrrrRR", "Mrr.rrrrRR.", "M.....rrR..",
            "M..........", "M..........", "M..........", "MM........."]
BAULE = [
    "..cccccccccccccc..",
    ".cmmmmmmommmmmmmc.",
    "cmmmmmmmommmmmmmmc",
    "cmmmmmmmommmmmmmmc",
    "OOOOOOOyyyOOOOOOOO",
    "cmmmmmmyoymmmmmmmc",
    "cmmmmmmyyymmmmmmmc",
    "cmmmmmmmommmmmmmmc",
    "cmmmmmmmommmmmmmmc",
    "cMMMMMMMOMMMMMMMMc",
    "cccccccccccccccccc",
]
REGALO = ["...rr..rr...", "..r..rr..r..", "...rr..rr...", "ooooorrooooo", "oooooRRooooo",
          ".ooo.rr.ooo.", ".ooo.rr.ooo.", ".ooo.rr.ooo.", ".OOO.RR.OOO."]
SPADA = [".......ggw", "......gwg.", ".....gwg..", "....gwg...", ".m.gwg....", ".mmwg.....", "..mm......",
         ".mMmm.....", "mM........", "M........."]

# ---------------- cornici dei menu ----------------

# il menu è largo 176 e alto 222; il disegno sporge 8 ai lati e 24 sopra
OX, OY = 8, 24

class Foglio:
    def __init__(self):
        self.img = Image.new('RGBA', (192, 246), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)

    def riquadro(self, x, y, w, h, colore, rilievo=True, bordo=True):
        """Pannello in coordinate del menu, con il rilievo di Minecraft."""
        x += OX; y += OY
        d = self.d
        if bordo:
            d.rectangle([x, y, x + w - 1, y + h - 1], fill=OMBRA)
            x += 1; y += 1; w -= 2; h -= 2
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=scuro(colore, 1))
        if rilievo:
            d.rectangle([x, y, x + w - 1, y + 1], fill=scuro(colore, 1.3))
            d.rectangle([x, y, x + 1, y + h - 1], fill=scuro(colore, 1.3))
            d.rectangle([x, y + h - 2, x + w - 1, y + h - 1], fill=scuro(colore, .65))
            d.rectangle([x + w - 2, y + 1, x + w - 1, y + h - 1], fill=scuro(colore, .65))

    def casella(self, colonna, riga, fondo=(139, 139, 139)):
        x, y = OX + 7 + colonna * 18, OY + 17 + riga * 18
        self.casella_a(x - OX, y - OY, fondo)

    def casella_a(self, x, y, fondo=(139, 139, 139)):
        x += OX; y += OY
        d = self.d
        d.rectangle([x, y, x + 17, y + 17], fill=scuro(fondo, 1))
        d.line([(x, y), (x + 16, y)], fill=scuro(fondo, .42))
        d.line([(x, y), (x, y + 16)], fill=scuro(fondo, .42))
        d.line([(x + 1, y + 17), (x + 17, y + 17)], fill=scuro(fondo, 1.8))
        d.line([(x + 17, y + 1), (x + 17, y + 17)], fill=scuro(fondo, 1.8))

    def testo(self, testo, x, y, colore=BIANCO, sx=1, sy=1, centro=True):
        scrivi(self.d, testo, x + OX, y + OY, colore, sx, sy, centro=centro)

    def disegno(self, righe, x, y, scala=1):
        con_contorno(self.img, righe, x + OX, y + OY, TAV, scala)

def base(titolo):
    """Il menu grigio con l'inventario sotto e il titolo in una targhetta sopra."""
    f = Foglio()
    f.riquadro(0, 0, 176, 222, (198, 198, 198))
    d = f.d
    for x, y in [(OX, OY), (OX + 175, OY), (OX, OY + 221), (OX + 175, OY + 221)]:
        d.point((x, y), fill=(0, 0, 0, 0))
    for r in range(3):
        for c in range(9):
            f.casella_a(7 + c * 18, 139 + r * 18)
    for c in range(9):
        f.casella_a(7 + c * 18, 197)
    largo = max(96, larghezza(titolo, 1) + 26)
    f.riquadro(88 - largo // 2, -19, largo, 22, (150, 150, 158))
    f.testo(titolo, 88, -12)
    return f

def pass_principale():
    f = base('BATTLE PASS')
    # pannello del pass: libro aperto sul leggio d'oro
    f.riquadro(7, 17, 72, 72, (52, 50, 66))
    for r in range(5):
        f.d.rectangle([OX + 11 + r, OY + 36 + r * 8, OX + 74 - r, OY + 36 + r * 8], fill=(66, 62, 84, 255))
    f.testo('PASS', 43, 21, BIANCO, 2, 2)
    f.disegno(LIBRO, 20, 44, 2)
    # premium
    f.riquadro(7, 89, 72, 36, (66, 168, 64))
    f.disegno(CORONA, 34, 93, 2)
    f.testo('PREMIUM', 43, 111, BIANCO, 1, 1)
    # missioni
    f.riquadro(79, 17, 90, 54, (190, 62, 168))
    f.disegno(BANDIERA, 113, 22, 2)
    f.testo('MISSIONI', 124, 50, BIANCO, 1, 2)
    # premi
    f.riquadro(79, 71, 90, 54, (230, 128, 36))
    f.disegno(BAULE, 106, 77, 2)
    f.testo('PREMI', 124, 107, BIANCO, 2, 2)
    # medaglia con il palo d'oro che sporge in alto a sinistra
    f.riquadro(-5, -22, 5, 64, (232, 178, 44))
    f.riquadro(-7, -24, 9, 6, (255, 214, 90))
    f.disegno(NASTRO, 3, 5, 2)
    f.disegno(STELLA, 1, -18, 2)
    return f.img

def pass_livelli():
    f = base('LIVELLI')
    f.riquadro(7, 17, 162, 108, (52, 50, 66))
    f.testo('GRATIS', 38, 23, (150, 240, 130, 255))
    f.disegno(REGALO, 129, 21)
    f.casella(4, 0, (200, 160, 60))
    f.riquadro(8, 52, 160, 20, (66, 132, 62), bordo=False)
    f.riquadro(8, 71, 160, 18, (110, 70, 30), bordo=False)
    f.disegno(CORONA, 46, 77)
    f.disegno(CORONA, 121, 77)
    f.testo('PREMIUM', 88, 77, ORO)
    f.riquadro(8, 88, 160, 20, (206, 150, 36), bordo=False)
    for c in range(9):
        f.casella(c, 1, (110, 108, 128))
        f.casella(c, 2, (96, 160, 90))
        f.casella(c, 4, (220, 178, 80))
    f.casella(0, 5, (110, 108, 128))
    f.casella(8, 5, (110, 108, 128))
    f.riquadro(61, 107, 54, 18, (200, 70, 60))
    f.testo('INDIETRO', 88, 113)
    return f.img

def indietro(f):
    """La casella della freccia in basso al centro."""
    f.riquadro(70, 105, 36, 20, (120, 118, 136))
    f.casella(4, 5)

def giornaliero():
    f = base('PREMIO GIORNALIERO')
    f.riquadro(7, 17, 162, 108, (52, 50, 66))
    f.disegno(REGALO, 14, 21)
    f.disegno(REGALO, 150, 21)
    f.testo('UN REGALO AL GIORNO', 88, 24, ORO)
    for i in range(7):
        x = 25 + i * 18
        colore = (236, 150, 40) if i == 6 else (76, 130, 214)
        f.riquadro(x, 35, 18, 54, colore)
        f.testo(str(i + 1), x + 9, 39, BIANCO, 2, 2)
        f.casella(1 + i, 2)
    f.casella(4, 4, (200, 160, 60))
    indietro(f)
    return f.img

def missioni():
    f = base('MISSIONI')
    f.riquadro(7, 17, 162, 108, (52, 50, 66))
    for y, nome, colore in [(17, 'GIORNALIERE', (230, 160, 36)), (71, 'SETTIMANALI', (160, 74, 200))]:
        f.riquadro(7, y, 162, 18, colore)
        f.testo(nome, 88, y + 5)
        f.disegno(BANDIERA, 14, y + 4)
        f.disegno(SPADA, 150, y + 4)
        for colonna in (0, 2, 5, 7):
            x = 7 + colonna * 18
            f.riquadro(x + 1, y + 19, 34, 34 if y == 17 else 33, (96, 92, 116))
            f.casella(colonna, 1 if y == 17 else 4)
    indietro(f)
    return f.img

def premi():
    f = base('PREMI')
    f.riquadro(7, 17, 162, 108, (52, 50, 66))
    f.riquadro(7, 17, 72, 54, (230, 150, 36))
    f.disegno(REGALO, 31, 22, 2)
    f.testo('OGNI GIORNO', 43, 55)
    f.riquadro(97, 17, 72, 54, (150, 80, 200))
    f.disegno(BAULE, 115, 22, 2)
    f.testo('CASSE', 133, 51, BIANCO, 2, 2)
    f.riquadro(7, 71, 72, 36, (50, 150, 190))
    f.disegno(SPADA, 12, 76, 2)
    f.testo('KIT', 54, 81, BIANCO, 2, 2)
    f.riquadro(97, 71, 72, 36, (206, 160, 30))
    f.disegno(CORONA, 103, 82, 2)
    f.testo('VIP', 145, 81, BIANCO, 2, 2)
    indietro(f)
    return f.img

# ---------------- VIP ----------------

# colori: scuro, medio, chiaro
TINTE_VIP = {'vip': ((120, 84, 14), (228, 172, 28), (255, 226, 110)),
             'westside': ((74, 40, 22), (160, 96, 52), (222, 164, 104)),
             'infernal': ((96, 20, 10), (214, 66, 22), (255, 160, 56))}

def prezzi():
    """I prezzi scritti nel config di WestRanghi (quelli stampati sul menu)."""
    percorso = os.path.join(RADICE, 'plugin', 'WestRanghi', 'src', 'main', 'resources', 'config.yml')
    valori = {'vip': '5€', 'westside': '10€', 'infernal': '15€'}
    if os.path.exists(percorso):
        testo = open(percorso, encoding='utf-8').read()
        for nome in valori:
            trovato = re.search(r'\n    %s:\n(?:      .*\n)*?      prezzo: "([^"]*)"' % nome, testo)
            if trovato and all(c in LETTERE for c in trovato.group(1).upper()):
                valori[nome] = trovato.group(1).upper()
    return valori

def scrigno(img, cx, y, tipo, grado, scala):
    """Il baule di un pacchetto: più alto il grado, più ricco (monete, gemme, corone)."""
    d = ImageDraw.Draw(img)
    s, m, c = [v + (255,) for v in TINTE_VIP[tipo]]
    tav = dict(TAV, m=m, M=s, c=c)
    largo = len(BAULE[0]) * scala
    # raggi di luce dietro
    for dx, alto in [(-largo//2 - 2, 8), (-largo//4, 14), (largo//4, 12), (largo//2 + 1, 6)]:
        d.rectangle([cx + dx, y + 8 - alto, cx + dx + 1, y + 8], fill=c)
    con_contorno(img, BAULE, cx - largo // 2, y + 8, tav, scala)
    con_contorno(img, CORONA, cx - len(CORONA[0]) * scala // 2, y - 7 * scala + 7, TAV, scala)
    monete = [(-largo//2 - 5, 8 + 8*scala), (largo//2 - 1, 8 + 9*scala), (-largo//2 + 2, 8 + 10*scala),
              (largo//2 - 8, 8 + 10*scala), (-largo//2 - 7, 8 + 5*scala), (largo//2 + 2, 8 + 6*scala)]
    for dx, dy in monete[:2 * grado]:
        con_contorno(img, [".oo.", "oyoO", "oooO", ".OO."], cx + dx, y + dy, TAV, 1)

def menu_vip():
    f = base('NEGOZIO VIP')
    costo = prezzi()
    for i, tipo in enumerate(('vip', 'westside', 'infernal')):
        s, m, c = TINTE_VIP[tipo]
        x = 7 + i * 54
        f.riquadro(x, 17, 54, 108, s)
        f.d.rectangle([OX + x + 4, OY + 21, OX + x + 49, OY + 66], fill=scuro(s, .62))
        scrigno(f.img, OX + x + 27, OY + 36, tipo, i + 1, 2)
        f.testo(tipo.upper(), x + 27, 72, c + (255,))
        f.testo(costo[tipo], x + 27, 84, BIANCO, 2, 2)
        f.riquadro(x + 5, 103, 44, 18, (66, 168, 64))
        f.testo('COMPRA', x + 27, 109)
    return f.img

def cartellone():
    """Lo sfondo 256x160 del cartellone allo spawn; nomi e vantaggi li scrive il plugin."""
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 255, 159], fill=(40, 22, 14, 255))
    d.rectangle([2, 2, 253, 157], fill=(122, 74, 36, 255))
    d.rectangle([4, 4, 251, 155], fill=(24, 18, 24, 255))
    for i, tipo in enumerate(('vip', 'westside', 'infernal')):
        s, m, c = TINTE_VIP[tipo]
        a = 6 + i * 83 + (i > 0)
        b = a + 77
        for y in range(6, 137):
            t = max(0.0, 1 - (y - 6) / 70)
            colore = tuple(round(26 + (s[k] - 26) * t) for k in range(3))
            d.line([(a, y), (b, y)], fill=colore + (255,))
        d.rectangle([a, 6, b, 136], outline=m + (255,))
        scrigno(img, (a + b) // 2 + 1, 21, tipo, i + 1, 3)
        d.rectangle([a, 66, b, 67], fill=m + (255,))
    for x, y in [(3, 3), (250, 3), (3, 154), (250, 154)]:
        d.rectangle([x - 1, y - 1, x + 3, y + 3], fill=(232, 200, 120, 255))
    d.rectangle([6, 139, 249, 153], fill=(66, 168, 64, 255), outline=(30, 80, 30, 255))
    scrivi(d, 'SCRIVI /VIP PER COMPRARE', 128, 143)
    return img

MENU = [('menu_pass', 0xE210, pass_principale), ('menu_livelli', 0xE211, pass_livelli),
        ('menu_giornaliero', 0xE212, giornaliero), ('menu_missioni', 0xE213, missioni),
        ('menu_premi', 0xE214, premi), ('menu_vip', 0xE215, menu_vip)]

def prepara(grandi):
    LETTERE.clear()
    LETTERE.update(grandi)
    LETTERE.update(ALTRE)

def genera(grandi, salva, scrivi_json, risorse):
    """Salva texture e modelli; restituisce i caratteri da aggiungere al font westsmp:gui."""
    prepara(grandi)
    caratteri = [{"type": "space", "advances": {chr(0xF810): -16}}]
    for nome, codice, disegno in MENU:
        img = disegno()
        salva(img, 'westsmp', 'textures', 'font', nome + '.png')
        # ascent 37: il bordo alto del menu più i 24 pixel che sporgono
        caratteri.append({"type": "bitmap", "file": f"westsmp:font/{nome}.png",
                          "height": img.height, "ascent": 13 + OY, "chars": [chr(codice)]})
    # l'oggetto invisibile dei pulsanti grandi
    scrivi_json(os.path.join(risorse, 'items', 'vuoto.json'), {"model": {"type": "minecraft:empty"}})
    salva(cartellone(), 'westsmp', 'textures', 'item', 'cartellone_vip.png')
    faccia = {"uv": [0, 0, 16, 10], "texture": "#disegno"}
    scrivi_json(os.path.join(risorse, 'models', 'item', 'cartellone_vip.json'), {
        "textures": {"disegno": "westsmp:item/cartellone_vip", "particle": "westsmp:item/cartellone_vip"},
        "elements": [{"from": [0, 3, 7.9], "to": [16, 13, 8.1], "shade": False,
                      "faces": {"north": faccia, "south": faccia}}]})
    scrivi_json(os.path.join(risorse, 'items', 'cartellone_vip.json'),
                {"model": {"type": "minecraft:model", "model": "westsmp:item/cartellone_vip"}})
    return caratteri
