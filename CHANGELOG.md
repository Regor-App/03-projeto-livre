# Changelog

## 1.19.3 — administração no desktop

- Configurações mostra Administração para leitores autorizados pelo banco.
- Requer a instalação da função de consulta descrita no README.

## 1.19.2 — painel administrativo local

- Consulta de confirmação de e-mail com busca, filtros e paginação.
- O painel está no código-fonte em `tools/admin/Contas.java`. Requer JDK 21, driver JDBC PostgreSQL e acesso de leitura ao banco. As instruções estão no início do arquivo.
- A distribuição mantém os dois JARs independentes.

## 1.19.0 — distribuição independente e schema inicial

- Builds independentes para Spring Boot e JavaFX; um JAR por programa.
- Desktop único com módulos OpenJFX para Windows x64, macOS Intel/Apple Silicon e Linux x64.
- Schema inicial único em db/schema.sql, sem dados iniciais; mantém políticas e RPCs existentes.
- CI verifica os JARs e aplica o schema duas vezes em PostgreSQL descartável.
- O servidor passa a ser iniciado separadamente. Consulte o README para configuração e limitações.

As notas abaixo registram versões históricas; instruções antigas de distribuição foram substituídas pelo guia atual em docs/releases.md.

## 1.18.0 — espaço pessoal e preparação da entrega

- Telas de temas de estudo e rascunhos pessoais, com criação, edição, exclusão e limites de conteúdo. Dados temporários e isolados por sessão; sem publicação ou grupos compartilhados.
- Corrige a troca automática de destinatário ao atualizar contatos, evitando transportar o texto digitado para outra conversa.
- Documenta o escopo acadêmico e as validações pendentes. Não altera permissões do Supabase nem ativa interações adicionais.
- Testes unitários de rascunhos incluídos; validação visual e multiplataforma ainda necessária.

## 1.17.0 — sistema visual Midnight Rose

- Novo sistema visual baseado em tokens semânticos para os temas escuro e claro, tipografia Plus Jakarta Sans empacotada localmente e alternância rápida de tema no cabeçalho.
- Componentes compartilhados com ícones vetoriais SVG, avatares circulares por iniciais, pílulas de status e estados vazios ilustrados em Amigos, Descobrir, Notificações e Mensagens.
- Hero renovado com duas ações e grade 2×2 no Início, cartão unificado em Descobrir, barra de envio aprimorada em Mensagens, onboarding em cartão elevado e diagnóstico técnico monoespaçado.
- Preserva integralmente a arte original de login e cadastro, autenticação Supabase/Google, banco de dados, bloqueios, denúncias e escolhas de privacidade.

## 1.16.1 — interface de autenticação original

- Login e cadastro com o fundo, as ilustrações e a identidade visual do projeto 01-sistema-login.
- Formulário em cartão de duas colunas, navegação entre login e cadastro por links e adaptação para janelas menores.
- Preserva autenticação Supabase e Google, recuperação de senha, confirmação de e-mail, sessão e onboarding; sem alterações de permissões ou banco de dados.
- Testes de CI aprovados para a integração; conferência visual manual pendente.

## 1.16.0 — mensagens (piloto fechado)

- Tela JavaFX com contatos autorizados, histórico recente, envio textual, contagens não lidas e confirmação de leitura.
- Bloqueio e denúncia de conta integrados; autorização temporária, amizade ativa e faixa etária compatível verificadas no servidor. Nenhum contato real é aprovado automaticamente.
- Tabelas privadas, acesso por RPCs com identidade da sessão, limites de envio e testes de isolamento. Sem anexos ou descoberta de contatos por mensagens.
- Atualização manual; notificações gerais e ativação de conversas reais dependem de processo de moderação e verificação por adultos responsáveis. Não há criptografia de ponta a ponta.

## 1.15.0 — moderação administrativa

- Fila privada de denúncias pendentes no Supabase, com revisão ou descarte por administradores autorizados e histórico de mudanças de estado.
- Acesso negado às funções e ao schema de moderação para clientes e papel service_role; denúncias comuns continuam disponíveis pela RPC existente.
- Decisões não aplicam punições automáticas. O histórico registra o papel do banco, não a identidade individual do moderador. Guia administrativo incluído; painel gráfico e política de retenção pendentes.
- Sem mudanças na interface ou nas permissões de interação entre perfis.

