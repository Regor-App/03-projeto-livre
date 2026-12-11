# Entrega acadêmica — Regor 1.18.0

## Escopo entregue no código

- Autenticação, perfil, preferências, amizades, notificações e descoberta conforme as permissões já existentes.
- Chat textual em piloto fechado e moderação de denúncias via administração do banco.
- Temas de estudo e rascunhos pessoais de sessão. Não há grupos compartilhados nem feed público.
- Launcher e workflow de empacotamento para Windows, Linux e macOS (Intel e Apple Silicon).

## Checklist de validação

1. Executar `mvn -B -ntp clean verify` e `bash scripts/test-launchers.sh`.
2. Conferir o resultado do workflow CI e o workflow Release.
3. Baixar o JAR de cada plataforma, conferir SHA256SUMS e testar em Java 21.
4. Com contas fictícias, validar autenticação, saída, perfil, solicitações, bloqueio e notificações.
5. Verificar que o chat permanece indisponível sem autorização e que a perda de um contato não transfere seu rascunho.
6. Salvar, editar e apagar rascunhos; sair e entrar para confirmar que não persistem.
7. Conferir os dois temas e navegação por teclado.

## Fora do escopo da versão

Feed de publicações de usuários, painel gráfico de moderação e expansão do piloto de mensagens. Comunidades de estudo compartilhadas foram adicionadas na versão 1.19.0; consulte [communities.md](communities.md). Não considerar os JARs validados apenas porque foram gerados. Não há alteração ou migração de banco nesta atualização.
