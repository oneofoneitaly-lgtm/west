"""Genera il resource pack WestSMP. Uso: python genera_pack.py (richiede Pillow)."""
import json, math, os, random, shutil, zipfile
from PIL import Image, ImageDraw

RADICE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
PACK = os.path.join(RADICE, 'pack')

LETTERE = {
 'A':".#./#.#/###/#.#/#.#",'B':"##./#.#/##./#.#/##.",'C':".##/#../#../#../.##",'D':"##./#.#/#.#/#.#/##.",
 'E':"###/#../##./#../###",'F':"###/#../##./#../#..",'G':".##/#../#.#/#.#/.##",'H':"#.#/#.#/###/#.#/#.#",
 'I':"###/.#./.#./.#./###",'L':"#../#../#../#../###",'M':"#...#/##.##/#.#.#/#...#/#...#",
 'N':"#..#/##.#/#.##/#..#/#..#",'O':".#./#.#/#.#/#.#/.#.",'P':"##./#.#/##./#../#..",'R':"##./#.#/##./#.#/#.#",
 'S':".##/#../.#./..#/##.",'T':"###/.#./.#./.#./.#.",'U':"#.#/#.#/#.#/#.#/###",'V':"#.#/#.#/#.#/#.#/.#.",
 'W':"#...#/#...#/#.#.#/##.##/#...#",'Y':"#.#/#.#/.#./.#./.#.",'.':"./././.#".replace('./././.#','././././#'),
}

# ---------------- taghette ----------------
# gruppo, scritta, colore, codice carattere
RANGHI = [
 ('default','MEMBRO',(150,150,160),0xE001),
 ('vip','VIP',(246,194,36),0xE002),
 ('westside','WESTSIDE',(186,116,62),0xE003),
 ('infernal','INFERNAL',(232,88,26),0xE004),
 ('media','MEDIA',(226,80,178),0xE005),
 ('youtuber','YOUTUBER',(214,34,56),0xE006),
 ('partner','PARTNER',(124,88,226),0xE007),
 ('helper','HELPER',(62,188,70),0xE008),
 ('srhelper','SRHELPER',(30,150,106),0xE009),
 ('mod','MOD',(60,150,238),0xE00A),
 ('srmod','SRMOD',(40,90,208),0xE00B),
 ('admin','ADMIN',(230,50,52),0xE00C),
 ('sradmin','SRADMIN',(170,22,34),0xE00D),
 ('manager','MANAGER',(38,196,208),0xE00E),
 ('owner','OWNER',(246,150,20),0xE00F),
 ('founder','FOUNDER',(166,38,220),0xE010),
]

# lettere 5x7 delle taghette
GRANDI = {
 'A':".###./#...#/#...#/#####/#...#/#...#/#...#",
 'B':"####./#...#/#...#/####./#...#/#...#/####.",
 'D':"####./#...#/#...#/#...#/#...#/#...#/####.",
 'E':"#####/#..../#..../####./#..../#..../#####",
 'F':"#####/#..../#..../####./#..../#..../#....",
 'G':".####/#..../#..../#.###/#...#/#...#/.###.",
 'H':"#...#/#...#/#...#/#####/#...#/#...#/#...#",
 'I':"###/.#./.#./.#./.#./.#./###",
 'L':"#..../#..../#..../#..../#..../#..../#####",
 'M':"#...#/##.##/#.#.#/#.#.#/#...#/#...#/#...#",
 'N':"#...#/##..#/##..#/#.#.#/#..##/#..##/#...#",
 'O':".###./#...#/#...#/#...#/#...#/#...#/.###.",
 'P':"####./#...#/#...#/####./#..../#..../#....",
 'R':"####./#...#/#...#/####./#.#../#..#./#...#",
 'S':".####/#..../#..../.###./....#/....#/####.",
 'T':"#####/..#../..#../..#../..#../..#../..#..",
 'U':"#...#/#...#/#...#/#...#/#...#/#...#/.###.",
 'V':"#...#/#...#/#...#/#...#/#...#/.#.#./..#..",
 'W':"#...#/#...#/#...#/#.#.#/#.#.#/##.##/#...#",
 'Y':"#...#/#...#/.#.#./..#../..#../..#../..#..",
}

BIANCO, NERO_TAG = (255, 255, 255), (22, 15, 19)

