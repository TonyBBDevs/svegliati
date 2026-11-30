# Svegliati!

App Android che ti aiuta a non aprire i social per abitudine. Quando apri un'app che hai
scelto di bloccare, Svegliati mostra uno schermo nero con un countdown e una domanda
("Sei qui per un messaggio o per scrollare?"). Finito il countdown decidi tu: **ESCI** oppure
**Entra lo stesso**.

Gratis, senza pubblicità, senza account e **senza permesso Internet**: nessun dato lascia
il telefono.

*English: Svegliati ("wake up") is a small, ad-free, offline Android app that shows a short
countdown screen when you open an app you chose to limit. The UI is in Italian; code
comments are in Italian too. Licensed GPL-3.0-or-later.*

## Funzionalità

- Scelta delle app da bloccare tra quelle installate (al primo avvio vengono proposti i social più comuni).
- Per ogni app: titolo e frase dello schermo di blocco (preset "Gentile" e "Brutale"),
  durata base del countdown (5–60 s), aumento del timer, interruttore attivo/disattivo.
- Il countdown raddoppia a ogni "Entra lo stesso" della giornata (massimo 60 s) e riparte
  a mezzanotte. Rinunciare non lo fa crescere.
- Dopo "Entra lo stesso" si naviga liberamente nell'app; il blocco torna quando la si riapre.
- Contatori giornalieri per app: tentativi, entrate, rinunce, minuti di utilizzo (ultimi 30 giorni).

## Privacy

Svegliati usa l'**API Accessibilità** (`AccessibilityService`) solo per sapere quale app è
in primo piano. Il servizio ascolta solo `TYPE_WINDOW_STATE_CHANGED`, ha
`canRetrieveWindowContent="false"` e non legge mai il contenuto dello schermo. Prima
dell'attivazione l'app mostra una schermata di consenso.
Il manifest non dichiara alcun permesso; backup e trasferimento tra dispositivi sono disattivati.
Dettagli: [docs/privacy.md](docs/privacy.md).

## Compilare

Requisiti: JDK 17 o successivo, Android SDK con la piattaforma 36 (indicata da
`ANDROID_HOME` oppure da `sdk.dir` in `local.properties`). Nessun altro servizio: le
dipendenze di build arrivano solo da Google Maven (plugin Android) e Maven Central.

```bash
./gradlew test
```
```bash
./gradlew assembleDebug
```
APK di debug: `app/build/outputs/apk/debug/app-debug.apk`

```bash
./gradlew assembleRelease
```
Senza chiave produce un APK di rilascio **non firmato** (R8 attivo).
Per firmare: copia `keystore.properties.esempio` in `keystore.properties` (escluso da git) e
leggi [docs/firma-e-rilascio.md](docs/firma-e-rilascio.md).

Vincoli del progetto: Kotlin, nessuna libreria AndroidX o esterna (solo il framework
Android, `org.json`, `SharedPreferences`); unica dipendenza JUnit per i test.

## Installazione da APK

Su Android 13 e successivi, per le app installate fuori dal Play Store il telefono può
bloccare l'attivazione del servizio di accessibilità ("All'app è stato negato l'accesso").
Soluzione: prova ad attivarlo una volta, poi *Impostazioni → App → Svegliati → ⋮ →
Consenti impostazioni con restrizioni*, e riattivalo. Se l'app non arriva dal Play Store,
lo spiega da sola: con un collegamento nella scheda "non attivo" e con un aiuto che si apre
quando torni dalle impostazioni Accessibilità senza essere riuscito ad attivarla.

## Struttura

```
app/src/main/java/io/github/tonybbdevs/svegliati/
├── core/      logica pura in Kotlin, senza Android (testata con JUnit)
│   ├── TracciatoreSessione.kt  sessione, tentativi, entrate, pause a schermo spento
│   ├── Timer.kt                min(base × 2^entrate, 60)
│   ├── Calendario.kt           giorno locale e divisione a mezzanotte
│   └── StoricoApp.kt, RiepilogoGiorno.kt, ImpostazioniApp.kt
├── data/      SharedPreferences + JSON (impostazioni, statistiche, sessione aperta)
├── service/   BlockerService: AccessibilityService, filtra gli eventi
├── ui/        Activity (principale, scelta app, impostazioni, consenso, blocco)
└── Motore.kt  collega logica pura, archivi e schermo di blocco
app/src/test/  test JUnit della cartella core/
docs/          privacy, firma, F-Droid, screenshot
fastlane/      testi e immagini per F-Droid (metadata/android/it-IT)
```

## Firma degli APK

Gli APK ufficiali (Play Store, GitHub, F-Droid) sono firmati con la stessa chiave.
Impronta SHA-256 del certificato: `[DA INSERIRE DOPO AVER CREATO LA CHIAVE]`

## Contribuire

Segnalazioni e proposte sono benvenute nelle issue. Per il codice: commenti in italiano,
testi dell'interfaccia in `res/values/strings.xml`, nessuna nuova dipendenza, test JUnit
per la logica in `core/`. Le traduzioni vanno in `res/values-xx/strings.xml`.

## Licenza

Copyright © 2026 TonyBBDevs

Questo programma è software libero: puoi ridistribuirlo e/o modificarlo secondo i termini
della GNU General Public License pubblicata dalla Free Software Foundation, versione 3 della
licenza oppure (a tua scelta) qualunque versione successiva.
Questo programma è distribuito nella speranza che sia utile, ma SENZA ALCUNA GARANZIA.
Testo completo in [LICENSE](LICENSE). SPDX: `GPL-3.0-or-later`.
