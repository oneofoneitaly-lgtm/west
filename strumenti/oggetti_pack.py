"""Armi leggendarie, cappelli e cibi: modelli 3D e icone della resource pack.

Chiamato da genera_pack.py. I cappelli sono disegnati con la testa del giocatore
fra 4 e 12 su ogni asse (il davanti guarda verso z piccole).
"""
import random

from PIL import Image

# nome -> colore delle texture usate dai modelli 3D
COLORI = {
    'cuoio': (128, 82, 46), 'cuoio_scuro': (84, 52, 30), 'nero': (38, 34, 38), 'grigio_scuro': (62, 62, 70),
    'acciaio': (150, 154, 166), 'acciaio_chiaro': (200, 204, 214), 'legno': (150, 98, 52),
    'oro': (246, 190, 40), 'oro_chiaro': (255, 226, 110), 'rosso': (186, 36, 40), 'rosso_scuro': (128, 20, 28),
    'bianco': (236, 236, 236), 'corda': (205, 170, 110), 'corda_scura': (160, 126, 76),
    'giallo': (240, 200, 20), 'luce': (255, 250, 200), 'azzurro': (60, 190, 230),
}


def colore_texture(rgb, seme):
    """16x16 con una grana leggera, come i blocchi del gioco."""
    caso = random.Random(seme)
    img = Image.new('RGBA', (16, 16))
    for x in range(16):
        for y in range(16):
            f = 1 + caso.choice((-0.09, -0.04, 0, 0, 0, 0.05))
            img.putpixel((x, y), tuple(max(0, min(255, round(v * f))) for v in rgb) + (255,))
    return img


def cubo(da, a, colore):
    """Un parallelepipedo di un solo colore."""
    larg, alt, prof = (a[i] - da[i] for i in range(3))
    facce = {}
    for nome, (w, h) in {'north': (larg, alt), 'south': (larg, alt), 'east': (prof, alt), 'west': (prof, alt),
                         'up': (larg, prof), 'down': (larg, prof)}.items():
        facce[nome] = {'uv': [0, 0, round(min(16, max(1, w)), 2), round(min(16, max(1, h)), 2)],
                       'texture': '#' + colore}
    return {'from': [round(v, 2) for v in da], 'to': [round(v, 2) for v in a], 'faces': facce}


def modello(cubi, mostra):
    usati = sorted({f['texture'][1:] for c in cubi for f in c['faces'].values()})
    texture = {nome: 'westsmp:item/colore_' + nome for nome in usati}
    texture['particle'] = texture[usati[0]]
    return {'gui_light': 'front', 'textures': texture, 'elements': cubi, 'display': mostra}


# ---------------- cappelli ----------------

def _mostra_cappello(abbassa=0):
    testa = {'scale': [1.6, 1.6, 1.6]}
    return {
        'head': testa,
        'gui': {'rotation': [25, 150, 0], 'translation': [0, -3 + abbassa, 0], 'scale': [0.85, 0.85, 0.85]},
        'ground': {'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
        'fixed': {'translation': [0, -4, 0], 'scale': [0.9, 0.9, 0.9]},
        'thirdperson_righthand': {'rotation': [60, 45, 0], 'translation': [0, 1, 0], 'scale': [0.4, 0.4, 0.4]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]},
    }


def _cowboy(tinta, ombra, fascia):
    return [
        cubo((0, 11.7, 0.5), (16, 12.4, 15.5), tinta),          # tesa
        cubo((0, 12.4, 2), (1.4, 13.4, 14), ombra),             # tesa rialzata ai lati
        cubo((14.6, 12.4, 2), (16, 13.4, 14), ombra),
        cubo((3.4, 12.4, 3.4), (12.6, 13.6, 12.6), fascia),     # nastro
        cubo((3.7, 13.6, 3.7), (12.3, 15.6, 12.3), tinta),      # cupola
        cubo((3.7, 15.6, 3.7), (6.8, 16.8, 12.3), tinta),       # piega in cima
        cubo((9.2, 15.6, 3.7), (12.3, 16.8, 12.3), tinta),
        cubo((6.8, 15.6, 3.7), (9.2, 15.9, 12.3), ombra),
    ]