## 1.14.0 — redesign da interface

- Sistema visual unificado com superfícies escuras, detalhes em vinho, controles arredondados, foco de teclado e tema claro preservado; tema escuro por padrão em instalações sem preferência.
- Nova composição do início, marca sem fundo, navegação, cabeçalho, login, abertura e onboarding. Amigos organizados por abas e contagens reais; notificações não lidas destacadas.
- Cabeçalho de perfil e galeria de fotos próprias. Configurações, ajuda e diálogos usam os estilos compartilhados.
- Sem alterações em autenticação, permissões ou esquema de dados. Recursos não implementados nos conceitos visuais não são simulados. Validação visual manual pendente.

## 1.13.2 — redesign do onboarding

- Tema escuro próprio, progresso e voltar no topo, conteúdo rolável e navegação fixa no rodapé. Opções em chips selecionáveis, interesses agrupados e contadores.
- Etapas opcionais podem ser puladas; fotos em grade com cinco posições, prévias, adição, substituição e remoção. Mantém as categorias de amizade e os campos privados existentes.
- Sem alterações no banco, sem localização ou novas categorias de dados. Validação visual em JavaFX pendente.

## 1.13.1 — tela de verificação de sessão

- Remove o indicador circular das telas de espera da sessão, aumenta a marca de 76 para 156 pixels e elimina o fundo branco da logo JPEG por transparência, mantendo o fundo original da interface e o texto de status.
- Sem alteração na lógica de autenticação, restauração de sessão ou onboarding. Validação visual manual pendente.

## 1.13.0 — criação inicial do perfil

- Assistente de oito etapas após autenticação de contas sem perfil, com progresso, voltar, validação e revisão. Nome, aniversário, gênero opcional, objetivos de amizade/estudo/comunidades, hábitos, interesses e até cinco fotos opcionais.
- Perfil inicialmente oculto; aniversário e preferências privados, idade calculada exibida apenas ao próprio titular. Não coleta localização nem filtra pessoas por distância. Fotos passam por recodificação e não são divulgadas automaticamente.
- Conclusão atômica no banco, preservando perfis existentes. Recuperação de erro na verificação inicial e testes de idade. schema inicial necessário; validação manual da interface pendente.

## 1.12.0 — descoberta por cartões

- Um perfil por vez, carrossel de até cinco fotos, botões Like e Ignorar e gestos de arrastar horizontalmente. Like usa o fluxo de solicitação de amizade; ignorados são privados e podem ser revisitados.
- Gerenciamento de fotos em Minhas fotos, com confirmação de compartilhamento, recodificação JPEG e limite de tamanho. Fotos não são públicas e respeitam visibilidade e bloqueios.
- Mantém denúncia e bloqueio no cartão; perfis com vínculo existente são gerenciados em Amigos. Novas RPCs com acesso restrito ao usuário autenticado.
- Aplicar o schema inicial e validar a interface, os formatos de imagem e o fluxo de compartilhamento. Moderação de conteúdo ainda depende de revisão administrativa. Mensagens privadas ficam para versão posterior.

## 1.11.1 — sessão persistente

- Opção Manter conectado, independente de lembrar o e-mail. Restauração de sessão verificada pelo Supabase ao iniciar e renovação durante o uso.
- Tokens de renovação protegidos pelo cofre do sistema: Windows DPAPI, macOS Keychain e Linux Secret Service (secret-tool). Sem fallback em texto puro ou senha salva.
- Saída explícita remove a credencial local e tenta revogar somente a sessão atual. Falhas transitórias de rede não invalidam deliberadamente a credencial salva.
- Testes unitários de rotação de tokens e escopo do cofre. Validar manualmente persistência, logout e expiração nas plataformas suportadas.

## 1.11.0 — notificações

- Central de notificações de solicitações recebidas e amizades aceitas, com marcação individual ou coletiva de leitura e atalho para Amigos.
- Contagem de não lidas no cabeçalho, atualizada a cada 30 segundos enquanto o painel está ativo. Atualização manual da lista; sem push externo.
- Geração por trigger confiável no banco, incluindo solicitações pendentes existentes. Avisos associados a vínculos cancelados, recusados, removidos ou bloqueados são excluídos.
- RPCs autenticadas e restritas ao destinatário; sem acesso direto à tabela. Testes de leitura e validação de respostas. Aplicar schema inicial antes da distribuição.

