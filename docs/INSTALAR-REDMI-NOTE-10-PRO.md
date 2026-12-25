# Instalar e testar no Redmi Note 10 Pro

Os nomes dos menus variam entre versões do MIUI e do HyperOS. Esta versão não altera permissões de administração do telemóvel e pode ser desinstalada a qualquer momento.

## Instalar

1. No telemóvel, descarregue `SimpleCare-debug.apk`.
2. Abra o ficheiro e autorize o navegador a instalar aplicações desconhecidas, só para esta instalação.
3. Abra o SimpleCare e toque em **Configurar o telemóvel**.
4. Crie o PIN e guarde o código de recuperação fora deste telemóvel.
5. Toque em **Definir como ecrã inicial** e escolha SimpleCare.

Se a janela não aparecer, procure "Ecrã inicial" ou "Launcher" em Definições > Aplicações > Aplicações predefinidas.

Com um computador e a depuração USB ativa: `adb install -r SimpleCare-debug.apk`.

## Voltar atrás

- Família > PIN > **Mudar de ecrã inicial**, e escolha o launcher original.
- Sem o PIN nem o código: abra as Definições a partir da barra de notificações e desinstale o SimpleCare. O telemóvel volta ao launcher original e a configuração é apagada.

## Particularidades do MIUI

- Os gestos de ecrã inteiro podem ficar indisponíveis com launchers de outras marcas. Nesse caso, use os três botões.
- Se o telemóvel voltar ao launcher original, desative a poupança de bateria para o SimpleCare.
- Cada APK de debug pode ter uma assinatura diferente. Se a atualização falhar, desinstale a versão anterior, o que apaga a configuração. As releases assinadas não têm este problema.

## Lista de testes

- [ ] O botão de início abre o SimpleCare a partir de qualquer aplicação.
- [ ] Depois de reiniciar o telemóvel, o SimpleCare continua a ser o ecrã inicial.
- [ ] Ícones e nomes de WhatsApp, Câmara e Fotografias corretos.
- [ ] Telefone abre o marcador, e é possível atender uma chamada recebida.
- [ ] Contacto favorito: pede confirmação e liga à pessoa certa.
- [ ] Emergência abre o telefone com 112 marcado. **Não carregue em ligar.**
- [ ] Ocultar uma aplicação retira-a do ecrã, e autorizá-la volta a mostrá-la.
- [ ] Um jogo autorizado faz aparecer o botão Jogos.
- [ ] As escolhas mantêm-se depois de reiniciar.
- [ ] PIN errado é recusado e, à quinta tentativa, obriga a esperar 30 segundos.
- [ ] O código de recuperação permite criar um novo PIN.
- [ ] Texto "Muito grande" legível e sem cortes.
- [ ] Utilização com o TalkBack ligado.