def cappelli():
    sceriffo = _cowboy('cuoio', 'cuoio_scuro', 'nero') + [
        cubo((7.2, 12.5, 3.0), (8.8, 15.3, 3.4), 'oro'),        # stella
        cubo((6.2, 13.7, 3.0), (9.8, 14.5, 3.4), 'oro'),
        cubo((6.6, 12.5, 3.0), (7.2, 13.3, 3.4), 'oro'),
        cubo((8.8, 12.5, 3.0), (9.4, 13.3, 3.4), 'oro'),
        cubo((7.6, 13.7, 2.8), (8.4, 14.5, 3.0), 'oro_chiaro'),
    ]
    cilindro = [
        cubo((2.2, 11.8, 2.2), (13.8, 12.6, 13.8), 'nero'),
        cubo((3.8, 12.6, 3.8), (12.2, 14.2, 12.2), 'rosso'),
        cubo((4.0, 14.2, 4.0), (12.0, 20.5, 12.0), 'nero'),
    ]
    corona = [
        cubo((3.5, 11.5, 3.5), (12.5, 13.3, 4.3), 'oro'),
        cubo((3.5, 11.5, 11.7), (12.5, 13.3, 12.5), 'oro'),
        cubo((3.5, 11.5, 4.3), (4.3, 13.3, 11.7), 'oro'),
        cubo((11.7, 11.5, 4.3), (12.5, 13.3, 11.7), 'oro'),
    ]
    for x, z in ((3.5, 3.5), (7.4, 3.5), (11.3, 3.5), (3.5, 7.4), (11.3, 7.4), (3.5, 11.3), (7.4, 11.3),
                 (11.3, 11.3)):
        corona.append(cubo((x, 13.3, z), (x + 1.2, 15.2, z + 1.2), 'oro_chiaro'))
    corona += [cubo((7.3, 11.9, 3.1), (8.7, 13.0, 3.5), 'rosso'), cubo((4.6, 12.0, 3.2), (5.6, 12.9, 3.5), 'azzurro'),
               cubo((10.4, 12.0, 3.2), (11.4, 12.9, 3.5), 'azzurro')]
    aureola = [
        cubo((4, 15, 4), (12, 15.8, 5.4), 'luce'), cubo((4, 15, 10.6), (12, 15.8, 12), 'luce'),
        cubo((4, 15, 5.4), (5.4, 15.8, 10.6), 'oro_chiaro'), cubo((10.6, 15, 5.4), (12, 15.8, 10.6), 'oro_chiaro'),
    ]
    bandana = [
        cubo((3.6, 5.2, 3.4), (12.4, 7.6, 3.9), 'rosso'),
        cubo((4.8, 4.2, 3.4), (11.2, 5.2, 3.9), 'rosso'),
        cubo((6.2, 3.2, 3.4), (9.8, 4.2, 3.9), 'rosso_scuro'),
        cubo((3.5, 6.4, 3.9), (3.9, 7.6, 12.4), 'rosso_scuro'),
        cubo((12.1, 6.4, 3.9), (12.5, 7.6, 12.4), 'rosso_scuro'),
        cubo((3.9, 6.4, 12.1), (12.1, 7.6, 12.5), 'rosso_scuro'),
        cubo((7.0, 5.6, 12.5), (9.0, 7.2, 13.4), 'rosso'),
        cubo((5.2, 6.2, 3.25), (6.0, 6.9, 3.4), 'bianco'), cubo((10.0, 6.2, 3.25), (10.8, 6.9, 3.4), 'bianco'),
        cubo((7.6, 5.0, 3.25), (8.4, 5.7, 3.4), 'bianco'),
    ]
    minatore = [
        cubo((3.0, 10.8, 3.0), (13.0, 11.5, 13.0), 'oro'),
        cubo((3.5, 11.5, 3.5), (12.5, 13.8, 12.5), 'giallo'),
        cubo((4.6, 13.8, 4.6), (11.4, 14.6, 11.4), 'giallo'),
        cubo((6.4, 11.5, 2.2), (9.6, 14.2, 3.5), 'grigio_scuro'),
        cubo((6.9, 12.0, 1.7), (9.1, 13.7, 2.2), 'luce'),
    ]
    return {
        'cowboy': (_cowboy('cuoio', 'cuoio_scuro', 'cuoio_scuro'), _mostra_cappello()),
        'cowboy_nero': (_cowboy('nero', 'grigio_scuro', 'rosso'), _mostra_cappello()),
        'sceriffo': (sceriffo, _mostra_cappello()),
        'cilindro': (cilindro, _mostra_cappello(-1)),
        'corona': (corona, _mostra_cappello()),
        'aureola': (aureola, _mostra_cappello(-1)),
        'bandana': (bandana, _mostra_cappello(4)),
        'minatore': (minatore, _mostra_cappello()),
    }


