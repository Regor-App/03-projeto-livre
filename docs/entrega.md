# Entrega acadêmica — Regor 1.19.0

## Escopo entregue no código

- Autenticação, perfil, preferências, amizades, notificações e descoberta conforme as permissões já existentes.
- Chat textual em piloto fechado e moderação de denúncias via administração do banco.
- Temas de estudo e rascunhos pessoais de sessão. Não há grupos compartilhados nem feed público.
- Desktop e backend independentes, com um JAR por programa. O desktop suporta Windows/Linux x64 e macOS Intel/Apple Silicon.

## Checklist de validação

1. Executar `mvn -B -ntp -f src/backend/pom.xml clean verify` e `mvn -B -ntp -f src/desktop/pom.xml clean verify`.
2. Conferir o resultado do workflow CI e o workflow Release.
3. Baixar os dois JARs, conferir SHA256SUMS e testar o mesmo Regor.jar nas quatro plataformas em Java 21.
4. Com contas fictícias, validar autenticação, saída, perfil, solicitações, bloqueio e notificações.
5. Verificar que o chat permanece indisponível sem autorização e que a perda de um contato não transfere seu rascunho.
6. Salvar, editar e apagar rascunhos; sair e entrar para confirmar que não persistem.
7. Conferir os dois temas e navegação por teclado.

## Fora do escopo da versão

Feed compartilhado, comunidades reais, painel gráfico de moderação e expansão do piloto de mensagens. Não considerar os JARs validados apenas porque foram gerados. O schema inicial consolidado deve ser testado em um projeto Supabase novo; não aplicar diretamente sobre dados existentes.
