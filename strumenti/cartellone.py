"""Il tabellone VIP della lobby: 960x576 (15x9 blocchi), una scheda per ogni rango in vendita.

Nomi, prezzi e vantaggi sono presi dal config di WestRanghi: se li cambi,
rigenera la pack con  python strumenti/genera_pack.py
"""
import os, re
from PIL import Image, ImageDraw, ImageFilter, ImageFont

QUI = os.path.dirname(os.path.abspath(__file__))
CONFIG = os.path.join(QUI, '..', 'plugin', 'WestRanghi', 'src', 'main', 'resources', 'config.yml')
LARGO, ALTO = 960, 576
# si disegna al doppio e si rimpicciolisce alla fine: i bordi restano morbidi
K = 2
PACCHETTI = ('vip', 'westside', 'infernal')
# per ogni rango: cielo della scheda in alto e in basso, colore di richiamo
TINTE = {'vip': ((255, 205, 52), (196, 104, 0), (255, 198, 41)),
         'westside': ((226, 142, 84), (104, 48, 30), (238, 152, 92)),
         'infernal': ((255, 84, 52), (108, 8, 38), (255, 82, 62))}
FONDO, SCHEDA = (13, 15, 24), (24, 27, 40)

def leggi_pacchetti():
    """vip.pacchetti del config: {id: {nome, prezzo, vantaggi}}. Basta la struttura di quel file."""
    testo = open(CONFIG, encoding='utf-8').read()
    letti = {}
    for chiave in PACCHETTI:
        blocco = re.search(r'\n    %s:\n((?:      .*\n|\s*\n)+)' % chiave, testo)
        if not blocco:
            raise SystemExit('Nel config di WestRanghi manca vip.pacchetti.' + chiave)
        corpo = blocco.group(1)
        def voce(campo, altrimenti):
            trovato = re.search(r'^      %s: *"([^"]*)"' % campo, corpo, re.M)
            return trovato.group(1) if trovato else altrimenti
        letti[chiave] = {'nome': voce('nome', chiave.upper()), 'prezzo': voce('prezzo', '?'),
                         'vantaggi': re.findall(r'^        - "([^"]*)"', corpo, re.M)}
    return letti

def font(dimensione, peso='ExtraBold'):
    return ImageFont.truetype(os.path.join(QUI, 'caratteri', f'Montserrat-{peso}.ttf'), round(dimensione * K))

def che_sta(testo, dimensione, largo, peso='ExtraBold'):
    """Il carattere più grande (fino a 'dimensione') con cui il testo sta nella larghezza."""
    f = font(dimensione, peso)
    while f.getlength(testo) > largo * K and dimensione > 9:
        dimensione -= .5
        f = font(dimensione, peso)
    return f

def p(*valori):
    return [round(v * K) for v in valori]

def sfumatura(w, h, alto, basso):
    striscia = Image.new('RGB', (1, h))
    for y in range(h):
        t = y / max(1, h - 1)
        striscia.putpixel((0, y), tuple(round(a + (b - a) * t) for a, b in zip(alto, basso)))
    return striscia.resize((w, h)).convert('RGBA')

def alone(img, forma, colore, sfoca):
    """Una macchia di luce morbida: forma è un'ellisse in coordinate del tabellone."""
    velo = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(velo).ellipse(p(*forma), fill=colore)
    img.alpha_composite(velo.filter(ImageFilter.GaussianBlur(sfoca * K)))