# ---------------- armi ----------------

def _mostra_arma(scala):
    s = [scala] * 3
    return {
        'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': [0, 2.5, 0.5], 'scale': s},
        'thirdperson_lefthand': {'rotation': [0, 0, 0], 'translation': [0, 2.5, 0.5], 'scale': s},
        'firstperson_righthand': {'rotation': [2, 6, 0], 'translation': [0.5, 3.5, -1], 'scale': s},
        'firstperson_lefthand': {'rotation': [2, 6, 0], 'translation': [0.5, 3.5, -1], 'scale': s},
        'gui': {'rotation': [30, 70, 0], 'translation': [0, 0, 0], 'scale': [0.95, 0.95, 0.95]},
        'ground': {'translation': [0, 2, 0], 'scale': [0.6, 0.6, 0.6]},
        'fixed': {'rotation': [0, 90, 0], 'scale': [1, 1, 1]},
    }


def armi():
    revolver = [
        cubo((7.2, 8.6, -1), (8.8, 10.2, 7), 'acciaio'),           # canna
        cubo((7.6, 10.2, -0.8), (8.4, 10.8, 0), 'grigio_scuro'),   # mirino
        cubo((7.4, 7.6, 1), (8.6, 8.6, 7), 'grigio_scuro'),
        cubo((6.4, 7.4, 7), (9.6, 10.4, 11), 'acciaio_chiaro'),    # tamburo
        cubo((6.2, 8.4, 7.6), (9.8, 9.4, 10.4), 'grigio_scuro'),
        cubo((7.2, 7.2, 11), (8.8, 10.4, 13), 'acciaio'),
        cubo((7.5, 10.4, 12), (8.5, 11.6, 13.4), 'grigio_scuro'),  # cane
        cubo((7.6, 5.6, 9), (8.4, 6.2, 11.6), 'oro'),              # ponticello
        cubo((7.6, 6.2, 9), (8.4, 7.4, 9.6), 'oro'),
        cubo((7.0, 4.6, 11.6), (9.0, 7.4, 14), 'legno'),           # calcio
        cubo((7.0, 2.0, 12.6), (9.0, 4.6, 15), 'legno'),
        cubo((6.9, 1.4, 12.8), (9.1, 2.0, 15.2), 'oro'),
        cubo((6.9, 4.0, 12.8), (7.0, 5.2, 14.0), 'oro'),
    ]
    doppietta = [
        cubo((6.2, 8.4, -8), (7.8, 10.0, 8), 'acciaio'),
        cubo((8.2, 8.4, -8), (9.8, 10.0, 8), 'acciaio'),
        cubo((7.6, 8.8, -8), (8.4, 9.6, 8), 'grigio_scuro'),
        cubo((6.5, 7.0, -1), (9.5, 8.4, 7), 'legno'),
        cubo((6.0, 7.2, 8), (10.0, 10.4, 12), 'grigio_scuro'),
        cubo((6.0, 8.2, 8.5), (10.0, 9.0, 11.5), 'oro'),
        cubo((6.8, 10.4, 10.5), (7.6, 11.4, 11.8), 'acciaio'),
        cubo((8.4, 10.4, 10.5), (9.2, 11.4, 11.8), 'acciaio'),
        cubo((7.5, 5.8, 9.5), (8.5, 7.2, 10.2), 'acciaio'),
        cubo((6.8, 5.8, 12), (9.2, 9.6, 16), 'legno'),
        cubo((6.8, 4.4, 15), (9.2, 8.8, 20), 'legno'),
        cubo((6.7, 4.2, 20), (9.3, 9.0, 20.8), 'cuoio_scuro'),
    ]
    lazo = [
        cubo((7.2, 12.6, 2), (8.8, 14.2, 11), 'corda'), cubo((7.2, 2.6, 2), (8.8, 4.2, 11), 'corda'),
        cubo((7.2, 4.2, 1), (8.8, 12.6, 2.6), 'corda_scura'), cubo((7.2, 4.2, 10.4), (8.8, 12.6, 12), 'corda_scura'),
        cubo((6.4, 11.0, 3.4), (7.6, 12.2, 9.6), 'corda_scura'), cubo((6.4, 4.8, 3.4), (7.6, 6.0, 9.6), 'corda_scura'),
        cubo((6.4, 6.0, 2.6), (7.6, 11.0, 3.8), 'corda'), cubo((6.4, 6.0, 9.2), (7.6, 11.0, 10.4), 'corda'),
        cubo((6.8, 6.4, 11), (9.2, 8.8, 13.6), 'cuoio'),           # nodo
        cubo((7.4, 1.0, 12.2), (8.6, 6.4, 13.4), 'corda'),         # capo che pende
    ]
    mostra_lazo = _mostra_arma(0.8)
    mostra_lazo['gui'] = {'rotation': [10, 100, 0], 'translation': [0, 0, 0], 'scale': [1.1, 1.1, 1.1]}
    mostra_doppietta = _mostra_arma(0.65)
    mostra_doppietta['gui'] = {'rotation': [30, 65, 0], 'translation': [1, 0, 0], 'scale': [0.6, 0.6, 0.6]}
    return {'revolver': (revolver, _mostra_arma(0.75)), 'doppietta': (doppietta, mostra_doppietta),
            'lazo': (lazo, mostra_lazo)}