# gruppo: (tavolozza, disegno 8x8)
EMBLEMI = {
 'default': ({'a': BIANCO}, "..aaaa../..aaaa../..aaaa../...aa.../.aaaaaa./aaaaaaaa/aaaaaaaa/........"),
 'vip': ({'a': BIANCO, 'b': (255,240,140), 'c': (255,196,30)},
         "...b..../...bb.../..bab.c./bbaaabbc/.bbabbc./..bbc.../...bc.c./...c...."),
 'westside': ({'a': (200,134,72), 'b': (120,70,34), 'c': (255,210,70)},
         "......../..aaaa../..aaaa../..aaaa../..cccc../aaaaaaaa/.bbbbbb./........"),
 'infernal': ({'a': (255,120,20), 'b': (255,214,50), 'c': (255,246,180)},
         "...a..../...aa.../..aaa.a./.aaaaaa./.aabbaa./aabbbbaa/.abccba./..bbbb.."),
 'media': ({'a': (235,238,248), 'b': (70,76,96), 'c': (90,200,255)},
         "......../.bb...../aaaaaaaa/aaabbaaa/aabccbaa/aabccbaa/aaabbaaa/........"),
 'youtuber': ({'a': BIANCO, 'b': (205,207,221)},
         ".aa...../.aaaa.../.aaaaaa./.aaaaaaa/.aaaaaab/.aaaab../.bb...../........"),
 'partner': ({'a': (255,240,120), 'b': (255,205,30)},
         "....aaa./...aaa../..aaa.../.aaaaaa./...bbb../..bbb.../.bbb..../.b......"),
 'helper': ({'a': (240,56,66), 'b': (170,24,44), 'c': (255,190,196)},
         "......../.aa..aa./acaaaaaa/acaaaaaa/aaaaaaab/.aaaaab./..aaab../...ab..."),
 'srhelper': ({'a': BIANCO, 'b': (236,52,62)},
         "..aaaa../..abba../aaabbaaa/abbbbbba/abbbbbba/aaabbaaa/..abba../..aaaa.."),
 'mod': ({'a': (170,178,196), 'b': (110,118,140), 'c': (160,104,56)},
         "..aaaaa./.aaaaaab/.aabbbbb/...cc.../...cc.../...cc.../...cc.../...cc..."),
 'srmod': ({'a': BIANCO, 'b': (196,150,70), 'c': (126,82,36)},
         "aaaaaaaa/abbbbbba/abbaabca/abaaaaca/abbaacca/.abbcca./..acca../...aa..."),
 'admin': ({'a': (150,235,250), 'b': BIANCO, 'c': (150,100,50)},
         "......bb/.....bba/....bba./c..bba../ccbba.../.cca..../.ccc..../c..cc..."),
 'sradmin': ({'a': (255,220,40), 'b': (232,160,10), 'c': (255,246,150)},
         "...cc.../...aa.../..aaaa../aacaaaaa/.aaaaab./..aaab../.aab.bb./.bb...b."),
 'manager': ({'a': (235,238,248), 'b': (160,168,190)},
         "...aa.../.a.aa.a./..aaaa../aaa..aaa/aaa..bbb/..bbbb../.b.bb.b./...bb..."),
 'owner': ({'a': (255,222,50), 'b': (222,150,10), 'c': (236,52,62)},
         "......../a..aa..a/aa.aa.aa/aaaaaaaa/aacaacaa/aaaaaaaa/bbbbbbbb/........"),
 'founder': ({'a': (180,246,255), 'b': (80,214,245), 'c': (36,140,205)},
         ".aaaabb./aabbbbbc/aabbbbbc/abbbbbcc/.bbbbcc./..bbcc../...cc.../........"),
}

def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))

def matrice(testo):
    return testo.split('/')

def disegna(img, righe, x, y, colore, scala=1):
    d = ImageDraw.Draw(img)
    for r, riga in enumerate(righe):
        for c, ch in enumerate(riga):
            if ch == '#':
                col = colore(r) if callable(colore) else colore
                d.rectangle([x+c*scala, y+r*scala, x+c*scala+scala-1, y+r*scala+scala-1], fill=col)

def larghezza(parola):
    return sum(len(matrice(LETTERE[l])[0]) + 1 for l in parola) - 1

def scrivi(img, parola, x, y, colore, scala=1):
    for l in parola:
        m = matrice(LETTERE[l])
        disegna(img, m, x, y, colore, scala)
        x += (len(m[0]) + 1) * scala
    return x

def tinta(colore, fattore):
    return tuple(max(0, min(255, round(v * fattore))) for v in colore) + (255,)

def alone(img, punti, raggio, quadrato=True):
    """Bordo scuro attorno a un insieme di pixel."""
    for px, py in punti:
        for dx in range(-raggio, raggio+1):
            for dy in range(-raggio, raggio+1):
                if not quadrato and abs(dx) + abs(dy) > raggio:
                    continue
                if 0 <= px+dx < img.width and 0 <= py+dy < img.height:
                    img.putpixel((px+dx, py+dy), NERO_TAG + (255,))

# rombo che unisce icona e targa: riga -> tratti (da, a, tono)
ROMBO = {8: [(26,27,'l')], 9: [(25,25,'l'),(26,27,'w'),(28,28,'b')], 10: [(25,25,'l'),(26,27,'w'),(28,28,'b')],
         11: [(23,24,'l'),(25,25,'w'),(26,27,'l'),(28,30,'b')],
         12: [(22,22,'l'),(23,24,'w'),(25,27,'l'),(28,31,'b')], 13: [(22,22,'l'),(23,24,'w'),(25,27,'l'),(28,31,'b')],
         14: [(23,30,'b')], 15: [(25,28,'b')], 16: [(25,28,'b')], 17: [(26,27,'b')]}

TRATTI = [(6,1), (9,6), (17,2), (21,4)]   # trattini decorativi: (inizio, lunghezza)