def testata(chiave, larga, alta):
    """La parte alta della scheda: colore del rango, raggi dietro la testa e il personaggio."""
    sopra, sotto, _ = TINTE[chiave]
    img = sfumatura(larga * K, alta * K, sopra, sotto)
    raggi = Image.new('RGBA', img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(raggi)
    cx, cy = larga * K / 2, 62 * K
    for g in range(0, 360, 24):
        d.pieslice([cx - 420 * K, cy - 420 * K, cx + 420 * K, cy + 420 * K], g, g + 11, fill=(255, 255, 255, 24))
    img.alpha_composite(raggi)
    alone(img, (larga / 2 - 80, -20, larga / 2 + 80, 140), (255, 255, 255, 105), 30)
    # il personaggio a mezzo busto, con la sua ombra
    pg = Image.open(os.path.join(QUI, 'immagini', f'pg_{chiave}.png')).convert('RGBA')
    scala = 262 * K / 872
    pg = pg.resize((round(pg.width * scala), round(pg.height * scala)), Image.LANCZOS)
    # cappello e corna sono più alti della corona: ognuno parte dalla sua quota
    x, y = (larga * K - pg.width) // 2, (alta - {'vip': 158, 'westside': 166, 'infernal': 168}[chiave]) * K
    ombra = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ombra.paste((20, 0, 10, 150), (x + 9 * K, y + 6 * K), pg.getchannel('A'))
    img.alpha_composite(ombra.filter(ImageFilter.GaussianBlur(7 * K)))
    # un filo di luce attorno, perché si stacchi anche dai colori scuri
    luce = Image.new('RGBA', img.size, (0, 0, 0, 0))
    luce.paste((255, 236, 200, 150), (x, y), pg.getchannel('A'))
    img.alpha_composite(luce.filter(ImageFilter.GaussianBlur(5 * K)))
    strato = Image.new('RGBA', img.size, (0, 0, 0, 0))
    strato.paste(pg, (x, y), pg.getchannel('A'))
    img.alpha_composite(strato)
    # sfuma nel colore della scheda
    velo = Image.new('L', img.size, 0)
    d = ImageDraw.Draw(velo)
    inizio = (alta - 44) * K
    for riga in range(inizio, alta * K):
        d.line([(0, riga), (larga * K, riga)], fill=round(255 * ((riga - inizio) / (alta * K - 1 - inizio)) ** 1.4))
    img.paste(Image.new('RGBA', img.size, SCHEDA + (255,)), (0, 0), velo)
    return img

def scheda(img, chiave, dati, x, y, w, h, passo):
    richiamo = TINTE[chiave][2]
    alone(img, (x + 10, y + h - 90, x + w - 10, y + h + 50), richiamo + (70,), 28)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle(p(x, y, x + w, y + h), 20 * K, fill=SCHEDA + (255,))

    alta = 184
    sopra = testata(chiave, w, alta)
    sagoma = Image.new('L', sopra.size, 0)
    ImageDraw.Draw(sagoma).rounded_rectangle([0, 0, sopra.width - 1, sopra.height + 40 * K], 20 * K, fill=255)
    img.paste(sopra, tuple(p(x, y)), sagoma)

    d = ImageDraw.Draw(img)
    # nome a sinistra, prezzo in un'etichetta a destra
    prezzo = font(27)
    largo_prezzo = prezzo.getlength(dati['prezzo']) / K + 24
    riga = y + alta + 14
    nome = che_sta(dati['nome'], 33, w - largo_prezzo - 46)
    d.text(p(x + 18, riga), dati['nome'], font=nome, anchor='lm', fill=(255, 255, 255, 255))
    targa = (x + w - 14 - largo_prezzo, riga - 20, x + w - 14, riga + 20)
    d.rounded_rectangle(p(*targa), 12 * K, fill=richiamo + (255,))
    d.text(p((targa[0] + targa[2]) / 2, riga), dati['prezzo'], font=prezzo, anchor='mm', fill=(22, 14, 18, 255))

    linea = y + alta + 44
    d.rounded_rectangle(p(x + 18, linea, x + w - 18, linea + 2), K, fill=(52, 57, 78, 255))

    cy = linea + 10 + passo / 2
    for testo in dati['vantaggi']:
        in_risalto = testo.startswith(('Kit ', 'Tutto ', 'Pass '))
        d.rounded_rectangle(p(x + 19, cy - 4, x + 27, cy + 4), 2 * K, fill=richiamo + (255,))
        f = che_sta(testo, min(19, passo - 8), w - 52, 'ExtraBold' if in_risalto else 'Bold')
        d.text(p(x + 37, cy), testo, font=f, anchor='lm',
               fill=(255, 255, 255, 255) if in_risalto else (196, 202, 222, 255))
        cy += passo

    # bordo sottile del colore del rango, sopra a tutto
    bordo = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(bordo).rounded_rectangle(p(x, y, x + w, y + h), 20 * K, outline=richiamo + (200,), width=2 * K)
    img.alpha_composite(bordo)

def manifesto():
    pacchetti = leggi_pacchetti()
    img = sfumatura(LARGO * K, ALTO * K, (23, 26, 42), FONDO)
    for i, chiave in enumerate(PACCHETTI):
        alone(img, (i * 320 + 30, -70, i * 320 + 290, 90), TINTE[chiave][2] + (60,), 40)
    d = ImageDraw.Draw(img)

    # testata: titolo a sinistra, come si compra a destra
    d.text(p(22, 38), 'NEGOZIO VIP', font=font(36), anchor='lm', fill=(255, 255, 255, 255))
    f_bottone, f_testo = font(22), font(19, 'Bold')
    comando = '/vip'
    largo = f_bottone.getlength(comando) / K + 34
    d.rounded_rectangle(p(LARGO - 22 - largo, 18, LARGO - 22, 58), 13 * K, fill=(255, 255, 255, 255))
    d.text(p(LARGO - 22 - largo / 2, 38), comando, font=f_bottone, anchor='mm', fill=(17, 19, 30, 255))
    d.text(p(LARGO - 34 - largo, 38), 'Per comprare scrivi in chat', font=f_testo, anchor='rm',
           fill=(188, 195, 218, 255))

    # stessa dimensione nelle tre schede: decide quella con più righe
    y, h, margine, spazio = 74, 484, 18, 15
    w = (LARGO - margine * 2 - spazio * 2) // 3
    passo = min(30, 228 / max(1, *(len(v['vantaggi']) for v in pacchetti.values())))
    for i, chiave in enumerate(PACCHETTI):
        scheda(img, chiave, pacchetti[chiave], margine + i * (w + spazio), y, w, h, passo)
    return img.resize((LARGO, ALTO), Image.LANCZOS)

def texture():
    """La texture quadrata del modello: il tabellone in alto, il resto trasparente."""
    foglio = Image.new('RGBA', (1024, 1024), (0, 0, 0, 0))
    foglio.paste(manifesto(), (0, 0))
    return foglio

def modello():
    # 960x576 su 1024: in unità di texture 15 x 9. Il modello è largo 15 unità e alto 9
    # e il plugin lo ingrandisce di 16: un'unità diventa un blocco.
    faccia = {"uv": [0, 0, 15, 9], "texture": "#disegno"}
    return {"textures": {"disegno": "westsmp:item/cartellone_vip", "particle": "westsmp:item/cartellone_vip"},
            "elements": [{"from": [0.5, 3.5, 7.95], "to": [15.5, 12.5, 8.05], "shade": False,
                          "faces": {"north": faccia, "south": faccia}}]}
