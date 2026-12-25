#!/usr/bin/env bash
# Usa o SimpleCare como uma família usaria, num Android emulado.
set -euo pipefail
APP=io.github.ruipereira1.simplecare.debug
ACTIVITY=$APP/io.github.ruipereira1.simplecare.MainActivity
mkdir -p capturas
shot() { sleep 1; adb exec-out screencap -p > "capturas/$1.png"; }
trap 'shot falha; adb logcat -d -s AndroidRuntime:E > capturas/falha.txt || true' ERR
tap() { python3 .github/tocar.py "$1"; }
see() { python3 .github/tocar.py --ver "$1"; }
gone() { python3 .github/tocar.py --sem "$1"; }
home() { adb shell input keyevent KEYCODE_HOME; sleep 2; }
pin() { for d in $(echo "$1" | grep -o .); do tap "$d"; done; sleep 2; }
top() { adb shell dumpsys activity activities | grep -E 'ResumedActivity' || true; }
in_front() {
  for _ in $(seq 20); do
    # Guardar primeiro: com pipefail, um "grep -q" a fechar cedo daria um erro falso.
    current=$(top)
    [[ "$current" == *"$APP"* ]] && { echo "OK à frente: $1"; return 0; }
    sleep 1
  done
  echo "ERRO: o SimpleCare não está à frente ($1): $current"; return 1
}

adb install -r SimpleCare-debug.apk
adb logcat -c || true
adb shell cmd package set-home-activity "$ACTIVITY"
home; in_front "botão de início"
see Telefone; see Contactos; shot 1-inicio

# Telefone abre fora do launcher e o início regressa
tap Telefone; sleep 3
current=$(top); [[ "$current" != *"$APP"* ]] || { echo "ERRO: o telefone não abriu"; false; }
shot 2-telefone
home; in_front "regresso do telefone"
adb shell input keyevent KEYCODE_BACK; in_front "botão voltar"

# Criar o PIN: recusa um óbvio, aceita um bom
tap "Configurar o telemóvel"
pin 123456; see "Escolha um PIN menos óbvio."
pin 482915; see "Repetir o PIN"
pin 482915; see "Código de recuperação"; shot 3-recuperacao
tap "Já guardei o código"; see "Gestão da família"; see "O SimpleCare é o ecrã inicial"; shot 4-gestao

# Autorizar uma aplicação
tap "Aplicações e jogos"; shot 5-aplicacoes
tap "Procurar aplicação"; adb shell input text Settings; sleep 2
tap Início; shot 6-autorizar
home; see Settings; gone "Configurar o telemóvel"; shot 7-inicio-configurado

# PIN errado não entra; o certo entra
tap Família; pin 482916; see "PIN errado."; pin 482915; see "Gestão da família"
tap "Contactos favoritos"; see "Adicionar contacto"; shot 8-contactos-gestao
adb shell input keyevent KEYCODE_BACK; see "Gestão da família"
tap "Texto e botões"; tap "Muito grande"; shot 9-texto
home; see Telefone; shot 10-texto-muito-grande
tap Contactos; see "Emergência 112"; shot 11-contactos

# As escolhas sobrevivem ao fim da app e a um reinício do Android
adb shell am force-stop "$APP"; home; in_front "depois de ser terminado"
adb reboot; sleep 15; adb wait-for-device
for _ in $(seq 90); do [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]] && break; sleep 2; done
sleep 15; adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard || true
in_front "depois de reiniciar o Android"
see Telefone; gone "Configurar o telemóvel"; shot 12-depois-de-reiniciar

crashes=$(adb logcat -d -s AndroidRuntime:E)
if [[ "$crashes" == *"Process: $APP"* ]]; then echo "$crashes"; false; fi
echo "TUDO OK"
