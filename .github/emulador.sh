#!/usr/bin/env bash
# Confirma num Android real (emulado) que o SimpleCare funciona como ecrã inicial.
set -euo pipefail
APP=io.github.ruipereira1.simplecare.debug
ACTIVITY=$APP/io.github.ruipereira1.simplecare.MainActivity
mkdir -p capturas
shot() { adb exec-out screencap -p > "capturas/$1.png"; }
in_front() {
  for _ in $(seq 20); do
    # Guardar primeiro: com pipefail, um "grep -q" a fechar cedo daria um erro falso.
    top=$(adb shell dumpsys activity activities | grep -E 'ResumedActivity' || true)
    [[ "$top" == *"$APP"* ]] && return 0
    sleep 1
  done
  shot "falha"; echo "ERRO: o SimpleCare não está à frente ($1)"; exit 1
}

adb install -r SimpleCare-debug.apk
adb logcat -c
adb shell cmd package set-home-activity "$ACTIVITY"

adb shell input keyevent KEYCODE_HOME
in_front "botão de início"
sleep 5; shot 1-inicio

adb shell am start -a android.settings.SETTINGS
sleep 3
adb shell input keyevent KEYCODE_HOME
in_front "regresso das definições"

adb shell input keyevent KEYCODE_BACK
in_front "botão voltar"

adb shell am force-stop "$APP"
adb shell input keyevent KEYCODE_HOME
in_front "depois de ser terminado"
sleep 3; shot 2-reinicio

crashes=$(adb logcat -d -s AndroidRuntime:E)
if [[ "$crashes" == *"Process: $APP"* ]]; then echo "$crashes"; exit 1; fi
echo "OK"
