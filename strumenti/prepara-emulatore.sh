#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Prepara l'emulatore per gli screenshot di Svegliati! (vedi docs/screenshot.md):
# installa l'app di debug e le app finte, scrive impostazioni e contatori di esempio,
# attiva il servizio, la navigazione a gesti e la modalità demo (ora 9:41, batteria piena).
#
# Uso (Git Bash, dalla cartella del progetto, con l'emulatore acceso):
#   ./gradlew assembleDebug && ./gradlew -p strumenti/app-finte assembleDebug
#   bash strumenti/prepara-emulatore.sh
set -euo pipefail
export MSYS_NO_PATHCONV=1   # Git Bash: non trasformare /data/... in percorsi di Windows

ADB="${ADB:-${LOCALAPPDATA:-$HOME}/Android/Sdk/platform-tools/adb}"
P=io.github.tonybbdevs.svegliati
F=io.github.tonybbdevs.finta
OGGI=$(date +%F)
TMP=$(mktemp -d)

"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk
for apk in strumenti/app-finte/build/outputs/apk/*/debug/*.apk; do "$ADB" install -r "$apk"; done

# Impostazioni: quattro app finte bloccate, testi vuoti = preset Gentile, durata 10 s.
IMP='{&quot;titolo&quot;:&quot;&quot;,&quot;frase&quot;:&quot;&quot;,&quot;durataBase&quot;:10,&quot;aumento&quot;:&quot;ogniEntrata&quot;,&quot;attivo&quot;:true}'
# Contatori di oggi: tentativi, entrate, secondi di utilizzo.
st() { echo "{&quot;$OGGI&quot;:{&quot;t&quot;:$1,&quot;e&quot;:$2,&quot;s&quot;:$3}}"; }

cat > "$TMP/app_bloccate.xml" <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="$F.social">$IMP</string>
    <string name="$F.video">$IMP</string>
    <string name="$F.notizie">$IMP</string>
    <string name="$F.giochi">$IMP</string>
</map>
EOF
cat > "$TMP/statistiche.xml" <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="$F.social">$(st 6 2 840)</string>
    <string name="$F.video">$(st 4 1 420)</string>
    <string name="$F.notizie">$(st 2 0 0)</string>
    <string name="$F.giochi">$(st 1 0 0)</string>
</map>
EOF
cat > "$TMP/generali.xml" <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="inizializzato" value="true" />
</map>
EOF

# Servizio spento mentre si scrivono i file, poi riacceso.
"$ADB" shell settings put secure enabled_accessibility_services null
"$ADB" shell am force-stop $P
for f in app_bloccate statistiche generali; do "$ADB" push "$TMP/$f.xml" /data/local/tmp/$f.xml; done
"$ADB" shell "chmod 644 /data/local/tmp/*.xml; run-as $P sh -c 'mkdir -p shared_prefs && rm -f shared_prefs/sessione.xml && cp /data/local/tmp/app_bloccate.xml /data/local/tmp/statistiche.xml /data/local/tmp/generali.xml shared_prefs/'"
rm -rf "$TMP"

if [ "${SERVIZIO:-1}" = "1" ]; then
    "$ADB" shell settings put secure enabled_accessibility_services $P/$P.service.BlockerService
    "$ADB" shell settings put secure accessibility_enabled 1
fi

# Navigazione a gesti e modalità demo della barra di stato.
"$ADB" shell cmd overlay enable com.android.internal.systemui.navbar.gestural
"$ADB" shell settings put global sysui_demo_allowed 1
demo() { "$ADB" shell am broadcast -a com.android.systemui.demo -e command "$@" > /dev/null; }
demo enter
demo clock -e hhmm 0941
demo battery -e level 100 -e plugged false
demo network -e mobile hide
demo network -e wifi show -e level 4 -e fully true
demo notifications -e visible false
echo "Emulatore pronto."