def taghetta(gruppo, scritta, colore):
    """Riquadro con icona, rombo e targa col nome: 156x26 pixel (+1 riga vuota)."""
    larg, alt = 156, 26
    img = Image.new('RGBA', (larg, alt + 1), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    nero, bordo = NERO_TAG + (255,), tinta(colore, .68)

    # riquadro dell'icona
    d.rectangle([0, 0, 25, 25], fill=nero)
    d.rectangle([1, 1, 24, 24], fill=bordo)
    d.line([(1, 1), (24, 1)], fill=tinta(colore, 1.3))
    for x in range(3, 23):
        for y in range(3, 23):
            riga = x == 3 or y == 3 or ((x + y) // 2) % 5 == 0
            img.putpixel((x, y), tinta(colore, .57 if riga else .46))

    # targa
    sx, dx = 30, larg - 1
    d.rectangle([sx, 0, dx, 25], fill=nero)
    d.rectangle([sx+1, 1, dx-1, 24], fill=bordo)
    for x, y in [(sx+1, 1), (sx+1, 24), (dx-1, 1), (dx-1, 24)]:
        img.putpixel((x, y), nero)
    a, b = sx + 3, dx - 3
    d.rectangle([a, 3, b, 3], fill=tinta(colore, 1.3))
    d.rectangle([a, 4, b, 7], fill=tinta(colore, 1.13))
    d.rectangle([a, 8, b, 18], fill=tinta(colore, 1))
    d.rectangle([a, 19, b, 22], fill=tinta(colore, .85))
    for inizio, lungo in TRATTI:
        for x0 in (a + inizio - 3, b - inizio + 4 - lungo):
            d.rectangle([x0, 5, x0+lungo-1, 5], fill=tinta(colore, 1.34))
            d.rectangle([x0, 20, x0+lungo-1, 20], fill=tinta(colore, .72))

    # scritta grande con contorno
    lettere = [matrice(GRANDI[l]) for l in scritta]
    ampiezza = sum(len(m[0])*2 + 2 for m in lettere) - 2
    x = sx + (larg - sx - ampiezza) // 2
    punti = {}
    for m in lettere:
        for r, riga in enumerate(m):
            for c, ch in enumerate(riga):
                if ch == '#':
                    for px in (0, 1):
                        for py in (0, 1):
                            y = 6 + r*2 + py
                            punti[(x + c*2 + px, y)] = BIANCO if y < 13 else (235,238,248) if y < 17 else (205,207,221)
        x += len(m[0])*2 + 2
    alone(img, punti, 2)
    for p, c in punti.items():
        img.putpixel(p, c + (255,))

    # icona
    tavolozza, disegno = EMBLEMI[gruppo]
    punti = {}
    for r, riga in enumerate(matrice(disegno)):
        for c, ch in enumerate(riga):
            if ch != '.':
                for px in (0, 1):
                    for py in (0, 1):
                        punti[(5 + c*2 + px, 5 + r*2 + py)] = tavolozza[ch]
    alone(img, punti, 2)
    for p, c in punti.items():
        img.putpixel(p, c + (255,))

    # rombo
    toni = {'w': BIANCO + (255,), 'l': tinta(mix(colore, BIANCO, .45), 1), 'b': tinta(colore, 1)}
    pixel = {(x, y): toni[t] for y, tratti in ROMBO.items() for da, a_, t in tratti for x in range(da, a_+1)}
    alone(img, pixel, 1, quadrato=False)
    for p, c in pixel.items():
        img.putpixel(p, c)
    return img

def contorno(img, colore):
    sorgente = img.copy()
    for x in range(img.width):
        for y in range(img.height):
            if sorgente.getpixel((x, y))[3]:
                continue
            if any(0 <= x+dx < img.width and 0 <= y+dy < img.height and sorgente.getpixel((x+dx, y+dy))[3]
                   for dx in (-1, 0, 1) for dy in (-1, 0, 1)):
                img.putpixel((x, y), colore)
    return img

SCURO = (48, 22, 12, 255)

def logo_grande():
    s = 3
    ow, os_ = larghezza('WEST') * s, larghezza('SMP') * s
    w = ow + 7 + os_ + 6
    img = Image.new('RGBA', (w, 24), (0, 0, 0, 0))
    scrivi(img, 'WEST', 2, 7, lambda r: mix((255, 222, 110), (232, 92, 16), r/4) + (255,), s)
    scrivi(img, 'SMP', 2 + ow + 7, 7, lambda r: mix((255, 255, 255), (196, 180, 160), r/4) + (255,), s)
    # cappello sopra la W
    d = ImageDraw.Draw(img)
    d.rectangle([5, 1, 13, 4], fill=(150, 84, 38, 255))
    d.rectangle([5, 4, 13, 4], fill=(70, 34, 16, 255))
    d.rectangle([1, 5, 17, 6], fill=(176, 104, 50, 255))
    return contorno(img, SCURO)

def logo_piccolo():
    w = larghezza('WEST') + 3 + larghezza('SMP') + 4
    img = Image.new('RGBA', (w, 9), (0, 0, 0, 0))
    scrivi(img, 'WEST', 2, 2, lambda r: mix((255, 222, 110), (240, 100, 20), r/4) + (255,))
    scrivi(img, 'SMP', 2 + larghezza('WEST') + 3, 2, (255, 255, 255, 255))
    return contorno(img, SCURO)

ICONE = [
 # nome, codice, tavolozza, disegno 8x8
 ('nome',0xE110,{'a':(255,205,150),'b':(220,120,50)},"..aaaa../..aaaa../..aaaa../...aa.../.bbbbbb./bbbbbbbb/bbbbbbbb/........"),
 ('rango',0xE111,{'a':(255,215,60),'b':(205,130,10)},"...aa.../...aa.../aaaaaaaa/.aaaaaa./..aaaa../.aabbaa./.bb..bb./........"),
 ('soldi',0xE112,{'a':(255,220,70),'b':(190,125,10),'c':(255,250,200)},"..bbbb../.baaaab./bacbbaab/bacbaaab/baabbcab/baaabcab/.babbab./..bbbb.."),
 ('uccisioni',0xE113,{'a':(225,235,245),'b':(140,90,45),'c':(255,190,50)},"......aa/.....aaa/....aaa./c..aaa../.caaa.../..ca..../.b.c..../b...c..."),
 ('morti',0xE114,{'a':(235,232,220),'b':(60,40,40)},".aaaaaa./aaaaaaaa/abbaabba/abbaabba/aaabbaaa/.aaaaaa./..abab../........"),
 ('tempo',0xE115,{'a':(250,250,250),'b':(90,160,230),'c':(40,40,60)},"..bbbb../.baacab./baaacaab/baaacaab/baaaccab/baaaaaab/.baaaab./..bbbb.."),
 ('online',0xE116,{'a':(120,230,110),'b':(60,160,70)},".aa...../.aa..bb./.....bb./aaaa..../aaaa.bbb/aaaa.bbb/aaaa.bbb/........"),
 ('ping',0xE117,{'a':(110,230,110)},"......aa/......aa/....a.aa/....a.aa/..a.a.aa/..a.a.aa/a.a.a.aa/a.a.a.aa"),
]

def icona(tavolozza, disegno):
    img = Image.new('RGBA', (8, 8), (0, 0, 0, 0))
    for y, riga in enumerate(matrice(disegno)):
        for x, ch in enumerate(riga):
            if ch != '.':
                img.putpixel((x, y), tavolozza[ch] + (255,))
    return img

# ---------------- inventari ----------------
CARTA = (224, 199, 154)

def pannello(img, w, h, basso=True):
    rnd = random.Random(7)
    for x in range(w):
        for y in range(h):
            bordo = min(x, w-1-x, y, (h-1-y) if basso else 999)
            angolo = min(x, w-1-x) + min(y, (h-1-y) if basso else 999)
            if angolo < 2:
                continue
            if bordo == 0 or angolo == 2:
                c = (40, 20, 10)
            elif bordo <= 3:
                c = [(176, 112, 58), (146, 88, 42), (112, 64, 30)][bordo-1]
                lungo = y if min(x, w-1-x) == bordo else x
                if lungo % 23 == 0: c = (80, 44, 20)
            elif bordo == 4:
                c = (176, 140, 98)
            else:
                n = rnd.choice([-3, 0, 0, 0, 3])
                c = tuple(v + n for v in CARTA)
            img.putpixel((x, y), c + (255,))
    # borchie negli angoli
    d = ImageDraw.Draw(img)
    for cx, cy in [(1, 1), (w-4, 1)] + ([(1, h-4), (w-4, h-4)] if basso else []):
        d.rectangle([cx, cy, cx+2, cy+2], fill=(120, 100, 80, 255))
        d.point((cx, cy), fill=(240, 220, 180, 255))

def casella(img, x, y, lato=18):
    d = ImageDraw.Draw(img)
    d.rectangle([x, y, x+lato-1, y+lato-1], fill=(178, 142, 100, 255))
    d.line([(x, y), (x+lato-2, y)], fill=(100, 66, 38, 255))
    d.line([(x, y), (x, y+lato-2)], fill=(100, 66, 38, 255))
    d.line([(x+1, y+lato-1), (x+lato-1, y+lato-1)], fill=(248, 232, 196, 255))
    d.line([(x+lato-1, y+1), (x+lato-1, y+lato-1)], fill=(248, 232, 196, 255))

def griglia(img, x, y, colonne, righe):
    for r in range(righe):
        for c in range(colonne):
            casella(img, x + c*18, y + r*18)

def inventario_giocatore(img, y):
    griglia(img, 7, y, 9, 3)
    griglia(img, 7, y+58, 9, 1)

def freccia(larg=22, alt=15, colore=(150, 112, 74, 255)):
    img = Image.new('RGBA', (larg, alt), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    meta = alt // 2
    punta = meta + 1
    d.rectangle([0, meta-2, larg-punta, meta+2], fill=colore)
    for i in range(punta):
        d.line([(larg-punta+i, meta-(punta-1-i)), (larg-punta+i, meta+(punta-1-i))], fill=colore)
    return img

def fiamma(chiara):
    forma = ["......#.......", ".....##.......", ".....###......", "....####......", "....#####..#..",
             "..#.######.#..", "..########.##.", ".#############", ".#############", "##############",
             "##############", ".############.", "..##########..", "....######...."]
    img = Image.new('RGBA', (14, 14), (0, 0, 0, 0))
    for y, riga in enumerate(forma):
        for x, ch in enumerate(riga):
            if ch == '#':
                c = mix((255, 70, 10), (255, 220, 60), y/13) if chiara else (150, 112, 74)
                img.putpixel((x, y), c + (255,))
    return img

def tela(h, basso=True):
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    pannello(img, 176, h)
    return img

def inventari():
    out = {}
    i = tela(166)
    griglia(i, 7, 7, 1, 4)
    casella(i, 76, 61)
    d = ImageDraw.Draw(i)
    # finestra del personaggio: tramonto nel west
    for y in range(8, 78):
        d.line([(26, y), (74, y)], fill=mix((52, 22, 66), (238, 130, 52), (y-8)/69) + (255,))
    d.ellipse([39, 46, 61, 68], fill=(255, 214, 120, 255))
    d.rectangle([26, 66, 74, 77], fill=(62, 30, 22, 255))
    d.rectangle([26, 57, 36, 66], fill=(62, 30, 22, 255))
    d.rectangle([66, 52, 68, 66], fill=(62, 30, 22, 255))
    d.rectangle([63, 55, 64, 60], fill=(62, 30, 22, 255)); d.rectangle([63, 59, 66, 60], fill=(62, 30, 22, 255))
    d.rectangle([25, 7, 75, 78], outline=(60, 32, 14, 255))
    griglia(i, 97, 17, 2, 2)
    casella(i, 153, 27)
    i.alpha_composite(freccia(16, 13), (134, 29))
    inventario_giocatore(i, 83)
    out['inventory'] = i

    c = tela(222)
    griglia(c, 7, 17, 9, 6)
    inventario_giocatore(c, 139)
    out['generic_54'] = c

    t = tela(166)
    griglia(t, 29, 16, 3, 3)
    casella(t, 119, 30, 26)
    t.alpha_composite(freccia(), (90, 35))
    inventario_giocatore(t, 83)
    out['crafting_table'] = t

    for nome in ('furnace', 'blast_furnace', 'smoker'):
        f = tela(166)
        casella(f, 55, 16); casella(f, 55, 52); casella(f, 111, 30, 26)
        f.alpha_composite(fiamma(False), (56, 36))
        f.alpha_composite(freccia(24, 16), (79, 34))
        inventario_giocatore(f, 83)
        out[nome] = f

    s = tela(167); griglia(s, 7, 17, 9, 3); inventario_giocatore(s, 83); out['shulker_box'] = s
    p = tela(166); griglia(p, 61, 16, 3, 3); inventario_giocatore(p, 83); out['dispenser'] = p
    h = tela(133); griglia(h, 43, 19, 5, 1); inventario_giocatore(h, 50); out['hopper'] = h
    return out

SLOT_MENU = [10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43]

def sfondo_menu():
    """Parte alta del menu /menu (5 righe): 176x107, sopra la texture della cassa."""
    img = Image.new('RGBA', (176, 107), (0, 0, 0, 0))
    pannello(img, 176, 107, basso=False)
    d = ImageDraw.Draw(img)
    # insegna in legno con il logo
    d.rectangle([24, 3, 151, 31], fill=(122, 72, 34, 255), outline=(48, 22, 12, 255))
    for y in (10, 17, 24):
        d.line([(25, y), (150, y)], fill=(98, 56, 26, 255))
    d.line([(25, 4), (150, 4)], fill=(180, 118, 62, 255))
    for x in (27, 147):
        for y in (6, 27):
            d.rectangle([x, y, x+1, y+1], fill=(225, 205, 165, 255))
    logo = logo_grande()
    img.alpha_composite(logo, ((176 - logo.width)//2, 5))
    for slot in SLOT_MENU:
        x, y = 7 + (slot % 9)*18, 17 + (slot//9)*18
        d.rectangle([x-1, y-1, x+18, y+18], outline=(196, 134, 36, 255))
        casella(img, x, y)
    verde, ombra = (74, 126, 62, 255), (46, 84, 42, 255)
    for bx in (8, 152):  # nelle due colonne laterali, libere da oggetti
        d.rectangle([bx+5, 40, bx+10, 98], fill=verde, outline=ombra)
        d.rectangle([bx, 54, bx+3, 70], fill=verde, outline=ombra); d.rectangle([bx+3, 67, bx+5, 70], fill=verde)
        d.rectangle([bx+12, 46, bx+15, 60], fill=verde, outline=ombra); d.rectangle([bx+10, 57, bx+12, 60], fill=verde)
        d.rectangle([bx, 98, bx+15, 101], fill=(176, 126, 72, 255))
    return img

# ---------------- casse e chiavi ----------------
# tipo: legno scuro/chiaro, metallo scuro/medio/chiaro, gemma scura/media/chiara
CASSE = {
 'comune': {'legno': [(112,70,36),(150,98,52),(182,126,70)], 'metallo': [(62,62,70),(112,114,124),(176,180,190)],
            'gemma': [(150,92,40),(214,150,66),(250,208,128)]},
 'raro':   {'legno': [(58,38,34),(82,54,46),(108,74,60)], 'metallo': [(24,66,128),(46,126,210),(140,208,255)],
            'gemma': [(20,130,150),(52,214,226),(196,255,255)]},
 'epico':  {'legno': [(52,26,78),(76,40,112),(104,60,148)], 'metallo': [(104,74,150),(172,142,214),(232,214,255)],
            'gemma': [(150,30,180),(226,84,240),(255,196,255)]},
 'leggendario': {'legno': [(46,14,16),(78,22,22),(112,36,30)], 'metallo': [(150,92,8),(232,170,28),(255,236,130)],
            'gemma': [(130,10,20),(226,36,46),(255,170,150)]},
}

def assi(col, lato=32):
    """Assi di legno orizzontali, con venature e giunture."""
    rnd = random.Random(sum(col[1]))
    img = Image.new('RGBA', (lato, lato))
    for y in range(lato):
        asse = y // 8
        base = mix(col[1], col[0] if asse % 2 else col[2], .28)
        for x in range(lato):
            c = base
            if y % 8 == 0: c = mix(col[0], (0, 0, 0), .45)
            elif y % 8 == 1: c = mix(base, col[2], .55)
            elif y % 8 == 7: c = mix(base, col[0], .7)
            n = rnd.choice([-6, -3, 0, 0, 0, 3, 6])
            img.putpixel((x, y), tuple(max(0, min(255, v + n)) for v in c) + (255,))
        for _ in range(2):
            if y % 8 in (3, 5):
                x0 = rnd.randrange(lato - 6)
                for x in range(x0, x0 + rnd.randrange(3, 7)):
                    img.putpixel((x, y), mix(base, col[0], .85) + (255,))
    d = ImageDraw.Draw(img)
    for asse in range(lato // 8):
        x = (asse * 13 + 5) % lato
        d.line([(x, asse*8 + 1), (x, asse*8 + 7)], fill=mix(col[0], (0, 0, 0), .3) + (255,))
    return img

def lamina(col, lato=16):
    """Metallo: bordo in rilievo e borchie."""
    img = Image.new('RGBA', (lato, lato))
    for x in range(lato):
        for y in range(lato):
            c = mix(col[1], col[2], .35) if (x + y) % 11 < 3 else col[1]
            if x == 0 or y == 0: c = col[2]
            if x == lato-1 or y == lato-1: c = col[0]
            img.putpixel((x, y), c + (255,))
    d = ImageDraw.Draw(img)
    for x, y in [(3, 3), (11, 3), (3, 11), (11, 11), (7, 7)]:
        d.rectangle([x, y, x+1, y+1], fill=col[0] + (255,))
        d.point((x, y), fill=col[2] + (255,))
    return img

def cristallo(col, lato=16):
    img = Image.new('RGBA', (lato, lato))
    for x in range(lato):
        for y in range(lato):
            t = (x + y) / (2*lato - 2)
            c = mix(col[2], col[1], t*2) if t < .5 else mix(col[1], col[0], t*2 - 1)
            if x in (0, lato-1) or y in (0, lato-1): c = col[0]
            if (x, y) in ((3, 3), (4, 3), (3, 4), (5, 2), (2, 5)): c = (255, 255, 255)
            img.putpixel((x, y), c + (255,))
    return img

def serratura(col):
    img = lamina(col)
    d = ImageDraw.Draw(img)
    scuro = (20, 12, 10, 255)
    d.rectangle([6, 4, 9, 7], fill=scuro); d.rectangle([5, 5, 10, 6], fill=scuro)
    d.rectangle([7, 8, 8, 11], fill=scuro)
    return img

def parte(da, a, texture, ritaglio=None, rotazione=None):
    """Un cuboide del modello; le coordinate della texture seguono la grandezza delle facce."""
    dx, dy, dz = (min(16, max(.5, a[i] - da[i])) for i in range(3))
    misure = {'north': (dx, dy), 'south': (dx, dy), 'east': (dz, dy), 'west': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}
    facce = {}
    for faccia, (w, h) in misure.items():
        uv = ritaglio if ritaglio else [0, 0, round(w, 2), round(h, 2)]
        facce[faccia] = {"uv": uv, "texture": '#' + texture}
    e = {"from": [round(v, 3) for v in da], "to": [round(v, 3) for v in a], "faces": facce}
    if rotazione:
        e["rotation"] = rotazione
    return e

def modello_cassa(tipo):
    # il corpo riempie esattamente un blocco: copre barili, casse e blocchi pieni
    e = [parte((-.02, -.02, -.02), (16.02, 10.2, 16.02), 'legno'),
         parte((-.35, 10.2, -.35), (16.35, 10.9, 16.35), 'metallo'),
         parte((-.2, 10.9, -.2), (16.2, 16.05, 16.2), 'coperchio')]
    # zoccolo e spigoli di metallo
    e.append(parte((-.4, -.04, -.4), (16.4, 1.4, 16.4), 'metallo'))
    for x in (-.5, 14.3):
        for z in (-.5, 14.3):
            e.append(parte((x, 1.4, z), (x + 2.2, 10.2, z + 2.2), 'metallo'))
            e.append(parte((x, 10.9, z), (x + 2.2, 16.4, z + 2.2), 'metallo'))
    # fasce sopra il coperchio
    for x in (3.2, 11):
        e.append(parte((x, 16.05, -.45), (x + 1.8, 16.55, 16.45), 'metallo'))
        e.append(parte((x, 10.9, -.45), (x + 1.8, 16.05, -.2), 'metallo'))
        e.append(parte((x, 10.9, 16.2), (x + 1.8, 16.05, 16.45), 'metallo'))
    # serratura uguale davanti e dietro, così va bene in ogni verso
    for z0, z1, g0, g1 in ((-1.1, -.02, -1.6, -1.1), (16.02, 17.1, 17.1, 17.6)):
        e.append(parte((5.5, 6.5, z0), (10.5, 12.5, z1), 'serratura', [0, 0, 16, 16]))
        if tipo != 'comune':
            e.append(parte((7, 12.5, z0), (9, 14.5, z1), 'gemma', [0, 0, 16, 16],
                           {"origin": [8, 13.5, (z0 + z1) / 2], "axis": "z", "angle": 45}))
    # maniglie sui fianchi
    for x0, x1 in ((-1, -.02), (16.02, 17)):
        e.append(parte((x0, 7, 5), (x1, 8.2, 11), 'metallo'))
    # ornamento in cima, diverso per ogni rarità
    if tipo == 'comune':
        for z in (6, 9):
            e.append(parte((-.3, 16.05, z), (16.3, 16.7, z + 1), 'corda'))
        e.append(parte((6.5, 16.05, 5.5), (9.5, 17.3, 10.5), 'corda'))
    elif tipo == 'raro':
        e.append(parte((5.5, 16.05, 5.5), (10.5, 17, 10.5), 'metallo'))
        # diamante: stretto sotto, largo al centro, a punta sopra
        for lato, y0, y1 in ((.9, 17, 17.9), (2.2, 17.9, 19.4), (1.4, 19.4, 20.2), (.6, 20.2, 20.9)):
            e.append(parte((8 - lato, y0, 8 - lato), (8 + lato, y1, 8 + lato), 'gemma', [0, 0, 16, 16],
                           {"origin": [8, 18, 8], "axis": "y", "angle": 45}))
    elif tipo == 'epico':
        e.append(parte((4.5, 16.05, 4.5), (11.5, 16.8, 11.5), 'metallo'))
        e.append(parte((6.6, 16.8, 6.6), (9.4, 20.8, 9.4), 'gemma', [0, 0, 16, 16],
                       {"origin": [8, 17, 8], "axis": "y", "angle": 45}))
        for cx, cz, asse, angolo in ((5, 8, 'z', 22.5), (11, 8, 'z', -22.5), (8, 5, 'x', -22.5), (8, 11, 'x', 22.5)):
            e.append(parte((cx - .9, 16.6, cz - .9), (cx + .9, 19.2, cz + .9), 'gemma', [0, 0, 16, 16],
                           {"origin": [cx, 16.8, cz], "axis": asse, "angle": angolo}))
    else:  # stella da sceriffo d'oro con rubino
        e.append(parte((4.5, 16.05, 4.5), (11.5, 16.9, 11.5), 'metallo'))
        e.append(parte((7.3, 16.9, 7.5), (8.7, 18, 8.5), 'metallo'))
        # la stella a righe, dall'alto verso il basso
        for x0, x1, y0, y1 in ((7.4, 8.6, 24.4, 25.5), (6.9, 9.1, 23.3, 24.4), (6.3, 9.7, 22.4, 23.3),
                               (2.4, 13.6, 21.4, 22.4), (3.8, 12.2, 20.4, 21.4), (5, 11, 19.4, 20.4),
                               (4.6, 11.4, 18.6, 19.4), (4.2, 7.3, 17.8, 18.6), (8.7, 11.8, 17.8, 18.6)):
            e.append(parte((x0, y0, 7.3), (x1, y1, 8.7), 'metallo'))
        e.append(parte((7, 20.4, 6.9), (9, 22.4, 9.1), 'gemma', [0, 0, 16, 16],
                       {"origin": [8, 21.4, 8], "axis": "z", "angle": 45}))
    base = f'westsmp:item/cassa_{tipo}_'
    nomi = ['legno', 'coperchio', 'metallo', 'serratura', 'gemma'] + (['corda'] if tipo == 'comune' else [])
    texture = {n: base + n for n in nomi}
    texture['particle'] = base + 'legno'
    return {"parent": "minecraft:block/block", "textures": texture, "elements": e,
            "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, -1, 0], "scale": [.54, .54, .54]}}}

def texture_cassa(tipo):
    col = CASSE[tipo]
    legno = assi(col['legno'])
    coperchio = assi([mix(c, (255, 255, 255), .07) for c in col['legno']])
    t = {'legno': legno, 'coperchio': coperchio, 'metallo': lamina(col['metallo']),
         'serratura': serratura(col['metallo']), 'gemma': cristallo(col['gemma'])}
    if tipo == 'comune':
        corda = Image.new('RGBA', (16, 16))
        for x in range(16):
            for y in range(16):
                c = [(214, 178, 118), (188, 148, 90), (150, 112, 64)][((x + y) // 2) % 3]
                corda.putpixel((x, y), c + (255,))
        t['corda'] = corda
    return t

def dentro_stella(x, y, cx, cy, fuori=9.6, dentro=4.6):
    angoli = [math.radians(-135 + i*36) for i in range(10)]
    punte = [(cx + math.cos(a) * (dentro if i % 2 else fuori), cy + math.sin(a) * (dentro if i % 2 else fuori))
             for i, a in enumerate(angoli)]
    colpi = False
    for (x0, y0), (x1, y1) in zip(punte, punte[1:] + punte[:1]):
        if (y0 > y) != (y1 > y) and x < x0 + (y - y0) * (x1 - x0) / (y1 - y0):
            colpi = not colpi
    return colpi

def chiave(tipo):
    """Chiave 32x32 in diagonale: testa in alto a sinistra, denti in basso a destra."""
    col = CASSE[tipo]
    met, gem = col['metallo'] if tipo != 'comune' else [(104,66,30),(184,126,58),(244,196,116)], col['gemma']
    forma = set()
    def punto(x, y):
        if 0 <= x < 32 and 0 <= y < 32: forma.add((x, y))
    cx, cy = 9, 9
    for x in range(32):
        for y in range(32):
            dx, dy = x - cx, y - cy
            if tipo == 'comune':      # anello tondo
                dentro = 11 <= dx*dx + dy*dy <= 36
            elif tipo == 'raro':      # rombo traforato
                dentro = abs(dx) + abs(dy) <= 9 and (abs(dx), abs(dy)) not in ((4, 0), (5, 0), (0, 4), (0, 5))
            elif tipo == 'epico':     # tre petali attorno alla gemma
                dentro = (dx*dx + dy*dy <= 25 or any((x-a)**2 + (y-b)**2 <= r for a, b, r in
                          ((10, 4, 11), (4, 10, 11), (4, 4, 8)))) and (x, y) not in ((10, 4), (4, 10), (4, 4))
            else:                     # stella a cinque punte, una verso l'angolo
                dentro = dentro_stella(x, y, cx, cy)
            if dentro: punto(x, y)
    for i in range(13, 28):          # gambo
        punto(i, i); punto(i+1, i); punto(i, i+1)
        if i < 27:
            punto(i+2, i)
            if tipo == 'leggendario': punto(i, i+2)
    denti = {'comune': [(21, 4), (25, 4)], 'raro': [(19, 4), (22, 3), (25, 5)],
             'epico': [(18, 5), (22, 3), (25, 5)], 'leggendario': [(18, 6), (21, 3), (24, 6)]}[tipo]
    for inizio, lungo in denti:       # denti sotto il gambo
        for k in range(lungo):
            punto(inizio - k, inizio + 2 + k); punto(inizio + 1 - k, inizio + 2 + k)
    for i in (14, 15):                # collare
        for k in range(-3, 4):
            punto(i + k, i - k); punto(i + k + 1, i - k)
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    for x, y in forma:
        t = (x + y) / 56
        c = mix(met[2], met[1], min(1, t*1.8))
        if (x+1, y) not in forma or (x, y+1) not in forma: c = met[0]
        elif (x-1, y) not in forma or (x, y-1) not in forma: c = met[2]
        img.putpixel((x, y), c + (255,))
    if tipo != 'comune':              # gemma al centro della testa
        for x in range(cx-3, cx+4):
            for y in range(cy-3, cy+4):
                s = abs(x-cx) + abs(y-cy)
                if s <= 2:
                    img.putpixel((x, y), (gem[2] if x+y < cx+cy else gem[1] if x+y == cx+cy else gem[0]) + (255,))
        img.putpixel((cx-1, cy-1), (255, 255, 255, 255))
    img = contorno(img, (26, 14, 10, 255))
    if tipo in ('epico', 'leggendario'):
        for x, y in ((24, 6), (5, 24)) + (((27, 14),) if tipo == 'leggendario' else ()):
            for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (2, 0), (-2, 0), (0, 2), (0, -2)):
                forte = abs(dx) + abs(dy) < 2
                img.putpixel((x+dx, y+dy), ((255, 255, 255) if forte else gem[2]) + (255,))
    return img

def casse_e_chiavi():
    risorse = os.path.join(PACK, 'assets', 'westsmp')
    def oggetto(nome, modello):
        scrivi_json(os.path.join(risorse, 'models', 'item', nome + '.json'), modello)
        scrivi_json(os.path.join(risorse, 'items', nome + '.json'),
                    {"model": {"type": "minecraft:model", "model": "westsmp:item/" + nome}})
    for tipo in CASSE:
        for parte_, img in texture_cassa(tipo).items():
            salva(img, 'westsmp', 'textures', 'item', f'cassa_{tipo}_{parte_}.png')
        oggetto('cassa_' + tipo, modello_cassa(tipo))
        salva(chiave(tipo), 'westsmp', 'textures', 'item', 'chiave_' + tipo + '.png')
        oggetto('chiave_' + tipo, {"parent": "minecraft:item/handheld",
                                   "textures": {"layer0": "westsmp:item/chiave_" + tipo}})

def salva(img, *parti):
    percorso = os.path.join(PACK, 'assets', *parti)
    os.makedirs(os.path.dirname(percorso), exist_ok=True)
    img.save(percorso)

def scrivi_json(percorso, dati):
    os.makedirs(os.path.dirname(percorso), exist_ok=True)
    with open(percorso, 'w', encoding='utf-8') as f:
        json.dump(dati, f, indent=2, ensure_ascii=True)

def principale():
    shutil.rmtree(PACK, ignore_errors=True)
    os.makedirs(PACK)
    providers = []
    def carattere(nome, img, codice, altezza, ascesa):
        salva(img, 'westsmp', 'textures', 'font', nome + '.png')
        providers.append({"type": "bitmap", "file": f"westsmp:font/{nome}.png",
                          "height": altezza, "ascent": ascesa, "chars": [chr(codice)]})
    for gruppo, scritta, colore, codice in RANGHI:
        carattere('rango_' + gruppo, taghetta(gruppo, scritta, colore), codice, 9, 8)
    carattere('logo', logo_grande(), 0xE100, 24, 8)
    carattere('logo_piccolo', logo_piccolo(), 0xE101, 9, 8)
    for nome, codice, tavolozza, disegno in ICONE:
        carattere('icona_' + nome, icona(tavolozza, disegno), codice, 8, 7)
    scrivi_json(os.path.join(PACK, 'assets', 'minecraft', 'font', 'default.json'), {"providers": providers})

    salva(sfondo_menu(), 'westsmp', 'textures', 'font', 'menu.png')
    scrivi_json(os.path.join(PACK, 'assets', 'westsmp', 'font', 'gui.json'), {"providers": [
        {"type": "space", "advances": {chr(0xF808): -8}},
        {"type": "bitmap", "file": "westsmp:font/menu.png", "height": 107, "ascent": 13, "chars": [chr(0xE200)]}]})

    for nome, img in inventari().items():
        salva(img, 'minecraft', 'textures', 'gui', 'container', nome + '.png')
    for forno in ('furnace', 'blast_furnace', 'smoker'):
        base = ('minecraft', 'textures', 'gui', 'sprites', 'container', forno)
        salva(fiamma(True), *base, 'lit_progress.png')
        salva(freccia(24, 16, (236, 120, 24, 255)), *base, 'burn_progress.png')

    casse_e_chiavi()

    scrivi_json(os.path.join(PACK, 'pack.mcmeta'), {"pack": {
        "description": "§6WestSMP §fpack ufficiale", "min_format": [75, 0], "max_format": 999}})
    icona_server = os.path.join(RADICE, 'server', 'server-icon.png')
    if os.path.exists(icona_server):
        shutil.copy(icona_server, os.path.join(PACK, 'pack.png'))

    destinazione = os.path.join(RADICE, 'WestSMP-Pack.zip')
    with zipfile.ZipFile(destinazione, 'w', zipfile.ZIP_DEFLATED) as z:
        for cartella, _, files in sorted(os.walk(PACK)):
            for f in sorted(files):
                completo = os.path.join(cartella, f)
                info = zipfile.ZipInfo(os.path.relpath(completo, PACK).replace(os.sep, '/'), (2026, 1, 1, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                with open(completo, 'rb') as dati:
                    z.writestr(info, dati.read())
    print('Creato', os.path.normpath(destinazione), os.path.getsize(destinazione), 'byte')

if __name__ == '__main__':
    principale()