# ---------------- icone 16x16 (coltello e cibi) ----------------

P = {
    'k': (40, 24, 20), 'w': (245, 245, 240), 'g': (150, 154, 166), 'G': (205, 210, 220),
    'l': (132, 84, 46), 'L': (176, 120, 66), 'o': (246, 190, 40), 'O': (255, 224, 110),
    'r': (176, 36, 36), 'R': (222, 70, 54), 'm': (110, 50, 30), 'M': (160, 80, 46),
    'b': (206, 140, 70), 'B': (232, 178, 102), 'v': (66, 140, 50), 'V': (120, 190, 74),
    'a': (240, 130, 30), 'A': (255, 170, 60), 'p': (120, 120, 128), 'P': (170, 170, 178),
    'z': (70, 130, 200), 'Z': (120, 180, 235), 'c': (96, 60, 40),
}

COLTELLO = """
..............kk
.............kGk
............kGGk
...........kGGgk
..........kGGgk.
.........kGGgk..
........kGGgk...
.......kGGgk....
......kGGgk.....
...k.kGGgk......
...kokGgk.......
....kookk.......
...klloko.......
..kllk..k.......
.kllk...........
.kkk............
"""

CIBI = {
    'fagioli': """
................
................
................
.....mM.mM......
...mMmMmMmMm....
..pMmMmMmMmMp...
..pPmMmMmMmPp...
..ppPPPPPPPpp...
..kpppppppppk...
..kpppppppppk...
...kpppppppk....
....kkkkkkk.....
................
................
................
................
""",
    'bistecca': """
................
................
......kkkkk.....
....kkMMMMMkk...
...kMMmMMMmMMk..
..kMMMMMmMMMMMk.
..kMmMMMMMMmMMk.
.kBkMMMmMMMMMmk.
.kBBkMMMMMmMMk..
..kBBkkMMMMkk...
...kkBBkkkk.....
.....kkk........
...A....A.......
..AaA..AaA......
.AaraAAaraA.....
................
""",
    'stufato': """
................
.....w...w......
......w...w.....
.....w...w......
................
..llllllllllll..
.lLmMaVMmaMVmLl.
.lLMVmMaMmMaMLl.
..lLLLLLLLLLLl..
..klllllllllk...
...klllllllk....
....kkkkkkk.....
................
................
................
................
""",
    'torta': """
................
................
......oooo......
....ooOOOOoo....
...oOaaAaaaOo...
..oAaaaAaaaaAo..
.obaaAaaaAaaabo.
.bBbbbbbbbbbbBb.
.bBBBBBBBBBBBBb.
..bBbBbBbBbBbb..
...bbbbbbbbbb...
....kkkkkkkk....
................
................
................
................
""",
    'pane': """
................
................
................
......kkkk......
....kkBBBBkk....
...kBBbBBbBBk...
..kBBbBBbBBbBk..
.kBBbBBbBBbBBbk.
.kbBBBBBBBBBBbk.
.kbbbbbbbbbbbbk.
..kmmmmmmmmmmk..
...kkkkkkkkkk...
................
.....o...o......
................
................
""",
    'zuppa': """
................
......w.........
.......w..w.....
......w....w....
................
..pppppppppppp..
.pZzzAaZzZzzzZp.
.pzZzzZzZAazzzp.
..pPPPPPPPPPPp..
..kpppppppppk...
...kpppppppk....
....kkkkkkk.....
................
................
................
................
""",
    'biscotti': """
................
................
.......kkkk.....
.....kkBBBBkk...
.....kBcBBBBk...
....kBBBBBcBBk..
..kkkkBBBBBBBk..
.kBBBBkkBcBBBk..
kBcBBBBBkBBBk...
kBBBBcBBBkkk....
kBBBBBBBBk......
kBBcBBBcBk......
.kBBBBBBk.......
..kkkkkk........
................
................
""",
    'carote': """
................
..........VV....
.........VvV.V..
..........vVVv..
.........OaVv...
........OAAk....
.......OAAak....
..VV..OAAak.....
.VvV.OAAak......
..vVOaAak.......
..OaVAak........
.OAAkkk.........
OAak............
Oak.............
kk..............
................
""",
}


