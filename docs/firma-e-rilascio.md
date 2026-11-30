# Firma di rilascio, AAB e Play App Signing

Questa guida va seguita **una volta**, sul tuo computer (non in un servizio cloud), prima
del primo caricamento su Play. Serve un JDK 17 o più recente: quello incluso in Android
Studio va bene (`keytool` è nella sua cartella `jbr/bin`).

## 1. Crea la chiave di firma dell'app

È la chiave che identifica Svegliati **per sempre**: Play, GitHub e F-Droid useranno la
stessa, così un utente potrà passare da uno store all'altro senza disinstallare.

Tienila **fuori** dalla cartella del progetto, per esempio in `chiavi/` accanto a `svegliati/`:

```bash
mkdir -p ../chiavi
keytool -genkeypair -v -storetype PKCS12 \
  -keystore ../chiavi/svegliati-firma.jks -alias svegliati \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=TonyBBDevs"
```

- Ti chiede una password (con PKCS12 vale sia per il keystore sia per la chiave).
- `-dname "CN=TonyBBDevs"`: il certificato è **pubblico** (chiunque lo legge nell'APK) e non si
  può più cambiare. Non metterci nome vero, città o email.
- `-validity 10000` = circa 27 anni. Google richiede che la chiave scada dopo il 2033.

## 2. Collega la chiave alla build

```bash
cp keystore.properties.esempio keystore.properties
```

Poi modifica `keystore.properties` con percorso, alias e password. Il file è in
`.gitignore` e **non deve mai finire nel repository**.

Build:

```bash
./gradlew test bundleRelease
```
AAB per Play: `app/build/outputs/bundle/release/app-release.aab`

```bash
./gradlew assembleRelease
```
APK firmato (per GitHub e F-Droid): `app/build/outputs/apk/release/app-release.apk`

Senza `keystore.properties` le build di rilascio vengono create **non firmate**: è voluto,
così chiunque può compilare il progetto.

Prima di **ogni** pubblicazione aumenta `versionCode` in `app/build.gradle.kts` (1, 2, 3…)
e aggiorna `versionName`.

## 3. Play App Signing con la TUA chiave (prima del primo caricamento!)

Con Play App Signing gli APK che arrivano agli utenti li firma Google. Di solito Google
genera una chiave sua; noi invece gli carichiamo **la nostra**, così gli APK di Play hanno la
stessa firma di quelli di GitHub/F-Droid. Questa scelta si fa **una sola volta, prima di
caricare il primo AAB**: dopo non si può più tornare indietro.

1. Play Console → la tua app → *Test e rilascio* → *Integrità dell'app* → *Firma dell'app*
   (la voce compare anche alla creazione della prima release).
2. Scegli *Usa una chiave diversa* / *Esporta e carica una chiave da un archivio Java*.
3. Scarica lo strumento **PEPK** (`pepk.jar`) e la **chiave pubblica di crittografia** di Google
   che la pagina ti propone.
4. Esegui (comando esatto mostrato nella pagina; più o meno questo):

   ```bash
   java -jar pepk.jar --keystore=../chiavi/svegliati-firma.jks --alias=svegliati \
     --output=svegliati-chiave-cifrata.zip --include-cert --rsa-aes-encryption \
     --encryption-key-path=encryption_public_key.pem
   ```
5. Carica `svegliati-chiave-cifrata.zip`, poi cancellalo dal computer.

### Chiave di caricamento (consigliata)

Play permette di caricare gli AAB con una seconda chiave, la "chiave di caricamento": se
la perdi o ti viene rubata, Google te la sostituisce. La chiave di firma resta così chiusa
nel cassetto e la usi solo per gli APK di GitHub/F-Droid.

```bash
keytool -genkeypair -v -storetype PKCS12 \
  -keystore ../chiavi/svegliati-upload.jks -alias upload \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=TonyBBDevs"
```
```bash
keytool -export -rfc -keystore ../chiavi/svegliati-upload.jks \
  -alias upload -file upload_certificate.pem
```

Carica `upload_certificate.pem` nella stessa pagina *Firma dell'app*. Poi crea
`upload.properties` (stesso formato di `keystore.properties`, anche questo escluso da git:
aggiungilo a `.gitignore`) e firma l'AAB così:

```bash
./gradlew bundleRelease -Pfirma=upload.properties
```

Se preferisci la semplicità puoi usare la chiave di firma anche per caricare: funziona, ma
se va persa o rubata non c'è rimedio per gli APK fuori da Play.

## 4. ⚠️ Backup della chiave (fallo subito)

Se perdi `svegliati-firma.jks` o la sua password:
- su Play puoi ancora aggiornare (Google ne ha una copia);
- ma **non potrai più firmare** APK per GitHub/F-Droid compatibili: chi li usa dovrà
  disinstallare e perdere i dati.

Se qualcuno la ruba, può pubblicare APK che sembrano tuoi.

Fai almeno:
1. una copia del file `.jks` su una **chiavetta USB** tenuta in casa, scollegata;
2. una copia **cifrata** in un posto diverso (cloud personale dentro un archivio cifrato,
   o il gestore di password se supporta allegati);
3. la **password** in un gestore di password (non nello stesso posto del file in chiaro).

Verifica ogni tanto che il backup si apra:

```bash
keytool -list -v -keystore percorso/del/backup.jks
```

Annota anche l'impronta SHA-256 del certificato (compare in quel comando): serve a F-Droid
e a chiunque voglia verificare che un APK sia davvero tuo.
