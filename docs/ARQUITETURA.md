# Arquitetura e decisões

| Pasta | Conteúdo |
|---|---|
| `domain/` | Regras sem dependências do Android, com testes unitários |
| `data/` | Room, PackageManager e `Repository`, única porta de entrada para os dados |
| `ui/` | Ecrãs em Compose e `LauncherViewModel`, que controla a navegação |
| `ui/admin/` | PIN e gestão da família |

## Decisões

1. **Telefone, Contactos e 112 são fixos.** Nenhuma configuração, local ou futura remota, pode retirar o acesso a chamadas.
2. **Sem `QUERY_ALL_PACKAGES`.** O manifesto declara só os tipos de aplicação que o launcher precisa de ver.
3. **Sem acesso à agenda.** O seletor do Android devolve apenas o contacto escolhido.
4. **PIN guardado como resumo PBKDF2 com sal.** Após 5 erros a espera cresce de 30 segundos até 10 minutos, sempre temporária. Com acesso root, um PIN de 6 números pode ser descoberto por tentativas.
5. **Android Keystore ainda não é usado.** Entra na Fase 3, para guardar a credencial de cada equipamento.
6. **Código de recuperação offline.** Mostrado uma vez e substituído sempre que o PIN muda.
7. **Sem cópia de segurança do Android** (`allowBackup=false`), para não levar o resumo do PIN para fora do telemóvel.
8. **Sem migrações destrutivas.** Uma atualização nunca apaga a configuração da família.
9. **A autorização é confirmada ao abrir a aplicação**, e não só ao desenhar o ecrã.

## A resolver antes das Fases 3 e 4

- **Várias pessoas por família:** `owner_id` só permite um administrador. São precisas `families` e `family_members`.
- **Tabelas em falta:** códigos de associação, credenciais dos equipamentos, contactos, comandos e registo administrativo.
- **Device Owner:** normalmente exige um telemóvel sem contas, ou seja, uma reposição de fábrica com cópia de segurança prévia.
- **Lock Task Mode:** telefone, ecrã de chamada e emergência têm de estar sempre permitidos.
- **Recuperação:** testar a remoção do Device Owner antes de bloquear a reposição de fábrica.
