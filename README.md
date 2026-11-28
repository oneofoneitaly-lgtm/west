# ✦ WestSMP — server 1.21.11 (Paper, Java 21)

## Cartelle
```
server/        cartella del server (avvio, impostazioni, icona, config LPC)
plugin/        i plugin custom, una cartella per plugin
common/        codice condiviso (font ᴘɪᴄᴄᴏʟᴇ ᴍᴀɪᴜꜱᴄᴏʟᴇ e messaggi)
strumenti/     scarica Paper e i plugin base
.github/       compilazione automatica su GitHub
```

## Metodo facile: fa tutto GitHub
1. Crea un repository e carica **tutto il contenuto** di questa cartella, compresa `.github`.
   Con il sito conviene trascinare file e cartelle insieme; in alternativa usa GitHub Desktop.
2. Apri **Actions** → *Crea server WestSMP* (parte da solo; altrimenti *Run workflow*).
3. Quando è verde, in fondo alla pagina scarica **WestSMP-server**: dentro ci sono Paper,
   plugin base e plugin WestSMP.
4. Estrailo, accetta la EULA in `eula.txt` (`eula=true`) e avvia `start.bat` (Linux: `sh start.sh`).
5. In console scrivi `westsetup`: crea tutti i ranghi e i permessi.
6. Dai il rango a te stesso: `rango IL_TUO_NICK founder`
7. In gioco: `/setspawn`, poi `/setwarp nome` per i warp.

Se la build è rossa, copia l'errore dal log di Actions.

## Plugin WestSMP
| Plugin | Cosa fa | Comandi |
|---|---|---|
| WestBenvenuto | entrata/uscita, titolo, kit al primo ingresso, MOTD, regole | `/regole` `/discord` `/sito` |
| WestChat | chat in piccole maiuscole, menzioni, antispam, antipubblicità, annunci | `/pulisci` `/mutochat` |
| WestBoard | scoreboard, tablist e taghette sopra la testa | `/sb` |
| WestRanghi | 16 ranghi e invio del resource pack | `/westsetup` `/rango NOME RANGO` |
| WestMenu | menu grafico (anche Shift + F) | `/menu` |
| WestRTP | teletrasporto casuale sicuro | `/rtp` |
| WestTombe | gli oggetti restano in una tomba | `/tombe`, staff: `/tombe recupera NOME` |
| WestCombat | blocca le fughe in PvP | automatico |
| WestEconomia | negozio, aste, vendita rapida, scambi sicuri | `/shop` `/ah` `/vendi` `/scambia NOME` |
| WestLavori | 5 lavori con paga e livelli | `/lavori` |
| WestClaim | protezione dei terreni con la pala d'oro | `/claim` |
| WestClan | clan con tag, chat e casa comune | `/clan` `/cc` |
| WestCasse | 4 casse con chiavi, animazione e anteprima | `/casse`, staff: `/cassa` `/chiave` |
| WestPremi | premio giornaliero, missioni, premi per ore giocate, zona AFK | `/daily` `/missioni`, staff: `/afkzona` |
| WestEventi | taglie, quiz, casse dal cielo, re della collina | `/taglia` `/taglie`, staff: `/evento` |
| WestComfort | zaino, taglio alberi, vene di minerali, ripianta raccolti | `/zaino` `/comodita` |
| WestClassifiche | classifiche e ologrammi | `/classifica`, staff: `/ologramma` |
| WestCosmetici | scie, colore del nome, messaggi di entrata | `/cosmetici` |
| WestStaff | staff mode, controlli, segnalazioni, punizioni | `/staff` `/sc` `/blocca` `/controlla` `/segnala` `/segnalazioni` `/punisci` `/avvisa` `/storico` `/smuta` `/perdona` |

Ogni plugin si ricarica con `/west<nome> reload` (es. `/westchat reload`).
I messaggi sono nel `config.yml` di ogni plugin: scrivili normali, il font viene applicato da solo
(`piccole-maiuscole: false` lo disattiva). Le lettere accentate restano normali.

## Da preparare in gioco
| Cosa | Come |
|---|---|
| Casse | guarda un blocco e scrivi `/cassa crea comune` (o raro, epico, leggendario) |
| Chiavi | `chiave dai NOME TIPO` oppure `chiave tutti TIPO` |
| Zona AFK | mettiti al centro: `/afkzona imposta 5` |
| Classifica fluttuante | `/ologramma crea soldi` (o uccisioni, morti, tempo) |
| Re della collina | mettiti al centro: `/evento kothqui 6` |

Gli eventi partono da soli ogni 30 minuti con almeno 2 giocatori (`plugins/WestEventi/config.yml`).
A 50 ore di gioco WestPremi regala il rango VIP: per toglierlo modifica
`plugins/WestPremi/config.yml`.

## Come usare le comodità
- **Alberi e minerali:** tieni Shift e rompi un tronco (con l'ascia) o un minerale (col piccone).
- **Raccolti:** raccogli una coltura matura con la zappa in mano e viene ripiantata.
- Ognuno può spegnerle con `/comodita`.

## Vantaggi dei ranghi
| Rango | Zaino | Claim / blocchi | Lavori | Aste |
|---|---|---|---|---|
| membro | 1 riga | 3 / 10.000 | 2 | 5 |
| vip | 2 righe | 5 / 20.000 | 3 | 10 |
| westside | 3 righe | 10 / 40.000 | 3 | 15 |
| infernal | 4 righe | 15 / 80.000 | 4 | 20 |
| staff (da mod ad admin) | 5 righe | come infernal | 4 | 20 |
| manager, owner, founder | 6 righe | 25 / 150.000 | 5 | 30 |

## Ranghi
default (membro), vip, westside, infernal, media, youtuber, partner, helper, srhelper, mod,
srmod, admin, sradmin, manager, owner, founder. Permessi in `plugins/WestRanghi/config.yml`.
Solo owner e founder hanno tutti i permessi.

## Resource pack
`WestSMP-Pack.zip` deve stare nella cartella principale del repository (pubblico):
WestRanghi la scarica da lì e la invia a chi entra. Contiene taghette, logo, icone e inventari.
Per rigenerarla dopo modifiche: `python strumenti/genera_pack.py`.

## Plugin base scaricati
LuckPerms, VaultUnlocked (sostituto di Vault), EssentialsX, EssentialsXSpawn, LPC,
PlaceholderAPI, WorldEdit, WorldGuard, CoreProtect, Chunky, ViaVersion.

## Prima di aprire il server
- Metti il link vero del Discord e del sito in `plugins/WestBenvenuto/config.yml`.
- Essentials in italiano: in `plugins/Essentials/config.yml` imposta `locale: it` e riavvia.
  I messaggi di Essentials, LuckPerms ecc. restano col loro font.
- Non installare EssentialsXChat né TAB: la chat la fa LPC, la tablist WestBoard.
- Pre-genera il mondo: `chunky radius 5000` e poi `chunky start`.
- RAM: cambia `RAM=4G` in `start.bat` / `start.sh`.
- Le tombe: chi viene ucciso da un giocatore lascia il bottino a terra
  (`tomba-anche-se-ucciso-da-giocatore` in WestTombe).

## Senza GitHub
`SCARICA-TUTTO.bat` scarica Paper e i plugin base in `server/`.
I plugin custom si compilano con Gradle 8.14.3 (`gradle build`); i jar finiscono in
`plugin/NOME/build/libs/`.
