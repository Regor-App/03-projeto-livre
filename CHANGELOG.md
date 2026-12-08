# Changelog

## 0.6.0 — em preparação

- Identidade visual unificada entre login e painel, com a marca Regor em tons de vinho.
- Login e cadastro: validações de e-mail, nome e senha, mensagens de carregamento e opção de lembrar apenas o e-mail.
- Navegação com ícones, indicação persistente da seção ativa e cabeçalho contextual.
- Nova página inicial, atalhos para edição do perfil e indicação explícita das áreas ainda em desenvolvimento.
- Formulários e cartões com estilos compartilhados.
- Versões Maven sincronizadas entre backend e desktop.

### Validação antes de publicar

- Executar `mvn -B -ntp clean verify`.
- Testar login por e-mail e Google, recuperação de senha, cadastro, saída e edição do perfil em uma conta de teste.
- Verificar layout em janelas pequenas e nos sistemas Windows, macOS Intel/Apple Silicon e Linux.
- Após CI verde na main, publicar a tag `v0.6.0` conforme `docs/releases.md`.

A distribuição existente via launcher e manifesto permanece inalterada. Nenhuma migração de banco é necessária para esta alteração.
