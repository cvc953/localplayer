# Changelog

Tutte le modifiche rilevanti di questo progetto saranno documentate in questo file.

Il formato si basa su [Keep a Changelog](https://keepachangelog.com/en/1.0.0/)
e questo progetto aderisce al [Semantic Versioning](https://semver.org/).

## [Non pubblicato]

## [1.1.7] - 2026-12-14

### Aggiunto

- 🎵 La barra di avanzamento ondulata ora ha un indicatore circolare nella posizione attuale, e toccarla o trascinarla cade esattamente dove hai indicato
- 🌐 I testi TTML mostrano la traduzione sotto la riga originale, letta dalle traduzioni incorporate nel file stesso (stile Apple Music)
- 🔤 La pronuncia (romanizzazione) dei testi scritti in un altro alfabeto appare sincronizzata parola per parola come riga secondaria più piccola, mostrata solo quando differisce dall'originale

### Modificato

- ⚡ I testi sincronizzati vengono disegnati senza ricomporre l'intera schermata a ogni frame: l'avanzamento delle sillabe invalida solo il disegno del testo, così il lettore fa meno lavoro e i testi rispondono più in fretta

### Corretto

- 🐛 Le righe di testo cantate contemporaneamente (duetti o cori) si evidenziano ciascuna al proprio momento: il riempimento non dipende più da quale riga è attiva
- 🐛 I testi TTML con un blocco per voce non mostrano più righe fuori ordine: vengono ordinati per timestamp prima di essere mostrati
- 🐛 L'app non si chiude più quando viene premuto un tasto multimediale (Bluetooth o cuffie) con l'app chiusa: è stato rimosso un broadcast receiver che il sistema usava solo in quel caso e che non aveva alcun service associato
- 🐛 I brani brevi tornano a comparire nella libreria: è stato rimosso il filtro di durata minima di 30 secondi che la scansione aveva applicato di nuovo, nonostante fosse già stato eliminato
- 🐛 L'app non si chiude più su Android 12 o precedente all'apertura di un album, artista, genere o playlist: la decodifica dei parametri di navigazione usava un'API Java disponibile solo da Android 13
- 🐛 Il widget non si chiude più su Android 7.0 e 7.1 durante l'aggiornamento o il tocco di un controllo: l'intent del servizio viene ora creato con l'API disponibile su quella versione

## [1.1.6] - 2026-11-18

### Corretto

- 🐛 F-Droid torna a rilevare gli aggiornamenti: la versione dell'APK è ora scritta come un valore letterale che il suo verificatore può leggere, invece di un'espressione che non può valutare
- 🐛 Il trascinamento nella coda di riproduzione torna a cambiare davvero l'ordine dei brani successivi: il nuovo ordine ora arriva anche al lettore, non solo alla lista mostrata

## [1.1.5] - 2026-11-09

### Aggiunto

- 🛡️ Segnalazione degli errori: quando l'app si chiude per un'eccezione non gestita, salva i dettagli e li mostra al successivo avvio con un'opzione per copiarli, così il problema può essere segnalato senza strumenti di sviluppo
- 🔍 Analisi statica con CodeQL su ogni pull request e su ogni push a `master`, per individuare problemi di sicurezza prima del merge

### Corretto

- 🐛 La libreria non resta più vuota quando il sistema restituisce colonne nulle durante la lettura della memoria: ogni riga viene elaborata in modo indipendente, la query prova tutti i volumi disponibili e una scansione fallita conserva la libreria precedente invece di cancellarla (issue #59)
- 🐛 Gli aggiornamenti tornano a essere rilevati su F-Droid: la versione dell'APK ora deriva dal tag git quando la build non riceve la proprietà `appVersionName`, invece di ricadere su un valore fisso obsoleto
- 🐛 La scheda Informazioni mostra la versione realmente installata invece di un numero fisso

## [1.1.4] - 2026-10-29

### Corretto

- 🐛 I testi dei file TTML con timestamp in secondi puri (`20.333` invece di `0:20.333`) non restano più bloccati: il parser li interpretava come tempo zero, quindi la vista si fermava sull'ultima riga fino al primo timestamp completo

## [1.1.3] - 2026-10-26

### Corretto

- 🐛 I brani su una scheda SD vengono ora rilevati correttamente: l'app interrogava solo il volume di memoria interna, quindi le cartelle configurate su una SD restituivano una libreria vuota e un conteggio errato dei brani in Impostazioni
- 🐛 Rimosso il breve stacco audio quando l'Activity viene ricreata durante la riproduzione (avveniva con la casualità attivata: la coda veniva rimescolata e il player riavviato)

### Modificato

- 🔒 Ridotti i permessi dell'app da 8 a 4: rimossi `ACCESS_NETWORK_STATE`, `WAKE_LOCK` e `RECEIVE_BOOT_COMPLETED`, aggiunti da una dipendenza inutilizzata. L'app non dichiara più permessi di rete

## [1.1.2] - 2026-10-02

### Aggiunto

- 🎵 Widget del player con controlli di riproduzione, brano corrente e copertina
- ⏱️ Timer di spegnimento per interrompere automaticamente la riproduzione
- ↕️ Riordinamento configurabile delle schede di navigazione
- 📂 Apertura dei file audio dai gestori file
- 🎛️ Nuovo stile "Solo icona" per il pulsante riproduzione/pausa
- 🧠 Caricamento delle copertine con cache e ridimensionamento per ridurre l'uso della memoria
- 🔄 Sincronizzazione della libreria in tempo reale: i brani aggiunti, rimossi o modificati compaiono subito in Brani, Album, Artisti, Generi e Playlist, senza riavviare l'app né aggiornare manualmente
- 👁️ Rilevamento delle modifiche di MediaStore mentre l'app è aperta (con debounce) e validazione automatica al ritorno in primo piano (copre i file copiati via USB/MTP)

### Cambiato

- 🗂️ La libreria è ora un'unica fonte di verità reattiva condivisa da tutte le categorie (prima ogni schermata manteneva la propria copia)
- 💾 La cache dei brani viene validata rispetto a MediaStore prima dell'uso (firma della libreria) e ora conserva frequenza di campionamento, tipo MIME e data di modifica
- ⏱️ Filtro uniforme di durata minima (30 s): prima scansione, aggiornamento automatico e manuale restituiscono lo stesso insieme di brani (le tracce sotto i 30 s non vengono più elencate)
- 🔕 Gli aggiornamenti in background non mostrano più l'indicatore di scansione a schermo intero

### Corretto

- 🐛 I brani delle cartelle rimosse nelle Impostazioni scompaiono dalla libreria (prima la cache non veniva invalidata)
- 🐛 Le informazioni audio (frequenza di campionamento e tipo MIME) non vengono più perse al ricaricamento della cache
- 🧹 Rimossi l'observer e la logica di ri-scansione duplicata in `MainViewModel`

### Ringraziamenti

- 🙏 Grazie a [RGBearMD](https://github.com/RGBearMD) per essere sponsor del progetto
- 🙏 Grazie a [LuisL16-ui](https://github.com/LuisL16-ui) per il contributo tramite una pull request

## [1.1.0]

### Aggiunto

- ✏️ Modifica metadati e copertina dei brani (titolo, artista, album, genere, anno, traccia, disco, immagine) dal player
- ✏️ Modifica metadati e copertina di album completi dalla schermata dettaglio album
- 🏷️ Nuova scheda Generi con vista configurabile e schermata di dettaglio
- 🎨 Selettore colore accento personalizzato con input codice HEX
- ⚙️ Menu Impostazioni e Informazioni nelle schermate Album, Artisti e Playlist
- 🔤 Nuove opzioni di ordinamento: Artista Z-A e Aggiunto di recente
- 🔗 Collegamento a TimeLyr nei testi sincronizzati
- ❌ Eliminazione brani
- 🎤 Rilevamento tracce strumentali nei testi

### Modificato

- 🔄 Schede di navigazione ora configurabili (mostra/nascondi ogni scheda dalle Impostazioni)
- 🔀 Pulsanti riproduzione casuale e sequenziale ora operano sulla schermata corrente (Album, Playlist, Generi) invece che sull'intera libreria
- 🎨 Pulizia dei log di debug per ridurre il consumo batteria

### Corretto

- 🔋 Ridotto il consumo batteria — corretto polling del progresso, coroutine leak e osservatori duplicati
- 📋 Corretto il conflitto tra drag-to-reorder e selezione multipla nel dettaglio playlist
- 🐛 Corretto il selettore colore che non applicava il valore HEX personalizzato
- 🔄 Corretta la gestione della colonna GENERE nulla in tutti i metodi di scansione
- 🗑️ Correzione eliminazione brani su Android 11+ (archiviazione con ambito)
- 🖼️ Correzione modifica copertina su Android 11+ (archiviazione con ambito)
- 📝 Corretta la rilevazione testi in testo semplice (non più mostrati come sincronizzati)
- 🧹 Rimossi riferimenti a sistema skin inesistente dai changelog

## [1.0.11]

### Modificato

- 🔎 Migrazione delle barre di ricerca alla SearchBar nativa Material3 (con apertura automatica della tastiera)
- 🧩 Estrazione e riuso del componente di selezione multipla brani nelle schermate di dettaglio
- 🏁 Nuova opzione nelle Impostazioni per scegliere la scheda iniziale (Brani/Album/Artisti/Playlist)
- 🎛️ Valori predefiniti interfaccia aggiornati: barra serpentina, copertina arrotondata e pulsanti Material3

### Corretto

- 🐛 Corretto il riordinamento manuale della coda con shuffle attivo (niente reshuffle indesiderato)
- 🐛 Correzioni edge-to-edge per barra inferiore e mini player con navigazione gestuale e a 3 pulsanti

## [1.0.10]

### Aggiunto

- 🔄 Riordinamento dei brani nelle playlist tramite trascinamento (drag-to-reorder)
- 🔊 Visualizzazione della frequenza di campionamento e del tipo MIME nelle info del brano
- 🎛️ Opzioni di personalizzazione del player: stili della barra di progresso (classico, lineare, serpentino) e stili del pulsante di riproduzione
- 🖼️ Supporto di immagini personalizzate per le playlist (URI immagine)
- 📸 Screenshot aggiuntivi per i metadati del Play Store

### Modificato

- ♻️ Refactoring completo di LyricScreen per una migliore manutenibilità
- ⚙️ Schermata impostazioni ampliata con nuove opzioni di personalizzazione

### Corretto

- 🐛 Varie correzioni alle interazioni UI nelle intestazioni di album e playlist

## [1.0.9]

### Aggiunto

- 📱 Adattamento del PlayerScreen per tablet: layout reattivo landscape/portrait
- 🖼️ In landscape: copertina a sinistra, controlli a destra
- 📏 BottomSheetScaffold ora occupa tutta la larghezza su tablet (sheetMaxWidth)
- 🔍 Rilevamento tablet con ridimensionamento di font, pulsanti e spaziature

### Modificato

- 📐 Soglia landscape ridotta da >1.6 a >1.5 per rilevare tablet 1280x800
- 🔘 Dimensione pulsanti basata su minOf(larghezza, altezza) invece di screenWidth
- 🎨 Regolazione font e spazi in SongTitleSection e PlayerControls per tablet

### Corretto

- 🐛 Playlist con nomi di più parole non mostravano i brani (decodifica URL nella navigazione)

## [1.0.8]

### Aggiunto

- 🌐 Localizzazione completa in spagnolo, inglese e italiano in tutta l'app
- 🗣️ Gestione globale della preferenza della lingua da MainActivity e SettingsScreen
- 📂 Flusso dei permessi di archiviazione e selezione cartella adattati per l'i18n
- 🖼️ Screenshot aggiornati per le varianti pubblicate in inglese
- 📋 Operazioni di coda estese per aggiungere tutti i brani senza duplicati e mantenere la riproduzione successiva

### Modificato

- ⚙️ Refactor di MainActivity, SettingsScreen e varie schermate principali per supportare l'i18n
- 🎨 Pulizia delle stringhe hardcoded in album, artisti, playlist, testi, equalizzatore e schermate di dettaglio
- 📱 Aggiustamenti alla navigazione e ai componenti UI per un'esperienza coerente tra le lingue

### Corretto

- 🐛 Correzione dei toast, dei conteggi dei brani e delle etichette delle azioni ancora da localizzare
- 🐛 Prevenzione dei duplicati quando si riproduce il brano successivo in coda

### Tecnico

- Implementazione di `LocaleUtil` e persistenza della lingua in `AppPrefs`
- Migliorati i test della logica di coda in `PlaybackQueueLogicTest`

## [1.0.7] - 2026-05-03

### Aggiunto

- 🇪🇸🇺🇸 Localizzazione completa in inglese e spagnolo con metadati e immagini
- 📲 Icone dell'app aggiornate per inglese e spagnolo
- 🍞 Toast per le azioni di coda in Albums, Artists, Playlists e MusicScreen
- 👆 Azione swipe-left in DraggableSwipeRow per aggiungere i brani alla fine della coda
- 📂 Migliorate MusicScreen, PlaylistsScreen, PlaylistDetailScreen e SettingsScreen
- 📋 Fastlane spostato nella root del repository per compatibilità con i manutentori di F-Droid

### Modificato

- ⚙️ Refactor di MusicScreen e PlaylistsScreen con funzionalità avanzate
- 🎨 UI delle schermate migliorata con funzionalità aggiuntive

### Corretto

- 🐛 Inclusione dei metadati delle dipendenze disabilitata in APK e bundle
- 🐛 Aggiornati i messaggi toast per una coerenza nell'aggiunta alla coda
- 🐛 Ottimizzati gli aggiornamenti di progresso e la sincronizzazione della posizione dei testi
- 🐛 Regolata la durata delle animazioni dei gesti di trascinamento
- 🐛 Corretta l'opacità del colore dei testi inattivi
- 🐛 Corretto il rendering del messaggio toast in ArtistDetailScreen
- 🐛 Corretto un bug che faceva collassare tra loro i testi giapponesi

### Tecnico

- 🏗️ ViewModel dedicati per le funzionalità avanzate delle schermate

## [1.0.5] - 2026-03-25

### Aggiunto

- 🎨 Selezione dinamica del colore di accento nella schermata impostazioni
- 📱 Screenshot dell'app per Play Store (album, libreria, testi, player) in inglese e spagnolo
- 📄 Metadati Fastlane per la pubblicazione su Play Store (EN e ES)

### Modificato

- 🎨 Refactor della gestione dei temi per supportare colori di accento personalizzati
- 💾 Persistenza del colore di accento selezionato nelle preferenze

### Corretto

- 🐛 Il parser TTML considerava come una sola parola più parole separate da `-`

### Tecnico

- Documentazione Openspec per l'integrazione bottom-sheet (pianificazione)

## [1.0.4] - 2026-03-23

### Aggiunto

- 🎵 Supporto ai testi TTML (sillabe sincronizzate, word-by-word, animazioni a punti per i gap strumentali)
- 🎛️ Equalizzatore integrato con gestione dei preset utente e persistenza dello stato
- 📂 Gestione delle cartelle musicali tramite FolderViewModel
- 🎤 Supporto per le voci secondarie nei testi sincronizzati
- 🔤 Scroller alfabetico nelle schermate album, artisti e brani
- 🎨 Colori dinamici del player e dei testi basati sulla luminanza dello sfondo
- ⚙️ Toggle dei colori dinamici nella schermata impostazioni
- 🔄 Auto-scan della libreria con debounce per evitare scan non necessari
- 💿 Brani caricati raggruppati per album e artista (AlbumViewModel)
- ▶️ Riproduzione diretta per artista (playArtist)
- 🔁 Modalità repeat sincronizzata tra PlayerController e PlaybackViewModel
- 🔊 Gestione dell'audio focus nel player
- 📋 Preferenze di ordinamento delle playlist persistite
- 📦 Esportazione e importazione delle playlist da e verso file JSON
- ➕ Creazione di nuove playlist e aggiunta di brani dal dialog del player
- ⭐ Funzionalità preferiti per i brani
- 🔍 Menu a tendina in album e artisti per le opzioni di riproduzione
- 🎵 Track number e disc number nel modello dati dei brani

### Modificato

- 🧭 Architettura di navigazione refactorizzata a Navigation Compose
- 🖥️ UI del player completamente ridisegnata
- 📊 Logica di riproduzione delegata a PlaybackViewModel per un'architettura più pulita
- 🎛️ Equalizzatore refactorizzato in un EqualizerViewModel dedicato
- 🎨 Sistema dei temi migliorato con ExtendedColors e gestione coerente dei colori
- ⚙️ Schermata impostazioni refactorizzata con toggle per equalizzatore e colori dinamici
- 🎯 Gestione del drag nelle liste di brani migliorata per maggiore reattività
- 📱 Gestione della status bar refactorizzata in MainActivity

### Corretto

- 🐛 Calcolo della durata dei gap nell'animazione a punti dei testi
- 🐛 Errori di compilazione Kotlin e miglioramenti della reattività della UI
- 🐛 Gestione del rapporto d'aspetto nella schermata del player
- 🐛 Scroll dei testi che non si centrava correttamente sulla posizione corrente
- 🐛 Inizializzazione dell'equalizzatore al cambio di sessione audio
- 🐛 Normalizzazione dei nomi degli album per un matching migliore

### Eliminato

- 🗑️ Dipendenze non utilizzate di Firebase Crashlytics ed ExoPlayer
- 🗑️ Codice commentato e componenti Spacer non necessari

### Tecnico

- ViewModel dedicati: Artist, Equalizer, Folder, Lyrics, Playback, Player, Playlist, Settings
- Parser TTML con supporto alle sillabe continue e unione delle parole tra righe
- Auto-scan della libreria nei ViewModel con debounce
- Estrazione automatica del changelog nel workflow GitHub Actions

## [1.0.0] - 2026-01-25

### Aggiunto

- 🎵 Riproduzione musicale locale
- 📝 Supporto ai testi sincronizzati (formato LRC)
- 📋 Gestione della coda di riproduzione con riordino
- 🔍 Ricerca per titolo e artista
- 🔀 Modalità casuale (shuffle)
- 🔁 Modalità repeat (una canzone, tutte)
- 📊 Visualizzazione del formato audio e del bitrate
- 🔄 Rilevamento automatico dei nuovi brani
- 🎨 Interfaccia moderna con Material Design 3
- 📱 Controlli nella notifica e nella schermata di blocco
- 🎯 Miniplayer per un controllo rapido
- 📂 Ordinamento dei brani (A-Z, Z-A, per artista)
- ℹ️ Schermata Informazioni con dettagli sull'app
- 🔄 Aggiornamento manuale della libreria
- 📱 Supporto da Android 7.0 (API 24)

### Tecnico

- Architettura MVVM
- Jetpack Compose per la UI
- Kotlin Coroutines per le operazioni asincrone
- ContentObserver per rilevare i cambiamenti nella libreria
- Cache JSON per un caricamento rapido
- MediaSession per i controlli multimediali di sistema

---

## Formato del Changelog

### Tipi di modifica

- `Aggiunto` per nuove funzionalità
- `Modificato` per cambiamenti a funzionalità esistenti
- `Deprecato` per funzionalità che saranno rimosse
- `Eliminato` per funzionalità rimosse
- `Corretto` per correzioni di bug
- `Sicurezza` per correzioni di vulnerabilità

[Unreleased]: https://github.com/cvc953/localplayer/compare/v1.1.7...HEAD
[1.1.7]: https://github.com/cvc953/localplayer/compare/v1.1.6...v1.1.7
[1.1.6]: https://github.com/cvc953/localplayer/compare/v1.1.5...v1.1.6
[1.1.5]: https://github.com/cvc953/localplayer/compare/v1.1.4...v1.1.5
[1.1.0]: https://github.com/cvc953/localplayer/compare/v1.0.11...v1.1.0
[1.0.11]: https://github.com/cvc953/localplayer/compare/v1.0.10...v1.0.11
[1.0.7]: https://github.com/cvc953/localplayer/compare/v1.0.5...v1.0.7
[1.0.5]: https://github.com/cvc953/localplayer/compare/v1.0.4...v1.0.5
[1.0.4]: https://github.com/cvc953/localplayer/compare/v1.0.0...v1.0.4
[1.0.0]: https://github.com/cvc953/localplayer/releases/tag/v1.0.0
