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

# nome gruppo, scritta, icona, colore alto, colore basso, codice carattere
RANGHI = [
 ('default','MEMBRO',"..#../.###./..#../.###./.#.#.",(158,158,170),(96,96,110),0xE001),
 ('vip','VIP',"..#../.###./#####/.###./.#.#.",(255,200,50),(200,125,5),0xE002),
 ('westside','WESTSIDE',"...../.###./.###./#####/.....",(222,128,52),(132,60,22),0xE003),
 ('infernal','INFERNAL',"..#../.##../.###./#####/.###.",(215,45,15),(62,0,12),0xE004),
 ('media','MEDIA',"...../###.#/#####/###.#/.....",(238,82,182),(150,26,118),0xE005),
 ('youtuber','YOUTUBER',"#..../###../#####/###../#....",(255,52,52),(165,6,18),0xE006),
 ('partner','PARTNER',"..#../.###./#####/.###./..#..",(165,100,255),(88,36,180),0xE007),
 ('helper','HELPER',".###./...#./..#../...../..#..",(105,212,82),(46,138,46),0xE008),
 ('srhelper','SR.HELPER',"..#../..#../#####/..#../..#..",(52,168,66),(14,88,40),0xE009),
 ('mod','MOD',"#####/#####/#####/.###./..#..",(62,192,224),(20,112,155),0xE00A),
 ('srmod','SR.MOD',"....#/...#./#.#../.#.../#.#..",(70,118,236),(28,52,158),0xE00B),
 ('admin','ADMIN',"####./####./.##../.##../.##..",(240,70,58),(158,20,28),0xE00C),
 ('sradmin','SR.ADMIN',"...##/..##./.####/..##./.##..",(172,22,40),(86,2,22),0xE00D),
 ('manager','MANAGER',"#.#.#/.###./##.##/.###./#.#.#",(36,192,160),(6,102,96),0xE00E),
 ('owner','OWNER',"...../#.#.#/#####/#####/.....",(255,118,16),(160,28,8),0xE00F),
 ('founder','FOUNDER',"#.#.#/#.#.#/#####/##.##/#####",(255,184,24),(128,40,196),0xE010),
]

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

def taghetta(scritta, icona, alto, basso, orizzontale=False):
    w = 2 + 5 + 2 + larghezza(scritta) + 3
    img = Image.new('RGBA', (w, 9), (0, 0, 0, 0))
    for x in range(w):
        for y in range(9):
            if (x in (0, w-1)) and (y in (0, 8)):
                continue
            if orizzontale:
                base = mix(alto, basso, x / (w-1))
            else:
                base = mix(alto, basso, y / 8)
            if y == 0: base = mix(base, (255, 255, 255), .45)
            elif y == 8: base = mix(base, (0, 0, 0), .45)
            elif x in (0, w-1): base = mix(base, (0, 0, 0), .25)
            img.putpixel((x, y), base + (255,))
    ombra = mix(basso, (0, 0, 0), .6)
    disegna(img, matrice(icona), 3, 3, ombra)
    disegna(img, matrice(icona), 2, 2, (255, 240, 180))
    scrivi(img, scritta, 10, 3, ombra)
    scrivi(img, scritta, 9, 2, (255, 255, 255))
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

SLOT_MENU = [11, 13, 15, 20, 22, 24, 29, 31, 33, 39, 41]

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
    for bx in (14, 150):
        d.rectangle([bx+5, 48, bx+10, 98], fill=verde, outline=ombra)
        d.rectangle([bx, 60, bx+3, 74], fill=verde, outline=ombra); d.rectangle([bx+3, 71, bx+5, 74], fill=verde)
        d.rectangle([bx+12, 54, bx+15, 66], fill=verde, outline=ombra); d.rectangle([bx+10, 63, bx+12, 66], fill=verde)
        d.rectangle([bx-3, 98, bx+18, 101], fill=(176, 126, 72, 255))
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
    for gruppo, scritta, ico, alto, basso, codice in RANGHI:
        carattere('rango_' + gruppo, taghetta(scritta, ico, alto, basso, gruppo == 'founder'), codice, 9, 8)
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
