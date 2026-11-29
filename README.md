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
7. Entri in **lobby**: registrati, clicca l'NPC **SMP** e arrivi allo spawn (`spawnsmp`).
   Dal portale vai nel mondo SMP: lì scrivi `/setworldspawn`, poi `/setwarp nome` per i warp.

**Hai già un server avviato?** Segui prima la sezione qui sotto.

Se la build è rossa, copia l'errore dal log di Actions.

## Aggiornare un server già avviato (lobby e login)
Questo aggiornamento rende il server aperto anche ai **non premium** (`online-mode=false`).

**Prima di tutto sappi che**
- Con `online-mode=false` cambia l'identificativo di ogni giocatore: ranghi, op, soldi, case,
  inventari, clan e claim salvati prima **non vengono più ritrovati**. Se il server era già aperto
  ai giocatori, pensaci prima di procedere.
- Chi registra per primo un nick ne diventa il proprietario: registra il tuo e quelli dello staff
  **prima** di dare l'IP a qualcuno.
- All’inizio tutti usano la password; i premium poi la tolgono con `/premium` (vedi sotto).

**Passi, a server spento**
1. Fai una copia di tutta la cartella del server.
2. In `plugins/` cancella tutti i vecchi `West*.jar` e `EssentialsXSpawn.jar`.
3. Copia i nuovi jar, compresi `AuthMe.jar`, `PacketEvents.jar` e `SkinsRestorer.jar`.
4. Copia `plugins/AuthMe/config.yml` (nel pacchetto scaricato da GitHub c'è già).
5. In `server.properties` metti `online-mode=false` e `enforce-secure-profile=false`. Fallo
   solo dopo aver messo AuthMe: senza, WestHub non fa entrare nessuno.
6. Carica su GitHub il nuovo `WestSMP-Pack.zip`.
7. Non copiare sopra il tuo `server/` le altre impostazioni o la cartella `plugins` intera.
8. Avvia, entra, registrati e dalla console ridai `rango IL_TUO_NICK founder` (e `op` se ti serve).

Al primo avvio il vecchio mondo `lobby` viene **rinominato** in `spawnsmp` con tutte le tue
modifiche, e casse, personaggi, classifiche, cartellone e zona AFK lo seguono. Le copie dei file
cambiati sono in `plugins/WestLobby/copia-prima-di-spawnsmp/`. La nuova lobby è il mondo `hub`.

## Lobby d'ingresso (/lobby) e login
- Si entra nella lobby: si fa il login (la prima volta `/register password password`) e si sceglie
  **SMP** dal menu, cliccando l'NPC, attraversando il portale o con `/smp`.
- L'NPC mostra quanti giocatori sono nell'SMP e la versione.
- Chat, annunci, entrate e uscite di lobby e SMP sono **separati**; la chat dei clan non arriva in
  lobby.
- In lobby funzionano solo i comandi in `comandi-permessi` di `plugins/WestHub/config.yml`.
- Scheda e tab sono diverse (`plugins/WestBoard/config.yml`, sezione `lobby`); le taghette si
  vedono ovunque.
- La mappa si costruisce da sola. `/westhub ricostruisci si` rimette a posto i blocchi del
  progetto. Per costruirci a mano serve la creativa e il permesso `westhub.costruisci`.
- **Premium:** chi ha comprato Minecraft entra, fa il login e scrive `/premium`; dal rientro
  successivo non mette più la password. `/freemium` torna alla password. Serve
  `PacketEvents.jar`: senza, resta il login normale.
- `/premium` va scritto **solo** da chi ha l'account comprato con quel nick: gli altri non
  riuscirebbero più a entrare. Si rimedia dalla console con `authme freemium NOME`.
- AuthMe già installato prima di questa funzione? In `plugins/AuthMe/config.yml` metti
  `enablePremium: true` sotto `settings` e riavvia.
- **Inventario:** in lobby è vuoto; entrando nell'SMP torna quello di prima. Premi e kit ricevuti
  in lobby arrivano nell'SMP (se l'inventario è pieno aspettano). Quello preso in creativa in
  lobby resta lì. Prima di togliere WestHub metti `inventario-separato: false` e lascia rientrare
  i giocatori, altrimenti il loro inventario resta da parte.
