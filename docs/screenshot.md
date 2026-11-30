# Screenshot e grafica per Play e F-Droid

Le immagini finali sono in `fastlane/metadata/android/it-IT/images/` e valgono sia per
F-Droid sia per la scheda Play:

- `icon.png`: icona 512×512 (`java strumenti/GeneraIcona.java <file.png> 512`);
- `featureGraphic.png`: grafica in evidenza 1024×500;
- `phoneScreenshots/1.png` … `5.png`: screenshot 1080×1920 con la frase in alto.

Regole: sempre il preset **Gentile**, nessun marchio di altre app (si usano le app finte
"Social", "Video brevi", "Notizie", "Giochi"), barra di stato in modalità demo.

## Rifare gli screenshot

Servono l'emulatore e l'immagine Android 16 "default" (AOSP, senza app Google):
`sdkmanager "emulator" "system-images/android-36/default/x86_64"`, poi
`avdmanager create avd -n svegliati_foto -k "system-images;android-36;default;x86_64" -d pixel_7`.

1. Accendi l'emulatore (anche senza finestra):
   `emulator -avd svegliati_foto -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect`
2. Compila app e app finte:
   `./gradlew assembleDebug` e `./gradlew -p strumenti/app-finte assembleDebug`
3. Prima foto, la schermata di consenso, con il servizio spento:
   `SERVIZIO=0 bash strumenti/prepara-emulatore.sh`, apri Svegliati!, tocca
   "Attiva Svegliati" e scatta `2_consenso.png`.
4. Tutto il resto con il servizio acceso: `bash strumenti/prepara-emulatore.sh`, poi:
   - schermata principale → `3_principale.png` (riapri l'app se la scheda è ancora rossa);
   - tocca "Social" → `4_impostazioni.png`;
   - torna alla Home, apri "Social" (`adb shell am start -n
     io.github.tonybbdevs.finta.social/io.github.tonybbdevs.finta.Finta`): dopo ~8 s
     `1_blocco_countdown.png`, alla fine del countdown (40 s) `5_blocco_pulsanti.png`.
     La prima volta Android mostra l'avviso "Viewing full screen": chiudilo, rilancia lo
     script e ripeti.
5. Per scattare: `adb exec-out screencap -p > strumenti/foto-originali/<nome>.png`
6. Componi le immagini finali:
   `java strumenti/ComponiImmagini.java strumenti/foto-originali fastlane/metadata/android/it-IT/images`
   (le frasi sono in `ComponiImmagini.java`).

Le foto originali restano in `strumenti/foto-originali/`, così si possono cambiare le
frasi senza rifare gli screenshot.
