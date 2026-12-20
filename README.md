# Noctis

Launcher Android com o visual NOCTIS (graphite e âmbar) e um toque do Porto: ornamento de filigrana de Gondomar, saudação com o teu nome e um ditado português por dia. Sem ícones por defeito, sem widgets, sem anúncios. Só vai à internet se ligares o preço do bitcoin.

## O que faz

- **Ecrã inicial:** "Boa tarde, <nome>", hora grande, data, filigrana dourada, ditado do dia e as tuas apps fixadas em texto.
- **Preço do bitcoin** (opcional): em euros, do mempool.space, de 10 em 10 minutos. Tocar abre o mempool.space.
- **Deslizar para cima:** todas as apps por ordem alfabética, com o teclado já aberto para pesquisar (ignora acentos). Enter abre a primeira.
- **Deslizar para baixo:** abre as notificações.
- **Toque duplo num espaço vazio:** bloqueia o ecrã (depois de ativares o serviço de acessibilidade "Noctis — bloquear ecrã").
- **Toque na hora:** alarmes. **Toque na data:** calendário.
- **Toque longo numa app:** fixar/retirar, subir/descer, renomear, ocultar, informações, desinstalar.
- **Toque longo no ecrã:** definições — o teu nome, ditado do dia, preço do bitcoin, ícones, alinhamento (esquerda/centro/direita), tamanho do texto, abrir sozinha com um só resultado, apps ocultas, papel de parede, ecrã inicial predefinido.
- **Modo sénior** (nas definições): letra muito maior e mais contraste, apps como botões grandes com ícone, botão "Todas as apps" (sem precisar de gestos), bateria em grande (a vermelho quando está fraca), contacto de emergência num botão verde que liga num toque, vibração ao tocar. Esconde o que pode correr mal por engano: desinstalar, ocultar, bloquear com toque duplo e as definições sem confirmação.
- Apps do perfil de trabalho aparecem com "· trabalho".

## Visual NOCTIS

- Papel de parede do pack incluído na app (pergunta na primeira vez; também nas definições).
- 16 ícones do pack aplicados às apps certas deste telemóvel (telefone, mensagens, navegador, câmara, calendário, email, fotografias, mapas, música, calculadora, relógio, definições, ficheiros, meteorologia, lanterna, vídeo). As outras apps mantêm o próprio ícone. Desliga-se em "Ícones Noctis".
- Pesquisa em pílula, dock com 4 apps (toque longo num lugar para trocar), cartão com o ditado do dia e o preço do bitcoin.
- Paleta em `res/values/colors.xml`.

## Ver num Pixel 10a

O workflow `Pixel 10a (emulador)` arranca um emulador Android 16 com o ecrã do Pixel 10a (1080 × 2424, 420 dpi), instala o Noctis e guarda um vídeo e capturas em Actions → artefactos → `Noctis-Pixel10a`.

## Compilar

**GitHub:** cria um repositório, faz push deste projeto para `main` e o workflow `Build APK` gera o `Noctis.apk` (em Actions → artefactos). Com uma tag `v1.0` também cria uma release com o APK.

**Android Studio:** abre a pasta e corre `Build → Build APK(s)`, ou na linha de comandos `gradlew assembleRelease`.

O APK de release está assinado com a chave de debug para instalar logo; para o publicar, troca por uma chave tua em `app/build.gradle.kts`.

Requisitos: Android 8.0 ou mais recente (bloquear com toque duplo: Android 9+).
