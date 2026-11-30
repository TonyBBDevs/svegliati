# Pubblicare Svegliati su F-Droid

F-Droid compila l'app **dal codice sorgente** sui propri server. Il progetto è già predisposto:

- si compila da zero con `./gradlew` senza servizi proprietari (solo Google Maven per il
  plugin Android e Maven Central). Verificato con una cache Gradle vuota;
- nessuna libreria di tracciamento o pubblicità, nessun permesso: nessuna "Anti-Feature" prevista;
- `dependenciesInfo` disattivato (niente blocco cifrato con chiave Google nell'APK);
- licenza GPL-3.0-or-later (`LICENSE`), metadati in `fastlane/metadata/android/it-IT/`;
- build riproducibile: due compilazioni da cartelle e cache diverse danno un APK
  identico byte per byte (con lo stesso JDK e gli stessi build-tools).

## Passi

1. **Pubblica il codice** su GitHub (o GitLab/Codeberg) con questa licenza.
2. **Crea un tag** per ogni versione: `v1.0.0` per `versionName 1.0.0` / `versionCode 5` (i valori in `app/build.gradle.kts`).
3. **Allega l'APK firmato** con la tua chiave alla release del tag (`./gradlew assembleRelease`),
   chiamandolo per esempio `svegliati-1.0.0.apk`. Serve per la firma riproducibile (sotto).
4. **Proponi l'app** a F-Droid: fai un fork di <https://gitlab.com/fdroid/fdroiddata>, aggiungi
   `metadata/io.github.tonybbdevs.svegliati.yml` (bozza qui sotto) e apri una merge request.
   In alternativa apri una "Request For Packaging" su <https://gitlab.com/fdroid/rfp>.
5. I revisori di F-Droid controllano licenza, dipendenze e build; i tempi variano da giorni a settimane.

## Firma: F-Droid o la tua

- **Default**: F-Droid firma l'APK con una **sua** chiave. Chi installa da F-Droid non può poi
  aggiornare da Play (firma diversa) e viceversa.
- **Build riproducibile con la tua firma** (consigliato, è il motivo per cui su Play usiamo
  la *tua* chiave): F-Droid compila, verifica che il risultato coincida con il tuo APK
  firmato allegato alla release e, se sì, distribuisce **il tuo APK**. Così Play, GitHub e
  F-Droid hanno la stessa firma. Si attiva con i campi `Binaries` e `AllowedAPKSigningKeys`.

Impronta SHA-256 del certificato (minuscolo, senza due punti), da mettere in `AllowedAPKSigningKeys`:

```bash
keytool -list -v -keystore ../chiavi/svegliati-firma.jks -alias svegliati
```
(riga "SHA256:", rimuovi i ":" e metti tutto in minuscolo)

## Bozza `metadata/io.github.tonybbdevs.svegliati.yml`

```yaml
Categories:
  - System
License: GPL-3.0-or-later
AuthorName: 'TonyBBDevs'
SourceCode: https://github.com/TonyBBDevs/svegliati
IssueTracker: https://github.com/TonyBBDevs/svegliati/issues

AutoName: Svegliati!

RepoType: git
Repo: https://github.com/TonyBBDevs/svegliati.git
Binaries: https://github.com/TonyBBDevs/svegliati/releases/download/v%v/svegliati-%v.apk

Builds:
  - versionName: '1.0.0'
    versionCode: 5
    commit: v1.0.0
    subdir: app
    gradle:
      - yes

AllowedAPKSigningKeys: '[IMPRONTA_SHA256_DEL_CERTIFICATO]'

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: '1.0.0'
CurrentVersionCode: 5
```

⚠️ La categoria e i campi esatti vanno verificati sulla documentazione attuale di F-Droid
(<https://f-droid.org/docs/Build_Metadata_Reference/>). Se la build riproducibile non
coincide (per esempio per una versione diversa del JDK sul server di F-Droid), si può
partire senza `Binaries`/`AllowedAPKSigningKeys` e aggiungerli dopo.

## Note di versione

F-Droid mostra il file `fastlane/metadata/android/it-IT/changelogs/<versionCode>.txt`
(oggi `5.txt`). A ogni nuova versione aggiungi il file con il nuovo `versionCode`
(massimo 500 caratteri), oppure rinomina quello esistente se la versione precedente
non è mai stata pubblicata.

## Da tenere d'occhio

- ⚠️ **Verifica degli sviluppatori Android**: Google sta introducendo l'obbligo di
  registrazione degli sviluppatori anche per le app installate fuori dal Play Store (prima
  in alcuni Paesi, poi ovunque). Controlla lo stato attuale per l'Italia e se serve
  registrare il pacchetto `io.github.tonybbdevs.svegliati` e la chiave anche per la distribuzione su F-Droid/GitHub.
- **Impostazioni con restrizioni** (Android 13+): chi installa da F-Droid dovrà consentirle
  prima di attivare il servizio; l'app lo spiega in "Non riesci ad attivarlo?".