- **Entrate:** il messaggio "è entrato" in lobby si vede solo per VIP e staff, nell'SMP solo per i
  VIP (creator compresi). Si cambia in `plugins/WestHub/config.yml` (`entrate-riservate`).
- In lobby non si vedono i clan, né sopra la testa né nella tab.
- Le skin si cambiano con `/skin` (SkinsRestorer).
- Se dimentichi la password di un giocatore, dalla console: `authme password NOME NUOVA`.

## Plugin WestSMP
| Plugin | Cosa fa | Comandi |
|---|---|---|
| WestBenvenuto | entrata/uscita, titolo, kit al primo ingresso, MOTD, regole | `/regole` `/discord` `/sito` |
| WestChat | chat in piccole maiuscole, menzioni, antispam, antipubblicità, annunci | `/pulisci` `/mutochat` |
| WestBoard | scoreboard, tablist e taghette sopra la testa | `/sb` |
| WestRanghi | 16 ranghi, negozio VIP e invio del resource pack | `/vip` `/westsetup` `/rango NOME RANGO` `/westvip` |
| WestMenu | menu grafico (anche Shift + F) | `/menu` |
| WestRTP | teletrasporto casuale sicuro | `/rtp` |
| WestTombe | gli oggetti restano in una tomba | `/tombe`, staff: `/tombe recupera NOME` |
| WestCombat | blocca le fughe in PvP | automatico |
| WestEconomia | negozio, aste, vendita rapida, scambi sicuri | `/shop` `/ah` `/vendi` `/scambia NOME` |
| WestLavori | 5 lavori con paga e livelli | `/lavori` |
| WestClaim | protezione dei terreni con la pala d'oro | `/claim` |
| WestClan | clan con tag, chat e casa comune | `/clan` `/cc` |
| WestCasse | 4 casse con chiavi, animazione e anteprima | `/casse`, staff: `/cassa` `/chiave` |
| WestPremi | menu premi, premio giornaliero, missioni, premi per ore giocate, zona AFK | `/premi` `/daily` `/missioni`, staff: `/afkzona` |
| WestEventi | taglie, quiz, casse dal cielo, re della collina | `/taglia` `/taglie`, staff: `/evento` |
| WestComfort | zaino, taglio alberi, vene di minerali, ripianta raccolti | `/zaino` `/comodita` |
| WestClassifiche | classifiche e ologrammi | `/classifica`, staff: `/ologramma` |
| WestCosmetici | scie, colore del nome, messaggi di entrata | `/cosmetici` |
| WestHub | lobby d'ingresso: NPC SMP, menu modalità, chat e comandi separati | `/lobby` `/smp`, staff: `/westhub` |
| WestLobby | spawn dell'SMP (medievale, su isole volanti), portale, mondo West, `/fly` | `/spawn` `/fly`, staff: `/westlobby` |
| WestKit | kit VIP a tempo e kit delle casse | `/kit`, staff: `/kit dai NOME KIT` |
| WestNPC | personaggi cliccabili: negozio, aste, vendita, lavori, kit, premi, casse, regole, guida | staff: `/npc` |
| WestAC | anticheat: fly, speed, reach, autoclick, killaura, nuker, piazzamento troppo rapido, avvisi x-ray | staff: `/ac` |
| WestStaff | staff mode, controlli, segnalazioni, punizioni | `/staff` `/sc` `/blocca` `/controlla` `/segnala` `/segnalazioni` `/punisci` `/avvisa` `/storico` `/smuta` `/perdona` |
| WestArene | duelli con arene, corse di cavalli, miniere abbandonate, parkour allo spawn | `/duello` `/corsa` `/miniere` `/parkour` `/attivita` |
| WestFrontiera | mercante itinerante, boss del sabato, cacce al tesoro, gare di pesca | `/mercante` `/boss` `/tesoro` `/pesca` |
| WestCarriera | pass stagionale, titoli in chat, abilità, voti e vote party | `/pass` `/titoli` `/abilita` `/vota` |
| WestPet | pet che ti seguono e cavallo personale | `/pet` `/cavallo` |
| WestRisorse | mondo risorse che si rinnova ogni 7 giorni | `/risorse` |
| WestSociale | profili, amici, pacchi e oggetti mostrati in chat | `/profilo` `/amico` `/pacco` `/mostra` |
| WestExtra | banca, sedie, teste, vita dei mostri, bottiglie di XP, booster | `/banca` `/siediti` `/danni` `/bottiglia` `/booster` |

