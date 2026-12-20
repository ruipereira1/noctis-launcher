#!/usr/bin/env bash
# Demonstração do Noctis num emulador com o ecrã do Pixel 10a.
set -x
PKG=io.github.ruipereira1.noctis
APK=app/build/outputs/apk/debug/app-debug.apk
OUT=demo
mkdir -p $OUT

# Esperar que o sistema assente (a mudança de idioma reinicia parte do Android).
for i in $(seq 1 60); do
  [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && adb shell ls /sdcard/ >/dev/null 2>&1 && break
  sleep 3
done
sleep 25
adb shell getprop persist.sys.locale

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
  # Desativa a app enquanto escreve, para o sistema não a reabrir a meio.
  adb shell pm disable-user --user 0 $PKG
  adb shell am force-stop $PKG
  adb exec-in run-as $PKG sh -c 'mkdir -p shared_prefs && cat > shared_prefs/sereno.xml' < /tmp/prefs.xml
  adb shell pm enable $PKG
  adb shell cmd package set-home-activity $PKG/.MainActivity
}

home() { adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null; sleep 5; }
shot() { adb exec-out screencap -p > $OUT/$1.png; }

write_prefs false
home
sleep 4
# Se aparecerem os diálogos de primeira utilização, fecha-os e repõe os dados da demonstração.
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell input keyevent KEYCODE_BACK; sleep 2
write_prefs false
home
# Papel de parede do Noctis, aplicado pela própria app.
adb shell am start -n $PKG/.MainActivity -a io.github.ruipereira1.noctis.action.WALLPAPER >/dev/null
sleep 8
home
sleep 4
shot 0-papel-de-parede

adb shell screenrecord --size 1080x2424 --time-limit 70 /data/local/tmp/noctis.mp4 &
REC=$!
sleep 3
shot 1-inicio
sleep 2

A="am start -n $PKG/.MainActivity"
# Lista de apps (com o teclado aberto para pesquisar).
adb shell $A -a $PKG.demo.DRAWER >/dev/null; sleep 4
shot 2-lista-apps
adb shell $A -a $PKG.demo.DRAWER --ez semTeclado true >/dev/null; sleep 4
shot 3-lista-sem-teclado
adb shell $A -a $PKG.demo.DRAWER --es letter M >/dev/null; sleep 4
shot 4-barra-az
adb shell $A -a $PKG.demo.DRAWER --es q ca >/dev/null; sleep 4
shot 5-pesquisa
adb shell input keyevent KEYCODE_HOME; sleep 3

# Definições (o que abre com toque longo num espaço vazio).
adb shell $A -a $PKG.demo.SETTINGS >/dev/null; sleep 4
shot 6-definicoes
adb shell input keyevent KEYCODE_BACK; sleep 2

kill -INT $REC 2>/dev/null; sleep 4
adb pull /data/local/tmp/noctis.mp4 $OUT/noctis-pixel10a.mp4 || true

# Modo sénior.
write_prefs true
sleep 3
home
sleep 6
shot 8-modo-senior

adb logcat -d -s AndroidRuntime:E > $OUT/erros.txt || true
adb logcat -d | grep -i "wallpaper" | tail -20 > $OUT/log-papel-de-parede.txt || true
ls -la $OUT
