# SimpleCare Launcher

Ecrã inicial Android simples e acessível para pessoas idosas, configurado pela família. Código aberto, sem publicidade, sem subscrições e sem ligação à Internet nesta versão.

> **As aplicações não autorizadas ficam ocultas, não bloqueadas.** Continuam acessíveis pelas definições, notificações ou ligações do Android. O bloqueio real (Device Owner e Lock Task Mode) pertence à Fase 4 e ainda não existe.

## O que faz

- Botões grandes para Telefone, Contactos, aplicações autorizadas e Jogos.
- Contactos favoritos com confirmação antes de ligar, e o 112 sempre disponível.
- Relógio, data e aviso de bateria fraca.
- Gestão da família protegida por PIN, com código de recuperação offline.
- Escolha e ordem das aplicações, tamanho do texto e um ou dois botões por linha.

Na primeira utilização autoriza o WhatsApp, a câmara e as fotografias, se estiverem instalados.

## Compilar

Precisa de JDK 17 e do SDK Android 35.

```
./gradlew testDebugUnitTest assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/`. O GitHub Actions também o compila e testa-o em emuladores Android 8 e 13.

## Documentação

- [Instalar e testar no Redmi Note 10 Pro](docs/INSTALAR-REDMI-NOTE-10-PRO.md)
- [Arquitetura e decisões](docs/ARQUITETURA.md)

## Estado

| Fase | Estado |
|---|---|
| 1. MVP Android | Implementada, por testar no Redmi |
| 2. Administração local | Implementada, por testar no Redmi |
| 3. Painel remoto | Por fazer |
| 4. Segurança Android | Por fazer |
| 5. Produto | Por fazer |

Licença [MIT](LICENSE).
