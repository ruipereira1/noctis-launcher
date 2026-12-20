#!/usr/bin/env bash
# Demonstração do Noctis num emulador com o ecrã do Pixel 10a.
set -x
PKG=io.github.ruipereira1.noctis
APK=app/build/outputs/apk/debug/app-debug.apk
OUT=demo
mkdir -p $OUT

adb shell wm size 1080x2424
adb shell wm density 420
adb shell settings put system time_12_24 24
adb install -r $APK
adb shell cmd package set-home-activity $PKG/.MainActivity

# Apps para o ecrã inicial: as que existirem neste emulador.
FAVS=""
for p in com.google.android.dialer com.android.dialer com.google.android.apps.messaging com.android.messaging \
         com.android.camera2 com.google.android.GoogleCamera com.android.chrome com.google.android.apps.maps \
         com.android.settings com.google.android.deskclock com.android.deskclock; do
  c=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER $p 2>/dev/null | tail -n 1 | tr -d '\r')
  case "$c" in */*) FAVS="$FAVS$c#0&#10;";; esac
done

write_prefs() { # $1 = true/false (modo sénior)
  cat > /tmp/prefs.xml <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="first" value="false" />
    <string name="user">Isa</string>
    <boolean name="btc" value="true" />
    <boolean name="ditado" value="true" />
    <boolean name="senior" value="$1" />
    <string name="sosName">Ana</string>
    <string name="sosNumber">912345678</string>
    <string name="favs">${FAVS}</string>
</map>
XML
  adb shell am force-stop $PKG
  adb exec-in run-as $PKG sh -c 'mkdir -p shared_prefs && cat > shared_prefs/sereno.xml' < /tmp/prefs.xml
}

home() { adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null; sleep 4; }
shot() { adb exec-out screencap -p > $OUT/$1.png; }

# Papel de parede do Noctis (o mesmo que a app aplica).
write_prefs false
adb push app/src/main/res/drawable-nodpi/noctis_wallpaper.jpg /sdcard/Download/noctis.jpg
adb shell cmd wallpaper set-wallpaper /sdcard/Download/noctis.jpg 2>/dev/null || true

home
adb shell screenrecord --size 1080x2424 --time-limit 60 /sdcard/noctis.mp4 &
REC=$!
sleep 2
shot 1-inicio
sleep 2

# Gaveta de apps: deslizar para cima.
adb shell input swipe 540 2000 540 700 120; sleep 2
adb shell input keyevent KEYCODE_BACK; sleep 1   # esconde o teclado
shot 2-lista-apps
adb shell input swipe 980 900 980 1500 600; sleep 1   # barra A–Z
shot 3-barra-az
adb shell input text ca; sleep 2
shot 4-pesquisa
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 2

# Toque longo num espaço vazio: definições.
adb shell input swipe 540 1150 540 1150 1200; sleep 2
shot 5-definicoes
adb shell input keyevent KEYCODE_BACK; sleep 2

# Deslizar para baixo: notificações.
adb shell input swipe 540 900 540 1900 120; sleep 2
shot 6-notificacoes
adb shell input keyevent KEYCODE_BACK; sleep 2
sleep 3
kill -INT $REC 2>/dev/null; sleep 3
adb pull /sdcard/noctis.mp4 $OUT/noctis-pixel10a.mp4 || true

# Modo sénior.
write_prefs true
home
shot 7-modo-senior

adb logcat -d -s AndroidRuntime:E > $OUT/erros.txt || true
ls -la $OUT