def icona(disegno):
    righe = disegno.strip('\n').split('\n')
    assert len(righe) == 16 and all(len(r) == 16 for r in righe), [len(r) for r in righe]
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, riga in enumerate(righe):
        for x, c in enumerate(riga):
            if c != '.':
                img.putpixel((x, y), P[c] + (255,))
    return img


def genera(salva, scrivi_json, risorse):
    import os

    def oggetto(nome, dati):
        scrivi_json(os.path.join(risorse, 'models', 'item', nome + '.json'), dati)
        scrivi_json(os.path.join(risorse, 'items', nome + '.json'),
                    {'model': {'type': 'minecraft:model', 'model': 'westsmp:item/' + nome}})

    for i, (nome, rgb) in enumerate(sorted(COLORI.items())):
        salva(colore_texture(rgb, i), 'westsmp', 'textures', 'item', 'colore_' + nome + '.png')
    for nome, (cubi, mostra) in cappelli().items():
        oggetto('cappello_' + nome, modello(cubi, mostra))
    for nome, (cubi, mostra) in armi().items():
        oggetto('arma_' + nome, modello(cubi, mostra))
    salva(icona(COLTELLO), 'westsmp', 'textures', 'item', 'arma_bowie.png')
    oggetto('arma_bowie', {'parent': 'minecraft:item/handheld',
                           'textures': {'layer0': 'westsmp:item/arma_bowie'}})
    for nome, disegno in CIBI.items():
        salva(icona(disegno), 'westsmp', 'textures', 'item', 'cibo_' + nome + '.png')
        oggetto('cibo_' + nome, {'parent': 'minecraft:item/generated',
                                 'textures': {'layer0': 'westsmp:item/cibo_' + nome}})
