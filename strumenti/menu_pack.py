"""I menu disegnati (menu principale, pass, premi, missioni, VIP), le icone dei loro oggetti
e il tabellone VIP della lobby. Usato da genera_pack.py.

I menu sono disegnati al doppio dei pixel di Minecraft: ogni disegno è diviso in tessere
(un carattere non può superare 256 pixel) che il titolo del menu rimette una accanto all'altra.
"""
import os
import cartellone, grafica
from PIL import Image, ImageDraw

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
# livelli del pass che hanno il numero disegnato
NUMERI = 60

def prepara(grandi):
    LETTERE.clear()
    LETTERE.update(grandi)
    LETTERE.update(ALTRE)

# ---------------- colori ----------------

NERO = (22, 18, 28, 255)
BIANCO = (255, 255, 255)
GRIGIO = (110, 108, 118)
SCURO = (34, 31, 41)
CELLA = (58, 54, 70)
VERDE = (112, 204, 56)
MAGENTA = (226, 62, 190)
ARANCIO = (255, 160, 28)
VIOLA = (150, 82, 220)
BLU = (62, 142, 236)
ORO = (246, 190, 36)
ROSSO = (222, 62, 58)

def tinta(c, f):
    return grafica.tono(c, f) + (255,)

# ---------------- il foglio ----------------

# il menu è largo 176; il disegno sporge 8 ai lati e sopra quanto serve al simbolo
OX, K = 8, 2