## 1.10.0 — segurança e privacidade

- Bloquear, desbloquear e denunciar perfis nas áreas Amigos e Descobrir, com confirmação e feedback. Lista privada de bloqueios.
- Bloqueios interrompem amizades e solicitações, impedem novas interações e ocultam perfis de ambas as partes, incluindo a descoberta legada. Desbloquear não restaura vínculos.
- Denúncias por categoria com limite de 20 em 24 horas e uma pendente por par, sem acesso por outros usuários nem penalidade automática. Revisão administrativa pelo Supabase; painel de moderação pendente.
- RPCs autenticadas com checagem do ator, bloqueio concorrente por par, tabelas restritas com RLS e funções privilegiadas no schema privado. Atualiza descoberta legada para SECURITY INVOKER.
- Aplicar schema inicial, validar com contas de teste e conferir interface JavaFX.

## 1.9.1 — identidade visual e visibilidade inicial

- Opção de aparecer em Descobrir inicialmente marcada ao preencher o primeiro perfil; escolha revisável antes de salvar. Perfis existentes preservam a preferência registrada, e o padrão restritivo do banco permanece como proteção para clientes que não enviam uma escolha explícita.
- Marca maior no menu lateral expandido e compacto, abertura sem textos abaixo da marca, título Regor refinado e centralização geométrica da janela de abertura e login inicial na área útil da tela principal.
- Remove o slogan do painel de login. Validação visual manual permanece necessária.

## 1.9.0 — amizades

- Solicitações em Descobrir e página Amigos com recebidas, enviadas e aceitas; aceitar, recusar, cancelar e remover.
- Visibilidade opt-in para ambos os perfis ao enviar; pares únicos, limite de 30 solicitações pendentes enviadas e recusa persistente contra novos envios para o mesmo par.
- RPCs autenticadas com verificação do participante; tabela com RLS e sem acesso direto para clientes. Nenhum e-mail é retornado.
- Testes unitários para estados, ações disponíveis e respostas inválidas. Configurar o schema inicial e validar com contas de teste antes da distribuição.
- Bloqueio e denúncia ainda serão implementados; esta versão não inclui mensagens.

## 1.8.1 — correção da transição após confirmação

- Diálogo OTP entrega uma sessão explícita somente após fechar, evitando a corrida entre a janela modal e a troca de cena.
- Se a confirmação já tiver sido consumida e não retornar uma sessão utilizável, o cadastro pode recuperar a entrada usando a senha recém-informada, exclusivamente se o Supabase autenticar com sucesso. A senha não é persistida.
- Mantém a tela de autenticação até abrir o painel; falhas na transição recebem mensagem em vez de deixar a interface inutilizável.
- Remove mensagem ambígua de conta existente durante cadastro novo. Testes unitários cobrem sucesso OTP, recuperação autenticada e falha de ambas as tentativas.
- Validar manualmente cadastro e recuperação em JavaFX. Sem mudanças nos templates de e-mail ou nas configurações Supabase.

## 1.8.0 — entrada automática após confirmação

- Após confirmar o código de cadastro, o aplicativo reutiliza a sessão validada pelo Supabase e abre o painel diretamente, sem pedir novamente e-mail ou senha.
- Após o cadastro aceito, tenta autenticar com a senha já informada; se a conta já estiver confirmada e as credenciais forem válidas, mostra aviso e abre o painel. Caso contrário, oferece confirmação por código e orientação para entrar ou recuperar a senha, sem expor se um endereço de terceiros está cadastrado.
- Sem alterações no SMTP, nos modelos de e-mail, nas configurações Supabase ou no login Google.
- Validação manual: cadastrar novo e-mail, confirmar OTP, verificar abertura do painel; repetir com conta confirmada e senha correta/incorreta; cancelar a confirmação e recuperar senha.

## 1.7.1 — compatibilidade de códigos por e-mail

