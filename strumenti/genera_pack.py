"""Genera il resource pack WestSMP. Uso: python genera_pack.py (richiede Pillow)."""
import json, os, random, shutil, zipfile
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