Ogni plugin si ricarica con `/west<nome> reload` (es. `/westchat reload`).
I messaggi sono nel `config.yml` di ogni plugin: scrivili normali, il font viene applicato da solo
(`piccole-maiuscole: false` lo disattiva). Le lettere accentate restano normali.

## Colore del nome dello staff
Da Helper a Founder il nome ha il colore della taghetta, in chat, nella tab e sopra la testa.
Sopra la testa Minecraft permette solo 16 colori, quindi lì è il più vicino (Mod e SrMod sono
entrambi blu). Per lo staff questo colore vince su quello scelto in `/cosmetici`. Si cambia in
`plugins/WestBoard/config.yml` (`colori-staff`).

## Statistiche sotto il nome
Sotto il nome di ogni giocatore girano due righe, una ogni 7 secondi: **vita · soldi · ore giocate**
e **uccisioni · morti · clan**. Le icone sono nel resource pack. Tempo, colori e righe si cambiano
in `plugins/WestBoard/config.yml` (`sotto-il-nome`). Minecraft mostra la riga sotto il nome solo
entro circa 10 blocchi: è un limite del gioco.

## Le 10 funzioni nuove
| Funzione | Come si usa |
|---|---|
| Profilo | `/profilo NOME`, oppure Shift + clic destro su un giocatore |
| Amici | `/amico aggiungi NOME`, `accetta`, `rimuovi`, `lista`; avviso quando un amico entra o esce |
| Pacchi | `/pacco NOME` spedisce l'oggetto in mano (anche a chi è offline), `/pacco ritira` |
| Mostra oggetto | `/mostra` lo scrive in chat; passandoci sopra si vede la scheda |
| Banca | `/banca deposita 5k`, `preleva tutto`; 1% al giorno sui primi 100.000 |
| Sedersi | clic destro a mani vuote su scale e mezzi blocchi, o `/siediti` |
| Teste PvP | chi viene ucciso da un giocatore lascia la testa (una all'ora per coppia) |
| Danni e vita | numeri sopra il bersaglio e vita dei mostri in basso; `/danni` li spegne |
| Bottiglie di XP | `/bottiglia 10` mette 10 livelli in una bottiglia (serve una bottiglia vuota) |
| Booster | `/booster compra si`: esperienza doppia per tutti per 30 minuti; staff `/booster avvia 60` |

Cifre, tempi e percentuali sono in `plugins/WestExtra/config.yml` e `plugins/WestSociale/config.yml`.

## Spawner, armi, cappelli, clan, eventi
Plugin nuovi: **WestSpawner**, **WestArsenale**, **WestGuardaroba**, **WestCucina**. Le altre funzioni
sono dentro i plugin che c'erano già. Orari sempre in ora italiana, tutti modificabili.

| Funzione | Come si usa | Staff |
|---|---|---|
| Spawner | piccone con Tocco di velluto per prenderli; clic con un altro uguale per impilarli (max 10) | `/westspawner dai NOME MOSTRO` |
| Incantesimi del West | `/incanti` con l'oggetto in mano (soldi + livelli) | |
| Armi leggendarie | `/armi`: revolver, doppietta, lazo, coltello Bowie; polvere da sparo per ricaricare | `/westarsenale dai NOME ARMA` |
| Cappelli 3D | `/cappelli`, solo estetici, nello slot elmo libero | `/westguardaroba dai`, `togli` |
| Cucina | `/cucina` vicino a un falò, fornace o affumicatore | |
| Livelli del clan | `/clan banca`, `/clan livello`, `/clan potenzia si` | |
| Guerre tra clan | ogni giorno alle 21:00: resta da solo col tuo clan nella zona | `/guerra zona crea NOME RAGGIO`, `/guerra avvia` |
| Torneo PvP | ogni giorno alle 20:30 con almeno 4 iscritti, `/torneo entra` | `/torneo apri`, `annulla` |
| Cripta a ondate | `/dungeon`, ondate infinite e un guardiano ogni 5 | `/westarene ricostruisci` |
| Sfida settimanale | `/sfida`, obiettivo di tutto il server, cambia il lunedì | |
| Collezioni | `/collezioni`: consegni minerali, pesci, raccolti e ricevi premi | |
| Inviti | il nuovo scrive `/invitato NOME`; premio a entrambi dopo 3 ore; `/inviti` | |
| Sondaggi | `/sondaggio` e clic sulla risposta | `/sondaggio crea 10 Domanda \| a \| b`, `chiudi` |
| Evento End | sabato alle 18:00 per 2 ore, `/end`; poi il mondo viene cancellato | `/end avvia`, `chiudi` |
| Case e warp | `/home` (o `/case`) e `/luoghi`: menu a icone | |
| Riavvii | `/riavvio` mostra il prossimo | `/riavvio MINUTI`, `annulla` |

### Menu delle case
`/home` senza nome apre il menu; `/home NOME` teletrasporta come sempre. Tre fasce: **Base** 3 case,
**VIP** fino a 5, **Infernal** fino a 10. Clic su una casa per andarci, clic destro per eliminarla
(con conferma), clic su una casa libera per salvarla dove sei, clic sul lucchetto per il negozio VIP.
I numeri vengono letti da `sethome-multiple` in `plugins/Essentials/config.yml`; se li cambi il menu
li segue, ma senza lo sfondo disegnato. Chi perde il VIP tiene le case salvate in più, che restano
bloccate (`case.blocca-oltre-limite` in `plugins/WestMenu/config.yml`).

**Da fare dopo l'aggiornamento**
- Carica su GitHub il nuovo `WestSMP-Pack.zip` (modelli di armi, cappelli e cibi).
- Zone di guerra: senza almeno una zona la guerra non parte.
- La cripta si costruisce da sola al primo avvio. `/dungeon` ora porta lì, non più alle miniere.
- Riavvii a orario: sono **spenti**. Sostituisci `start.bat` / `start.sh` sul server, poi metti
  `riavvii.attivi: true` in `plugins/WestExtra/config.yml`. Con un pannello di hosting controlla
  che il server riparta da solo dopo uno spegnimento.
- Inviti: due giocatori con lo stesso IP non possono invitarsi. Se il server sta dietro un proxy
  che non inoltra gli IP metti `inviti.stesso-ip: true`.
- Evento End: quello che resta nell'End dell'evento viene perso. L'End normale non viene toccato.
- I `config.yml` che hai già non vengono azzerati: le voci nuove non ci compaiono ma valgono i
  valori di serie. Per cambiarle, copiale dal file dentro `plugin/NOME/src/main/resources/`.

## Spawn (spawnsmp) e mondo West
Lo spawn dell'SMP (mondo `spawnsmp`, comando `/spawn`) è un regno medievale su isole volanti:
castello, borgo con la fontana, taverna, mercato, miniera, fattoria, scuderie, arena, portale,
parkour tra le rovine, giardino AFK, velieri volanti e un drago. Su un server nuovo si costruisce
da solo al primo avvio (circa 200.000 blocchi: il server si ferma qualche secondo) e piazza anche
personaggi, classifiche, casse e cartellone VIP. Il portale riporta dov'eri nell'SMP; chi cade
dalle isole torna all'arrivo.

**Se avevi già la vecchia isola:** resta finché non scrivi `/westlobby ricostruisci si`.
Attenzione: cancella le modifiche fatte a mano allo spawn. Fallo a server vuoto.

Scritte fisse: testi in `plugins/WestLobby/config.yml`; per spostarle
`/westlobby scritta NOME su|giu [blocchi]`, `qui` o `reset` (`tutte` per muoverle insieme).
Casse e chiavi hanno modelli propri nella resource pack (`modelli: false` in WestCasse per i blocchi normali).

Il mondo di gioco (`world`) ha deserti, mesa e savane, fiumi, mari e qualche foresta. Lo attiva
`server/bukkit.yml`. **Vale solo per i pezzi di mondo nuovi:** se il server ha già un `world`,
spegnilo, fai una copia di tutto e cancella la cartella `world`, così viene rigenerato.
**Attenzione:** cancellando `world` si perdono costruzioni, inventari ed ender chest di tutti
(e vanno azzerati claim, case, warp e casse piazzate lì). Fallo solo se il server non è ancora aperto.
Nether ed End restano normali. Se avevi già un `bukkit.yml` tuo, non sostituirlo: aggiungi solo
le righe `worlds:` di quello nuovo.

Il bordo del mondo è di 10.000 blocchi (`bordo-mondo` in `plugins/WestLobby/config.yml`).

## Personaggi (NPC)
Allo spawn ci sono già tutti, con il cartello fermo sopra la testa. Per metterne uno altrove mettiti nel punto e
guarda dove deve guardare lui e scrivi `/npc crea negozio` (`/npc lista` per i tipi, `/npc rimuovi` toglie il più vicino).
Nomi e comandi in `plugins/WestNPC/config.yml`.

## Negozio VIP
`/vip` apre il menu con VIP (5€), Westside (10€) e Infernal (15€); allo spawn tutta la parete del
padiglione VIP è un tabellone (15×9 blocchi) con personaggi, prezzi e vantaggi.
Se lo spawn era già costruito, scrivi `/westlobby ricostruisci si` per allargare la parete e
installa la nuova pack. In `plugins/WestRanghi/config.yml`:
- `vip.store`: il link `https://` del tuo store. Finché è vuoto, il giocatore viene mandato su Discord.
- `vip.pacchetti`: nomi, prezzi e vantaggi mostrati. Cambiare il testo **non** cambia i permessi.
  Tabellone e menu sono disegnati nella pack: dopo aver cambiato testi o prezzi in
  `plugin/WestRanghi/src/main/resources/config.yml` lancia `python strumenti/genera_pack.py`
  e carica la nuova pack.

Il pagamento non avviene nel gioco: dopo l'acquisto dai il rango con `rango NOME vip` (o fallo fare
allo store, tipo Tebex). Cartellone altrove: `/westvip cartellone crea` (e `rimuovi`).