- Campo de confirmação e recuperação aceita códigos de 6 a 8 dígitos, incluindo os códigos de 8 dígitos enviados pelo projeto Supabase.
- Validação e filtro de digitação/colagem compartilhados, preservando zeros à esquerda. A confirmação continua sendo feita exclusivamente pelo Supabase.
- Texto de instrução atualizado e testes de regressão. Nenhuma alteração nos templates SMTP ou no login Google.

## 1.7.0 — confirmação e recuperação por código

- Verificação de cadastro e recuperação de senha dentro do aplicativo, usando códigos de seis dígitos emitidos pelo Supabase Auth.
- Reenvio com intervalo local de 60 segundos, validação de formato e mensagens de erro; login Google preservado.
- Modelos HTML de e-mail em docs/auth-email; é necessário configurar Confirm signup e Reset password no painel Supabase antes de testar os novos fluxos. Não desativar confirmação de e-mail.
- Testes de formato de código. Validar entrega, expiração, reenvio e recuperação com conta de teste.

## 1.6.1 — identidade visual simplificada

- Removido o cabeçalho com símbolo R e nome Regor da página de retorno de autenticação.
- Barra lateral do aplicativo mostra apenas a marca original centralizada, sem o nome ao lado, nos modos expandido e compacto.
- Teste de regressão para garantir ausência do cabeçalho na página HTML.
- Sem alteração no login, splash, launcher ou serviços.

## 1.6.0 — página de retorno de autenticação

- Página HTML local com identidade visual Regor, layout responsivo e temas claro e escuro automáticos.
- Estados distintos para retorno recebido, autorização negada, retorno inválido e solicitação encerrada; instruções para voltar ao aplicativo.
- Não declara login concluído antes da confirmação da sessão. Não inclui códigos ou dados de conta no HTML, nem depende de recursos externos.
- Cabeçalhos de segurança e testes unitários dos estados. Fluxos PKCE de login e recuperação permanecem inalterados.

Validação manual: login Google e recuperação por e-mail, incluindo cancelamento, com navegador em ambos os temas.

## 1.5.1 — correção da versão mais recente no launcher

- Catálogo ordenado numericamente por versão, sem priorizar um redirecionamento latest desatualizado.
- Seleção automática da maior versão estável com manifesto válido, com consulta por tag e fallback caso uma fonte esteja indisponível.
- Consultas de metadados solicitam revalidação do cache; verificações SHA-256 dos pacotes mantidas.
- Testes de regressão para redirecionamento atrasado, catálogo vazio e fallback.

Baixe novamente RegorLauncher.jar para receber a correção; o launcher não se atualiza sozinho.

## 1.5.0 — painel responsivo e navegação compacta

- Barra lateral recolhível pelo cabeçalho ou Ctrl/Command + B; a escolha é salva localmente.
- Em janelas com menos de 960 px, o menu passa automaticamente ao modo compacto, mantendo ícones, textos acessíveis, tooltips e seleção atual.
- Estilos compatíveis com os temas claro e escuro; atalhos documentados e testes unitários da política de layout.
- Nenhuma mudança na autenticação, nos dados, no launcher ou na abertura.

Validação manual: redimensionar a janela, alternar os temas, testar teclado, logout e confirmação de alterações de perfil não salvas nos dois modos.

## 1.4.1 — correção da abertura invisível

- Splash usa janela nativa opaca e sem moldura, com conteúdo visível desde o início, sem depender de composição transparente.
- Animação começa após os primeiros pulsos de renderização e permanece por 2,3 segundos; abertura do login e preferência de pular preservadas.
- Sem mudanças no launcher ou na autenticação. Validar visualmente nos quatro sistemas suportados.

## 1.4.0 — nova abertura do aplicativo

- Tela inicial redesenhada com a marca original, tons de vinho e marfim, identificação da versão e indicador de atividade sem percentual fictício.
- Entrada animada em camadas, com duração de 1,76 s e abertura do login ao final.
- Mantida a preferência de pular a abertura e a alternativa para sistemas sem janelas transparentes.
- Sem alterações no launcher, autenticação, backend ou banco de dados.

Validação manual: testar a abertura, a passagem para o login e a preferência de pular a animação em Windows, macOS Intel/Apple Silicon e Linux.

## 1.3.0 — central de ajuda e diagnóstico

