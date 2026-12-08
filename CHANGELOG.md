# Changelog

## 0.7.1 — em preparação

- Confirmação ao tentar descartar edições não salvas do perfil, inclusive ao fechar a janela ou sair da conta.
- Navegação preservada ao cancelar a troca de tela e prevenção de saída durante o salvamento.
- Menu lateral com rolagem em janelas pequenas.
- Validação do e-mail e tratamento de sessão ausente na recuperação de senha.
- Nenhuma mudança no banco de dados.

Validação: verificar CI, editar o perfil e cancelar a navegação, testar fechamento de janela, logout, recuperação de senha e menu em janelas pequenas.

## 0.7.0 — em preparação

- Tela de configurações funcional, com tema escuro no painel e preferências locais persistentes.
- Controle de exibição do e-mail no cabeçalho e remoção do e-mail lembrado.
- Confirmação antes de sair da conta.
- Perfil com contador de nome, botão de desfazer, estado de alterações pendentes e instruções de privacidade.
- Nenhuma alteração no esquema de banco ou API de autenticação.

Validação: executar CI, testar os dois temas, verificar persistência local após reiniciar, salvar e desfazer alterações no perfil, e confirmar que a visibilidade só muda após salvar.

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