Le regole di Mojang vietano di vendere vantaggi che danno un vantaggio sugli altri giocatori:
controlla i pacchetti prima di mettere in vendita
(https://www.minecraft.net/article/commercial-usage-guidelines-updated).

## Menu disegnati
Menu principale (`/menu`), Battle Pass (`/pass`), livelli, premi (`/premi`), premio giornaliero
(`/daily`), missioni (`/missioni`) e negozio VIP hanno grafica e icone nella resource pack.
Senza pack si vedono quadratini nel titolo e i pulsanti grandi restano vuoti: **dopo ogni
aggiornamento ricarica la nuova pack** insieme ai plugin.

## Kit
- **A tempo** (`/kit`): VIP ogni 12 ore, Westside ogni 24, Infernal ogni 48. Chi ha un rango più
  alto può prendere anche quelli sotto.
- **Delle casse**, dal più scarso al più forte: Vagabondo, Cowboy, Minatore, Sceriffo,
  Fuorilegge, Pistolero, Re del West, Leggenda. Se l'inventario è pieno restano in `/kit`.
- Contenuto e tempi in `plugins/WestKit/config.yml`; probabilità in `plugins/WestCasse/config.yml`.

## Fly in lobby e allo spawn
VIP, Westside, Infernal, Media, YouTuber, Partner e staff possono usare `/fly` **solo in lobby e
allo spawn**: nel mondo SMP si spegne da solo, senza danni da caduta. Admin e superiori volano
ovunque.

## Portale e /rtp
Il portale dello spawn porta sempre nel mondo SMP, nel punto in cui eri rimasto (se venivi dal
mondo risorse o dalle arene, torni all'ultimo punto nell'SMP o allo spawn del mondo). `/rtp`
scritto allo spawn parte subito e ti porta in un punto a caso dell'SMP; funziona anche nel mondo
risorse. In lobby non si usa.

## Attività
Arene, pista, miniere e parkour si costruiscono da sole al primo avvio: non c'è niente da
preparare. Se lo spawn era già costruito, `/westlobby ricostruisci si` aggiunge il nuovo
personaggio **Capo spedizioni** (menu delle attività).

| Attività | Come funziona | Staff |
|---|---|---|
| Duelli | `/duello NOME`; chi perde non muore, pozioni, cibo e frecce si consumano | `/westarene ricostruisci` |
| Corse | `/corsa`, cavalli prestati, premio con almeno 2 fantini | |
| Miniere | `/miniere`, fino a 4 giocatori, ondate e boss finale, una volta l'ora | |
| Parkour | `/parkour` allo spawn, checkpoint, classifica, premio giornaliero | |
| Mercante | ogni 90 minuti per 10 minuti, offerte rare in quantità limitata | `/mercante arriva`, `via`, `posizione` |
| Bandito | sabato alle 21:00 (ora italiana) | `/boss evoca`, `via`, `posizione` |
| Tesori | `/tesoro` costa 250$, segui la freccia con la mappa in mano | |
| Gara di pesca | ogni 2 ore per 5 minuti, vince il pesce più lungo | `/pesca avvia`, `ferma` |
| Mondo risorse | `/risorse`, si rinnova ogni 7 giorni | `/risorse reset si` |

Il mercante compare vicino allo spawn del mondo di gioco (`/setworldspawn`); il Bandito in un punto
a caso fra 150 e 250 blocchi, a meno di non fissarlo con `/boss posizione`.

**Pass:** 60 giorni, 30 livelli. Il premium si compra con i soldi di gioco (`/pass premium`), è
incluso dal rango VIP in su (permesso `westpass.premium`) e lo staff può darlo con `/pass dai NOME`.

**Voti:** serve il plugin **NuVotifier** (o una sua versione aggiornata come azuvotifier), da
scaricare a parte e collegare ai siti di classifiche. Metti i tuoi link in
`plugins/WestCarriera/config.yml` (`voti.siti`). Senza NuVotifier si può usare da console
`votoricevuto NOME`.

**Mondo risorse:** quando si rinnova viene cancellato per sempre, comprese casse e tombe. Dentro
non si possono salvare case o warp.

## Annunci
Uno ogni 5 minuti (`plugins/WestChat/config.yml`). Quelli con Discord e sito partono solo dopo
aver scritto i link in `plugins/WestBenvenuto/config.yml`.

## Anticheat
WestAC avvisa lo staff (da helper) e annulla l'azione sospetta; con `/ac info NOME` si vede lo
storico, `/ac avvisi` zittisce gli avvisi. `/ac reset NOME` e `/westac reload` sono da sradmin.
Di base **non espelle e non banna** nessuno.
È una protezione di base: contro cheat evoluti affianca **GrimAC** (gratuito, su Modrinth) e in
quel caso spegni in `plugins/WestAC/config.yml` volo, velocita, distanza e killaura, per non
avere due controlli sulle stesse cose.

**Anti X-ray di Paper (consigliato):** dopo il primo avvio apri `config/paper-world-defaults.yml`
e nella sezione `anticheat` → `anti-xray` metti `enabled: true` e `engine-mode: 2`
(liste complete su docs.papermc.io/paper/anti-xray). Poi riavvia.

## Da preparare in gioco
| Cosa | Come |
|---|---|
| Casse | già pronte allo spawn; altre: guarda un blocco e scrivi `/cassa crea comune` (o raro, epico, leggendario) |
| Chiavi | `chiave dai NOME TIPO` oppure `chiave tutti TIPO` |
| Zona AFK | già pronta allo spawn; per spostarla: `/afkzona imposta 5` |
| Classifica fluttuante | soldi e tempo già allo spawn; altre: `/ologramma crea uccisioni` (o morti) |
| Re della collina | mettiti al centro: `/evento kothqui 6` |

Gli eventi partono da soli ogni 30 minuti con almeno 2 giocatori (`plugins/WestEventi/config.yml`).
A 50 ore di gioco WestPremi regala il rango VIP: per toglierlo modifica
`plugins/WestPremi/config.yml`.

## Come usare le comodità
- **Alberi e minerali:** tieni Shift e rompi un tronco (con l'ascia) o un minerale (col piccone).
- **Raccolti:** raccogli una coltura matura con la zappa in mano e viene ripiantata.
- Ognuno può spegnerle con `/comodita`.

## Vantaggi dei ranghi
| Rango | Zaino | Claim / blocchi | Lavori | Aste | Kit | Fly lobby/spawn |
|---|---|---|---|---|---|---|
| membro | 1 riga | 3 / 10.000 | 2 | 5 | — | no |
| vip, media | 2 righe | 5 / 20.000 | 3 | 10 | VIP | sì |
| westside, youtuber, partner | 3 righe | 10 / 40.000 | 3 | 15 | + Westside | sì |
| infernal, helper | 4 righe | 15 / 80.000 | 4 | 20 | + Infernal | sì |
| staff (da mod ad admin) | 5 righe | come infernal | 4 | 20 | tutti | sì (admin ovunque) |
| manager, owner, founder | 6 righe | 25 / 150.000 | 5 | 30 | tutti | ovunque |

## Ranghi
default (membro), vip, westside, infernal, media, youtuber, partner, helper, srhelper, mod,
srmod, admin, sradmin, manager, owner, founder. Permessi in `plugins/WestRanghi/config.yml`.
Solo owner e founder hanno tutti i permessi.

## Resource pack
`WestSMP-Pack.zip` deve stare nella cartella principale del repository (pubblico):
WestRanghi la scarica da lì e la invia a chi entra. Contiene taghette, logo, icone, menu e modelli.
Per rigenerarla dopo modifiche: `python strumenti/genera_pack.py`.
Dopo un aggiornamento carica su GitHub il nuovo `WestSMP-Pack.zip`.

## Plugin base scaricati
LuckPerms, VaultUnlocked (sostituto di Vault), EssentialsX, LPC, PlaceholderAPI, WorldEdit,
WorldGuard, CoreProtect, Chunky, ViaVersion, AuthMe (login), PacketEvents (per `/premium`) e SkinsRestorer (skin).
**Non installare EssentialsXSpawn:** il suo `/spawn` si scontra con quello di WestLobby.

## Prima di aprire il server
- Metti il link vero del Discord e del sito in `plugins/WestBenvenuto/config.yml` (sezione `link`).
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