- Nova área de ajuda no painel e atalho Ctrl/Command + 4.
- Verificação assíncrona do endpoint de saúde do backend com duração da consulta e indicação de sucesso ou falha.
- Relatório técnico copiável com versão, Java, sistema operacional, arquitetura e resultado do teste, sem credenciais ou detalhes internos das falhas.
- Atalho para releases e instruções de atualização e resolução de problemas.
- Testes unitários para sucesso, falhas de comunicação e omissão de informações sensíveis.

O teste não comprova conectividade com o banco de dados ou a validade da sessão. Nenhuma alteração de esquema ou infraestrutura é necessária. Validar a interface, o botão de copiar e a abertura do navegador nos sistemas de destino.

## 1.2.0 — novo instalador e histórico de versões

- Interface clara, com alinhamento consistente, seleção de sistema e versão e ações separadas para instalar/abrir ou apenas baixar o JAR.
- Histórico de releases estáveis obtido do GitHub, com a última versão selecionada por padrão; versões sem manifesto ou sem os quatro pacotes ficam fora do seletor.
- Manifesto conferido contra a tag escolhida; checksum SHA-256 verificado antes de reutilizar ou executar arquivos.
- Versões antigas são armazenadas em pastas separadas e exigem confirmação antes da execução. Não há garantia de compatibilidade com o serviço atual.
- Testes de catálogo, ordenação, filtros e manifestos no CI; scripts de empacotamento atualizados.

Baixe o novo RegorLauncher.jar uma vez para obter a interface atualizada. Não há atualização automática do próprio launcher.

## 1.1.0 — acessibilidade e identificação da versão

- Atalhos de teclado multiplataforma para início, perfil e configurações, respeitando as confirmações de navegação existentes.
- Indicadores de foco com maior contraste nos dois temas.
- Preferência local para pular a animação de abertura.
- Versão instalada na barra lateral, no título da janela e em Sobre o Regor, obtida do Maven.
- Testes do launcher passam a ser executados em cada CI, além do empacotamento.

Sem mudanças no banco de dados. Validar visualmente a navegação por teclado e a preferência de animação nos sistemas de destino.

## 1.0.0 — preparação da entrega acadêmica

- Instalador com identidade visual do Regor e melhorias de navegação por teclado.
- Compatibilidade de plataforma consistente entre os launchers; Linux ARM64 não é suportado.
- Validação da porta do backend e mensagens claras para configuração ausente.
- Verificação dos arquivos obrigatórios dentro dos JARs e prevenção de reutilização de pacotes antigos.
- Testes de plataforma e porta do launcher, executados no processo de empacotamento.
- Documentação de funcionalidades existentes, requisitos e checklist de entrega atualizado.

Esta versão contempla o núcleo acadêmico existente, não a implementação completa da rede social. A publicação exige CI verde, geração dos quatro pacotes e testes manuais nos sistemas de destino.

## 0.9.0 — em preparação

- Componente compartilhado de feedback no painel, com indicador de carregamento e estados de sucesso, erro e informação nos temas claro e escuro.
- Perfil: indicador de salvamento e confirmação visual do resultado.
- Descobrir: botão para limpar busca, contagem de resultados e mensagens de erro e carregamento.
- Diálogos de confirmação e recuperação de senha com estilos consistentes com o tema do painel.
- Sem alterações de banco, API ou autenticação.

Validação: executar CI; testar falhas de rede, busca vazia e com resultados, salvamento de perfil, diálogos e recuperação de senha nos dois temas.

## 0.8.0 — em preparação

- Configurações com seção de segurança e alteração de senha mediante confirmação por e-mail.
- E-mail da conta atual bloqueado durante o fluxo de alteração de senha; retorno ao login após confirmação.
- Proteção contra ações duplicadas e limpeza imediata do campo de senha ao enviar o login.
- Validações compartilhadas entre login, cadastro e recuperação de senha, com testes unitários no módulo desktop.
- Sem alteração no banco ou nos endpoints de autenticação existentes.

Validação manual: usar uma conta de teste, verificar cancelamento e conclusão da alteração de senha, testar login novamente e verificar que o fluxo não permite editar o e-mail da conta nas configurações.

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

A distribuição existente via launcher e manifesto permanece inalterada. Nenhuma alteração de banco era necessária para esta versão.
