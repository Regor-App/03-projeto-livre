# Regor

Regor é um projeto acadêmico de uma aplicação social desktop voltada à criação de conexões, amizades e comunidades. A proposta é reunir diferentes formas de interação em um ambiente único, com foco em privacidade, segurança e simplicidade de uso.

O núcleo acadêmico inclui cadastro por e-mail, login por e-mail ou Google, recuperação de senha, edição de perfil, configurações de aparência e privacidade, busca de perfis com visibilidade habilitada, amizades com confirmação mútua e distribuição por launcher.

## Instalação

Baixe o instalador ou o pacote correspondente ao seu sistema em [Releases](https://github.com/Regor-App/03-projeto-livre/releases). É necessário Java 21 e conexão à internet. Os pacotes suportados são Windows x64, macOS Intel, macOS Apple Silicon e Linux x64. O pacote da plataforma inicia automaticamente o backend local e a interface; não é necessário iniciar o Spring Boot manualmente.

O launcher permite escolher releases anteriores com manifesto de integridade, baixar apenas o JAR ou instalar e abrir o pacote compatível com seu sistema. Para obter a interface nova do launcher, baixe novamente `RegorLauncher.jar`.

A versão disponível para download depende da última release publicada. Consulte [o changelog](CHANGELOG.md) para acompanhar o código em desenvolvimento.

## Sessão persistente

Ao entrar, deixe **Manter conectado neste dispositivo** marcado somente em um computador pessoal. O aplicativo guarda o token de renovação no cofre do sistema (DPAPI no Windows, Keychain no macOS, Secret Service via secret-tool no Linux), nunca a senha. A sessão é restaurada e renovada pelo Supabase. Se o cofre não estiver disponível, o login continua funcionando sem persistência. Sair da conta limpa a credencial local e tenta revogar a sessão atual no Supabase, sem encerrar outras sessões. A opção de lembrar o e-mail permanece independente. Valide o cofre de cada sistema antes da distribuição ampla.

## Acessibilidade e navegação

Em Configurações, é possível pular a animação de abertura na próxima execução e consultar a versão instalada. Use Ctrl (Windows/Linux) ou Command (macOS) + 1 para Início, + 2 para Perfil e + 3 para Configurações.

Use o botão no cabeçalho ou Ctrl/Command + B para recolher ou expandir a barra lateral. Em janelas estreitas, o modo compacto é ativado automaticamente.

## Ajuda e diagnóstico

No painel, abra **Ajuda** ou use Ctrl/Command + 4 para verificar a API, copiar um relatório técnico sem credenciais e acessar as releases. O teste mede o tempo de resposta da API, não a saúde do banco ou a autenticação.

## Tecnologias

| Tecnologia | Finalidade |
| --- | --- |
| Java 21 | Linguagem principal |
| JavaFX | Interface gráfica desktop |
| Spring Boot | Backend e API REST |
| Maven | Dependências, testes e empacotamento |
| PostgreSQL / Supabase | Persistência de dados e autenticação (Supabase Auth) |
| Docker / Render | Hospedagem planejada do backend |

## Arquitetura

```mermaid
flowchart LR
    A[Regor Desktop - JavaFX] <-->|HTTP local / HTTPS em produção| B[API REST - Spring Boot]
    B <-->|JDBC| C[(PostgreSQL - Supabase)]
    A <-->|HTTPS| D[Supabase Auth e Data API]
    D <--> C
```

O desktop confirma a sessão no Supabase Auth antes de abrir o painel. O acesso ao perfil usa a Data API e o token da conta. A senha do PostgreSQL fica no backend.

## Estrutura

```text
Regor/
├── README.md
├── LICENSE
├── .gitignore
├── src/
│   ├── backend/
│   ├── desktop/
│   └── launcher/
├── resources/
│   ├── icons/
│   ├── images/
│   ├── backend/
│   └── desktop/
├── database/
│   ├── DER/
│   ├── DL/
│   └── scripts/
├── docs/
│   ├── uml/
│   ├── ui-ux/
│   ├── diagrams/
│   └── presentations/
└── support/
    ├── documents/
    ├── videos/
    ├── tutorials/
    └── references/
```

O `pom.xml` raiz, o `Dockerfile` e os scripts de empacotamento ficam na raiz para execução direta.

## Executar localmente

Requisitos: JDK 21 e Maven 3.9 ou superior. Verifique com `java -version` e `mvn -version`.

```bash
git clone https://github.com/Regor-App/03-projeto-livre.git
cd 03-projeto-livre
mvn clean verify
```

Inicie o backend em um terminal:

```bash
mvn -f src/backend/pom.xml spring-boot:run
```

A API responde em `http://localhost:8080/api/health`. Abra essa URL no navegador para verificar o servidor. O endpoint indica disponibilidade da API, não o estado do banco de dados.

Em outro terminal, execute a interface:

```bash
mvn -f src/desktop/pom.xml javafx:run
```

Clique em **Verificar conexão** na tela inicial. O perfil padrão `standalone` permite testar essa etapa sem um banco configurado. O launcher usa esse perfil e não precisa de chave privada do Supabase. Os serviços adicionais do backend são ativados apenas com o perfil `database`, que requer configuração de banco e credenciais do servidor. A rota de cadastro é única em cada modo.

## Gerar o JAR

Na raiz do repositório:

```bash
mvn clean package
java -jar src/desktop/target/Regor.jar
```

O Maven também gera `src/backend/target/regor-backend.jar`. O JAR desktop inclui as dependências do JavaFX da plataforma usada na compilação. Gere e teste o arquivo no mesmo sistema operacional e arquitetura do computador de destino (por exemplo, Windows x64). O destinatário precisa de Java 21 compatível; o JAR não inclui o próprio JDK.

Para conectar a um backend publicado, utilize a URL HTTPS do serviço, sem barra final:

```bash
java -Dregor.api.url=https://SEU-BACKEND.onrender.com -jar src/desktop/target/Regor.jar
```

A URL também pode ser definida pela variável `REGOR_API_URL`. Antes da entrega definitiva, a URL real poderá ser configurada como padrão no código, para dispensar parâmetros adicionais.

## Banco de dados e hospedagem

O backend pode usar PostgreSQL no Supabase por JDBC. Obtenha os dados de conexão no painel do projeto. Use o pooler em modo de sessão em redes sem IPv6 e configure SSL para produção.

No ambiente do backend (IDE, terminal ou Render), configure as variáveis abaixo com os valores do seu projeto:

| Variável | Valor |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `database` |
| `DB_ENDPOINT` | URL JDBC PostgreSQL, com SSL |
| `DB_USER` | Usuário informado pelo Supabase |
| `DB_PASSWORD` | Senha do banco |
| `PORT` | Porta HTTP (opcional, padrão 8080) |

O Dockerfile pode ser usado em um serviço web Docker no Render. Configure as variáveis no painel do serviço. Não publique senhas, chaves privadas ou arquivos `.env`.

O desktop usa `SUPABASE_URL` e `SUPABASE_PUBLISHABLE_KEY` para entrar no Supabase e acessar o perfil da conta conectada. Na aba **Perfil**, cada pessoa pode editar seu nome de exibição e incluir, editar ou apagar uma bio opcional de até 160 caracteres. As migrações em `database/scripts/supabase/migrations/` criam a tabela e limitam o acesso de cada usuário ao próprio perfil.

Aplique a migração da bio ao Supabase antes de distribuir um JAR que usa esse campo.

Execute os comandos da CLI do Supabase na pasta `database/scripts` ou acrescente `--workdir database/scripts` ao rodá-los na raiz.

## Criação inicial do perfil

Depois da autenticação por e-mail ou Google, contas sem perfil passam pelo assistente de oito etapas: nome, aniversário, gênero opcional, objetivo de amizade/estudo/comunidades, hábitos, interesses, fotos opcionais e revisão. A data de nascimento e demais preferências ficam em uma tabela privada; apenas a idade calculada é exibida ao titular. Não há coleta de localização ou filtro por distância. O perfil começa oculto, inclusive as fotos; a visibilidade é uma escolha separada. A conclusão grava perfil, preferências e fotos em uma transação. Contas com perfil existente seguem diretamente ao painel, sem alteração de seus dados. Aplicar a migração antes de distribuir e validar cadastro por e-mail e Google manualmente.

## Moderação de denúncias

Administradores autorizados podem consultar denúncias pendentes e registrar decisões auditadas pelo SQL Editor. Consulte [o guia de moderação](docs/moderation.md). O painel gráfico administrativo ainda não foi implementado.

## Descobrir por cartões

O painel apresenta um novo perfil por vez. Like (ou arrastar para a direita) envia uma solicitação de amizade; ignorar (ou arrastar para a esquerda) avança sem notificar a outra pessoa. Os ignorados podem ser revisitados. Use as setas para navegar pelas fotos e as opções do cartão para bloquear ou denunciar. Em Minhas fotos, adicione, substitua ou remova até cinco imagens; a primeira posição tem prioridade. O cliente reduz e recodifica as imagens JPEG sem preservar metadados. O acesso às fotos depende da visibilidade dos dois perfis e dos bloqueios. Não há armazenamento público de imagens nem correspondência romântica; a função é voltada à descoberta de amizades. Aplique a migração de descoberta antes da distribuição. A revisão de conteúdo e a validação visual em cada sistema continuam pendentes.

## Amizades

Em **Descobrir**, busque perfis visíveis e envie uma solicitação. Ambos os perfis precisam permitir descoberta para criar a solicitação. Ao preencher o primeiro perfil, a opção de aparecer em Descobrir vem marcada e pode ser desmarcada antes de salvar; as escolhas de perfis existentes são preservadas. O banco mantém o padrão restritivo para clientes que não enviam uma escolha explícita. Na aba **Amigos**, consulte as recebidas, enviadas e aceitas, aceite ou recuse solicitações, cancele envios ou remova amizades. Uma recusa impede novos envios para o mesmo par nesta versão. A lista mostra somente os relacionamentos da conta autenticada; e-mails não são retornados. A migração de amizades deve ser aplicada antes de disponibilizar a versão 1.9.0. Bloqueios e denúncias estão disponíveis nos cartões de perfis; a seção Usuários bloqueados em Amigos permite desbloquear. Bloquear encerra amizades e solicitações existentes, impede novas interações e oculta ambos os perfis na descoberta, inclusive em versões anteriores. Desbloquear não restaura amizades. Denúncias por categoria são privadas, limitadas a 20 por dia e a uma pendente por par; não geram punição automática. A revisão é responsabilidade de administradores autorizados pelo painel do Supabase (tabela user_reports); não existe painel de moderação dentro do Regor. A central de notificações apresenta solicitações recebidas e amizades aceitas, com marcação individual ou coletiva de leitura. A contagem no cabeçalho é atualizada a cada 30 segundos durante a sessão. Avisos de vínculos cancelados, recusados, removidos ou bloqueados são retirados; não há notificações do sistema operacional nem push. Aplique as migrações e valide com contas de teste antes da distribuição ampla.

## Espaço pessoal de estudo e publicações

A tela Publicações oferece rascunhos pessoais com edição e exclusão, limitados a 30 por sessão e 1.000 caracteres por texto. O conteúdo fica somente em memória e é descartado ao sair. Em Comunidades, consulte o catálogo compartilhado, entre ou saia de grupos, filtre suas inscrições e leia avisos aprovados. Qualquer conta pode solicitar a criação de comunidades e enviar avisos nos grupos em que participa; a revisão precede a exibição coletiva. A participação persiste no Supabase e é visível apenas ao titular. Consulte [o guia de comunidades](docs/communities.md).

## Próximas etapas

- [x] Validar a conexão ao PostgreSQL hospedado e criar a primeira migração.
- [x] Implementar entrada com e-mail e Google e edição do nome no próprio perfil.
- [x] Implementar edição da bio do próprio perfil (até 160 caracteres).
- [x] Implementar solicitações e gerenciamento de amizades.
- [x] Implementar espaço pessoal de temas e rascunhos temporários, sem publicação externa.
- [x] Implementar comunidades compartilhadas de estudo, inscrições privadas, criação por usuários e avisos sujeitos a revisão.
- [ ] Implementar feed de publicações de usuários com moderação e permissões no servidor.
- [x] Implementar bloqueio e registro de denúncias.
- [x] Implementar central de notificações de amizades.
- [x] Implementar mensagens textuais no piloto fechado e fila administrativa de denúncias.
- [ ] Validar o piloto e implementar painel gráfico de moderação.
- [x] Preparar empacotamento multiplataforma e launcher de atualizações.
- [ ] Validar os JARs nos sistemas de destino antes da entrega.

A proteção de dados pessoais, a moderação, a segurança das contas e a separação adequada de permissões devem acompanhar o desenvolvimento das funcionalidades sociais.

## Distribuição automatizada

Veja [o guia de releases](docs/releases.md) para gerar e publicar o launcher e os pacotes multiplataforma.

## Confirmação por código

Configure os dois modelos em [docs/auth-email](docs/auth-email/README.md) antes de usar a versão 1.7.0. O login Google continua usando o navegador.