class Foglio:
    """Si disegna in pixel di Minecraft (anche mezzi): il foglio è grande il doppio."""
    def __init__(self, alto, sopra):
        self.sopra = sopra
        self.img = Image.new('RGBA', (192 * K, (alto + sopra) * K), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)

    def p(self, x, y):
        return round((x + OX) * K), round((y + self.sopra) * K)

    def box(self, x, y, w, h):
        x0, y0 = self.p(x, y)
        x1, y1 = self.p(x + w, y + h)
        return [x0, y0, x1 - 1, y1 - 1]

    def pieno(self, x, y, w, h, colore, raggio=0):
        if raggio:
            self.d.rounded_rectangle(self.box(x, y, w, h), raggio * K, fill=colore)
        else:
            self.d.rectangle(self.box(x, y, w, h), fill=colore)

    def pannello(self, x, y, w, h, colore, raggio=2, spessore=3, luce=1.28):
        """Bordo scuro, luce in alto e un gradino d'ombra in basso: un tasto in rilievo."""
        self.pieno(x, y, w, h, NERO, raggio)
        x, y, w, h = x + 1, y + 1, w - 2, h - 2
        r = max(0, raggio - 1)
        self.pieno(x, y, w, h, tinta(colore, .62), r)
        self.pieno(x, y, w, h - spessore / 2, tinta(colore, luce), r)
        self.pieno(x, y + 1, w, h - spessore / 2 - 1, tinta(colore, 1), r)
        # metà alta un poco più chiara
        self.pieno(x + 1, y + 1, w - 2, max(1, (h - spessore) * .42), tinta(colore, 1.08), r)

    def cella(self, x, y, colore=CELLA, w=18, h=18):
        """La casella di uno slot: un incavo con gli angoli smussati."""
        self.pieno(x + .5, y + .5, w - 1, h - 1, tinta(colore, .55), 2)
        self.pieno(x + 1, y + 1.5, w - 2, h - 2, tinta(colore, 1.2), 2)
        self.pieno(x + 1, y + 1.5, w - 2, h - 3, tinta(colore, 1), 2)

    def larghezza(self, testo, k=2):
        return (sum(len(LETTERE[c].split('/')[0]) + 1 for c in testo) - 1) * k / K

    def testo(self, testo, x, y, k=2, colore=BIANCO, centro=True, ombra=(0, 0, 0, 120)):
        """Scritta a pixel; k = pixel del foglio per ogni punto della lettera (2 = come il gioco)."""
        if centro:
            x -= self.larghezza(testo, k) / 2
        px, py = self.p(x, y)
        punti = []
        for ch in testo:
            righe = LETTERE[ch].split('/')
            for r, riga in enumerate(righe):
                for c, v in enumerate(riga):
                    if v == '#':
                        punti.append((px + c * k, py + r * k))
            px += (len(righe[0]) + 1) * k
        for dx, colore_ in ((max(2, k - 1), ombra), (0, colore + (255,))):
            if colore_:
                strato = Image.new('RGBA', self.img.size, (0, 0, 0, 0))
                g = ImageDraw.Draw(strato)
                for a, b in punti:
                    g.rectangle([a + dx, b + dx, a + dx + k - 1, b + dx + k - 1], fill=colore_)
                self.img.alpha_composite(strato)

    def icona(self, forme, cx, cy, lato, alto=None):
        """Un'icona di grafica.py centrata in (cx, cy); lato in pixel di Minecraft."""
        img = grafica.disegna(forme, round(lato * K), alto=alto and round(alto * K))
        x, y = self.p(cx, cy)
        self.img.alpha_composite(img, (x - img.width // 2, y - img.height // 2))

    def immagine(self, img, x, y):
        self.img.alpha_composite(img, self.p(x, y))

# ---------------- cornici dei menu ----------------

def inventario(f, y):
    """La parte bassa chiara, come nel gioco, con le caselle del giocatore (y = bordo alto)."""
    f.pieno(0, y, 176, 222 - y, NERO, 3)
    f.pieno(1, y, 174, 221 - y, (255, 255, 255, 255), 2)
    f.pieno(2, y + 1, 173, 220 - y, (96, 96, 102, 255), 2)
    f.pieno(2, y + 1, 172, 219 - y, (198, 198, 198, 255), 1)
    for riga in (139, 157, 175, 197):
        for c in range(9):
            x = 7 + c * 18
            f.pieno(x, riga, 18, 18, (255, 255, 255, 255))
            f.pieno(x, riga, 17, 17, (60, 60, 64, 255))
            f.pieno(x + 1, riga + 1, 16, 16, (142, 142, 146, 255))

def insegna(f, titolo, simbolo, alto_corpo):
    """La targa col titolo e il simbolo in cima a un'asta dorata, in alto a sinistra."""
    largo = max(92, f.larghezza(titolo) + 12)
    x = max(31, 90 - largo / 2)
    f.pannello(x, -13, largo, 18, (126, 124, 136), raggio=6)
    f.testo(titolo, x + largo / 2, -8)
    # l'asta scende lungo il bordo
    f.pieno(-4, 6, 4, alto_corpo, NERO, 1)
    f.pieno(-3, 6, 2, alto_corpo - 1, tinta(ORO, 1))
    f.pieno(-3, 6, 1, alto_corpo - 1, tinta(ORO, 1.45))
    f.pannello(-5, alto_corpo + 3, 6, 6, ORO, raggio=3, spessore=2)
    if isinstance(simbolo, Image.Image):
        f.immagine(simbolo, 8 - simbolo.width / (2 * K), -4 - simbolo.height / (2 * K))
    else:
        f.icona(simbolo, 8, -4, 31)

def base(titolo, simbolo):
    f = Foglio(222, 24)
    # corpo grigio con la cornice scura dove stanno le sei righe
    f.pieno(0, 0, 176, 130, NERO, 3)
    f.pieno(1, 1, 174, 128, tinta(GRIGIO, 1.3), 2)
    f.pieno(2, 2, 173, 127, tinta(GRIGIO, .72), 2)
    f.pieno(2, 2, 172, 126, tinta(GRIGIO, 1), 2)
    f.pieno(5, 15, 166, 112, NERO, 3)
    f.pieno(6, 16, 164, 110, tinta(SCURO, 1), 2)
    inventario(f, 126)
    insegna(f, titolo, simbolo, 108)
    return f

def freccia_tasto(f, x, y, w, h, testo=None):
    f.pannello(x, y, w, h, (122, 118, 138), raggio=3)
    if testo:
        largo = 11 + 3 + f.larghezza(testo)
        sx = x + (w - largo) / 2
        f.icona(grafica.freccia(), sx + 5, y + h / 2 - .5, 9)
        f.testo(testo, sx + 14, y + h / 2 - 4, centro=False)
    else:
        f.icona(grafica.freccia(), x + w / 2, y + h / 2 - .5, 10)

def tasto(f, x, y, w, h, colore, simbolo, testo, lato, k=2):
    """Tasto largo: simbolo a sinistra e nome al centro dello spazio che resta."""
    f.pannello(x, y, w, h, colore, raggio=3, spessore=4)
    largo = lato + 4 + f.larghezza(testo, k)
    sx = x + max(3, (w - largo) / 2)
    f.icona(simbolo, sx + lato / 2, y + h / 2 - 1, lato)
    f.testo(testo, sx + lato + 4, y + h / 2 - 3.5 * k / K - .5, k, centro=False)

# ---------------- i menu ----------------

def pass_principale():
    f = base('BATTLE PASS', grafica.medaglia())
    # il pass: il libro sul leggio
    f.pannello(7, 17, 72, 71, (50, 45, 60), raggio=3, spessore=4, luce=1.2)
    f.testo('PASS', 43, 22, 3)
    f.icona(grafica.libro(), 43, 59, 50)
    tasto(f, 7, 89, 72, 36, VERDE, grafica.corona(), 'PREMIUM', 20)
    tasto(f, 80, 17, 89, 54, MAGENTA, grafica.bandiera(), 'MISSIONI', 27)
    tasto(f, 80, 72, 89, 53, ARANCIO, grafica.baule(), 'PREMI', 31, 3)
    return f.img

def pass_livelli():
    f = base('LIVELLI', grafica.stellina())
    # righe 1-2: premi gratis; righe 3-4: premium; riga 0 e 5: informazioni e tasti
    f.pannello(7, 18, 54, 16, VERDE, raggio=3)
    f.testo('GRATIS', 34, 22)
    f.cella(79, 17, (120, 92, 40))
    f.pannello(7, 72, 162, 16, ORO, raggio=3)
    f.testo('PREMIUM', 88, 76)
    f.icona(grafica.corona(), 45, 79.5, 11)
    f.icona(grafica.corona(), 131, 79.5, 11)
    f.pieno(7, 35, 162, 36, tinta((46, 74, 44), 1), 3)
    f.pieno(7, 89, 162, 18, tinta((92, 70, 34), 1), 3)
    for c in range(9):
        x = 7 + c * 18
        f.cella(x, 35, (62, 66, 66))
        f.cella(x, 53, (78, 122, 64))
        f.cella(x, 89, (150, 112, 46))
    freccia_tasto(f, 53, 108, 70, 17, 'INDIETRO')
    f.cella(7, 107)
    f.cella(151, 107)
    return f.img

def giornaliero():
    f = base('PREMIO GIORNALIERO', grafica.calendario())
    f.pannello(7, 17, 162, 17, (70, 64, 90), raggio=3)
    f.testo('UN REGALO AL GIORNO', 88, 22, colore=(255, 214, 80))
    for i in range(7):
        x = 25 + i * 18
        ultimo = i == 6
        f.pannello(x, 35, 18, 54, ARANCIO if ultimo else BLU, raggio=3, spessore=4)
        f.testo(str(i + 1), x + 9, 40, 3)
        f.cella(x, 53, (150, 92, 30) if ultimo else (34, 74, 140))
        f.icona(grafica.stellina() if ultimo else grafica.moneta(), x + 9, 79, 10)
    # prima del giorno 1 e dopo il 7
    for x in (7, 151):
        f.pannello(x, 35, 18, 54, (74, 68, 92), raggio=3, spessore=4)
        f.icona(grafica.regalo(), x + 9, 62, 14)
    f.pannello(25, 90, 126, 17, (196, 82, 34), raggio=3)
    f.testo('SERIE', 55, 94)
    f.testo('GIORNI', 121, 94)
    f.cella(79, 89, (110, 44, 24))
    freccia_tasto(f, 53, 108, 70, 17, 'INDIETRO')
    return f.img

def missioni():
    f = base('MISSIONI', grafica.bandiera(MAGENTA))
    for y, nome, colore, simbolo in [(17, 'GIORNALIERE', ARANCIO, grafica.fiamma()),
                                     (71, 'SETTIMANALI', VIOLA, grafica.calendario())]:
        f.pannello(7, y, 162, 17, colore, raggio=3)
        f.testo(nome, 88, y + 5)
        f.icona(simbolo, 17, y + 8, 12)
        f.icona(simbolo, 159, y + 8, 12)
    for y in (35, 89):
        for colonna in (0, 2, 5, 7):
            f.pannello(7 + colonna * 18 + .5, y, 35, 36 if y == 35 else 35.5, (92, 86, 112),
                       raggio=4, spessore=4)
    f.pieno(81, 37, 14, 32, tinta(CELLA, 1), 3)
    f.icona(grafica.stellina(), 88, 53, 12)
    freccia_tasto(f, 79, 107, 18, 18)
    return f.img

def premi():
    f = base('PREMI', grafica.baule())
    tasto(f, 7, 17, 90, 54, ARANCIO, grafica.regalo(), 'REGALO', 30)
    tasto(f, 98, 17, 71, 54, VIOLA, grafica.baule((110, 70, 160)), 'CASSE', 27)
    tasto(f, 7, 72, 90, 35, BLU, grafica.zaino(), 'KIT', 25, 3)
    tasto(f, 98, 72, 71, 35, ORO, grafica.corona(), 'VIP', 25, 3)
    freccia_tasto(f, 53, 108, 70, 17, 'INDIETRO')
    return f.img

def menu_vip():
    f = base('NEGOZIO VIP', grafica.corona())
    pacchetti = cartellone.leggi_pacchetti()
    for i, chiave in enumerate(cartellone.PACCHETTI):
        sopra, _, richiamo = cartellone.TINTE[chiave]
        x = 7 + i * 54
        f.pannello(x, 17, 54, 108, (50, 45, 60), raggio=4, spessore=4, luce=1.2)
        # il ritratto sul colore del rango, tagliato sotto il petto
        w, h = 50 * K, 49 * K
        ritratto = cartellone.testata(chiave, 100, 180).crop((0, 6, 200, 202)).resize((w, h), Image.LANCZOS)
        sagoma = Image.new('L', (w, h), 0)
        ImageDraw.Draw(sagoma).rounded_rectangle([0, 0, w - 1, h + 12], 6, fill=255)
        f.img.paste(ritratto, f.p(x + 2, 19), sagoma)
        f.testo(chiave.upper(), x + 27, 73, colore=richiamo)
        prezzo = pacchetti[chiave]['prezzo'].upper()
        if all(c in LETTERE for c in prezzo):
            f.testo(prezzo, x + 27, 85, 4 if f.larghezza(prezzo, 4) <= 48 else 2)
        f.pannello(x + 4, 104, 46, 18, VERDE, raggio=3, spessore=4)
        f.testo('COMPRA', x + 27, 109)
    return f.img

def menu_case():
    """/home: tre fasce (base, VIP, Infernal) con 3, 2 e 5 case."""
    f = base('LE TUE CASE', grafica.casa())
    fasce = [(0, VERDE, (40, 66, 40), (2, 4, 6)), (2, ORO, (88, 66, 30), (3, 5)),
             (4, (230, 92, 34), (88, 34, 22), (0, 2, 4, 6, 8))]
    for riga, colore, fondo, colonne in fasce:
        y = 17 + riga * 18
        f.pannello(7, y, 162, 17, colore, raggio=3)
        f.pieno(7, y + 18, 162, 18, tinta(fondo, 1), 3)
        for c in colonne:
            x = 7 + c * 18
            # la piazzola dove sta la casa, un poco più larga della casella (nella fila
            # da cinque le caselle toccano i bordi, quindi niente)
            if len(colonne) < 5:
                f.pieno(x - 4, y + 18, 26, 18, tinta(fondo, 1.35), 4)
            f.cella(x, y + 18, tuple(min(255, v + 36) for v in fondo))
    # base: al centro la casella delle informazioni
    f.testo('BASE', 43, 22)
    f.testo('GRATIS', 133, 22)
    f.cella(79, 17, (46, 100, 40))
    f.testo('VIP', 88, 58)
    f.icona(grafica.corona(), 63, 61.5, 11)
    f.icona(grafica.corona(), 113, 61.5, 11)
    # il tasto per il negozio, a destra
    f.cella(151, 53, (150, 104, 24))
    f.testo('INFERNAL', 88, 94)
    f.icona(grafica.fiamma(), 52, 97, 12)
    f.icona(grafica.fiamma(), 124, 97, 12)
    return f.img

def menu_modalita():
    """La lobby d'ingresso: la carta grande dell'SMP, cliccabile (colonne 2-6)."""
    f = base('GIOCA', grafica.spada())
    for x, simboli in ((7, (grafica.casa(), grafica.moneta(), grafica.baule())),
                       (135, (grafica.spada(), grafica.corona(), grafica.bandiera()))):
        f.pannello(x, 17, 34, 108, (58, 52, 72), raggio=4, spessore=4, luce=1.15)
        for i, simbolo in enumerate(simboli):
            f.icona(simbolo, x + 17, 36 + i * 34, 22)
    f.pannello(43, 17, 90, 108, (66, 120, 52), raggio=4, spessore=4, luce=1.2)
    f.pieno(47, 21, 82, 78, tinta((34, 31, 41), 1), 3)
    f.icona(grafica.blocco_erba(), 88, 49, 46)
    f.testo('SMP', 88, 79, 5, colore=(255, 214, 80))
    f.pannello(49, 102, 78, 19, ARANCIO, raggio=3, spessore=4)
    f.testo('ENTRA', 88, 106, 3)
    return f.img

def principale(slot, logo):
    """Il menu /menu (cinque righe): si disegna solo la parte della cassa."""
    f = Foglio(108, 20)
    f.pieno(0, 0, 176, 112, NERO, 3)
    f.pieno(1, 1, 174, 112, tinta(GRIGIO, 1.3), 2)
    f.pieno(2, 2, 173, 112, tinta(GRIGIO, .72), 2)
    f.pieno(2, 2, 172, 112, tinta(GRIGIO, 1), 2)
    f.pieno(5, 15, 166, 93, NERO, 3)
    f.pieno(6, 16, 164, 91, tinta(SCURO, 1), 2)
    for s in slot:
        f.cella(7 + s % 9 * 18, 17 + s // 9 * 18, (74, 68, 90))
    # le colonne ai lati restano libere: due fasce lisce
    for x in (9, 153):
        f.pannello(x, 35, 14, 72, (58, 52, 72), raggio=4, spessore=3, luce=1.15)
    f.pannello(44, -9, 88, 22, (126, 124, 136), raggio=6)
    f.testo('MENU', 88, -3.5, 3)
    f.pieno(-4, 8, 4, 94, NERO, 1)
    f.pieno(-3, 8, 2, 93, tinta(ORO, 1))
    stemma = logo(56)
    f.immagine(stemma, 12 - stemma.width / (2 * K), -4)
    # sotto l'ultima riga comincia l'inventario del gioco
    return f.img.crop((0, 0, f.img.width, f.p(0, 107)[1]))

MENU = [('menu_pass', 0xE210, pass_principale), ('menu_livelli', 0xE214, pass_livelli),
        ('menu_giornaliero', 0xE218, giornaliero), ('menu_missioni', 0xE21C, missioni),
        ('menu_premi', 0xE220, premi), ('menu_vip', 0xE224, menu_vip),
        ('menu_case', 0xE228, menu_case), ('menu_modalita', 0xE22C, menu_modalita)]
CODICE_PRINCIPALE = 0xE230

def tessere(img, righe):
    """Divide il disegno in due colonne (e una o due righe), nell'ordine di lettura."""
    meta = img.height // righe
    for r in range(righe):
        for c in range(2):
            pezzo = img.crop((c * 192, r * meta, c * 192 + 192, (r + 1) * meta))
            # un punto quasi invisibile nell'ultima colonna: il gioco misura la larghezza da lì
            if pezzo.getpixel((191, 0))[3] == 0:
                pezzo.putpixel((191, 0), (0, 0, 0, 1))
            yield pezzo

# ---------------- le icone degli oggetti ----------------

def piccone():
    return [grafica.poli(grafica.LEGNO, (9, 43), (5, 39), (28, 16), (32, 20)),
            grafica.poli((110, 226, 222), (8, 12), (20, 6), (34, 8), (42, 16), (43, 28), (37, 40), (34, 27),
                         (30, 20), (21, 15))]

def spiga():
    forme = [grafica.poli(grafica.VERDE, (20, 46), (23, 20), (27, 20), (28, 46))]
    for x, y in ((24, 6), (15, 13), (33, 13), (15, 24), (33, 24)):
        forme.append(grafica.ovale(grafica.ORO, x - 7, y - 4, x + 7, y + 10))
    return forme

def pesce():
    return [grafica.poli((255, 150, 60), (30, 24), (46, 10), (42, 24), (46, 38)),
            grafica.ovale((82, 176, 236), 3, 11, 37, 37),
            grafica.ovale(grafica.BIANCO, 9, 17, 18, 26), grafica.ovale((20, 20, 30), 11, 19, 15, 23, contorno=False)]

def regalo_pronto(carta, nastro):
    return grafica.regalo(carta, nastro) + [grafica.stella((255, 244, 150), 37, 12, 11, 4.5)]

ICONE = {
    'spunta': grafica.spunta(), 'lucchetto': grafica.lucchetto(),
    'regalo': regalo_pronto(grafica.ROSSO, grafica.ORO),
    'regalo_premium': regalo_pronto(grafica.VIOLA, grafica.ORO),
    'regalo_chiuso': grafica.regalo((118, 114, 130), (170, 168, 184)),
    'fiamma': grafica.fiamma(), 'stella': grafica.stellina(),
    'avanti': grafica.freccia(destra=True), 'prima': grafica.freccia(),
    'casa': grafica.casa(), 'casa_nether': grafica.casa((124, 30, 40), (110, 66, 66), (56, 24, 30), (255, 150, 60)),
    'casa_end': grafica.casa((150, 86, 200), (226, 224, 170), (84, 48, 120), (60, 40, 90)),
    'casa_libera': grafica.casa_libera(), 'casa_chiusa': grafica.casa_chiusa(),
}
MISSIONI = {'rompi': piccone(), 'raccogli': spiga(), 'uccidi': grafica.spada(), 'pesca': pesce(),
            'minuti': grafica.orologio(), 'fatta': grafica.spunta()}

def numero(n, raggiunto):
    """La casella di un livello del pass: verde se raggiunto."""
    f = Foglio(16, 0)
    f.img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    f.d = ImageDraw.Draw(f.img)
    f.pannello(-OX, 0, 16, 16, VERDE if raggiunto else (112, 108, 126), raggio=4, spessore=3)
    testo = str(n)
    f.testo(testo, 8 - OX + .5, 4, 2 if len(testo) > 1 else 3 if raggiunto else 3)
    return f.img

def oggetti(salva, scrivi_json, risorse):
    def scrivi(nome, img, grande=False):
        salva(img, 'westsmp', 'textures', 'item', nome + '.png')
        modello = {"parent": "minecraft:item/generated", "textures": {"layer0": f"westsmp:item/{nome}"}}
        voce = {"model": {"type": "minecraft:model", "model": f"westsmp:item/{nome}"}}
        if grande:
            # sta sullo slot in alto a sinistra di una scheda 2x2 e arriva al suo centro
            modello["display"] = {"gui": {"translation": [9, -9, 0], "scale": [1.75, 1.75, 1]}}
            voce["oversized_in_gui"] = True
        scrivi_json(os.path.join(risorse, 'models', 'item', nome + '.json'), modello)
        scrivi_json(os.path.join(risorse, 'items', nome + '.json'), voce)

    def quadrata(forme, lato):
        img = Image.new('RGBA', (lato, lato), (0, 0, 0, 0))
        disegno = grafica.disegna(forme, lato - 2, bordo=1)
        img.alpha_composite(disegno, ((lato - disegno.width) // 2, (lato - disegno.height) // 2))
        return img

    for nome, forme in ICONE.items():
        scrivi('icona_' + nome, quadrata(forme, 32))
    for nome, forme in MISSIONI.items():
        scrivi('missione_' + nome, quadrata(forme, 56), grande=True)
    for n in range(1, NUMERI + 1):
        scrivi(f'livello_{n}_si', numero(n, True))
        scrivi(f'livello_{n}_no', numero(n, False))

# ---------------- tutto ----------------

def genera(grandi, salva, scrivi_json, risorse, slot_menu, logo):
    """Salva texture e modelli; restituisce i caratteri da aggiungere al font westsmp:gui."""
    prepara(grandi)
    caratteri = [{"type": "space", "advances": {
        # a sinistra fino al bordo del disegno; tessera accanto; capo riga
        chr(0xF810): -16, chr(0xF801): -1, chr(0xF8C1): -193}}]

    def aggiungi(nome, img, codice, righe, ascesa):
        alto = img.height // righe // K
        for i, pezzo in enumerate(tessere(img, righe)):
            salva(pezzo, 'westsmp', 'textures', 'font', f'{nome}_{i}.png')
            caratteri.append({"type": "bitmap", "file": f"westsmp:font/{nome}_{i}.png", "height": alto,
                              "ascent": ascesa - i // 2 * alto, "chars": [chr(codice + i)]})

    for nome, codice, disegno in MENU:
        # il titolo sta a y 6 e la sua linea di base 7 pixel sotto: 13, più quanto sporge sopra
        aggiungi(nome, disegno(), codice, 2, 13 + 24)
    aggiungi('menu_principale', principale(slot_menu, logo), CODICE_PRINCIPALE, 1, 13 + 20)

    # l'oggetto invisibile dei pulsanti grandi
    scrivi_json(os.path.join(risorse, 'items', 'vuoto.json'), {"model": {"type": "minecraft:empty"}})
    oggetti(salva, scrivi_json, risorse)
    salva(cartellone.texture(), 'westsmp', 'textures', 'item', 'cartellone_vip.png')
    scrivi_json(os.path.join(risorse, 'models', 'item', 'cartellone_vip.json'), cartellone.modello())
    scrivi_json(os.path.join(risorse, 'items', 'cartellone_vip.json'),
                {"model": {"type": "minecraft:model", "model": "westsmp:item/cartellone_vip"}})
    return caratteri
