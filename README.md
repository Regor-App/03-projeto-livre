# Regor

Regor é um projeto acadêmico de uma aplicação social desktop voltada à criação de conexões, amizades e comunidades. A proposta é reunir diferentes formas de interação em um ambiente único, com foco em privacidade, segurança e simplicidade de uso.

O projeto está em desenvolvimento. Esta versão inicial contém uma interface de boas-vindas e uma API REST mínima para verificar a disponibilidade do servidor. As demais funcionalidades ainda não foram implementadas.

## Tecnologias

| Tecnologia | Finalidade |
| --- | --- |
| Java 21 | Linguagem principal |
| JavaFX | Interface gráfica desktop |
| Spring Boot | Backend e API REST |
| Maven | Dependências, testes e empacotamento |
| PostgreSQL / Supabase | Persistência de dados (configuração futura) |
| Docker / Render | Hospedagem planejada do backend |

## Arquitetura

```mermaid
flowchart LR
    A[Regor Desktop - JavaFX] <-->|HTTP local / HTTPS em produção| B[API REST - Spring Boot]
    B <-->|JDBC| C[(PostgreSQL - Supabase)]
```

O aplicativo desktop não se conecta diretamente ao banco de dados. As operações de persistência e as credenciais ficam no backend. A entrega acadêmica está prevista em um JAR executável do módulo desktop, com o servidor hospedado separadamente. O funcionamento completo dependerá de internet quando o backend estiver publicado.

## Estrutura

```text
.
├── backend/          # API Spring Boot e testes
├── desktop/          # JavaFX, cliente HTTP e recursos visuais
├── Dockerfile        # Imagem do backend
├── pom.xml           # Projeto Maven multimódulo
└── README.md
```

## Executar localmente

Requisitos: JDK 21 e Maven 3.9 ou superior. Verifique com `java -version` e `mvn -version`.

```bash
git clone https://github.com/Regor-App/03-projeto-livre.git
cd 03-projeto-livre
mvn clean verify
```

Inicie o backend em um terminal:

```bash
mvn -f backend/pom.xml spring-boot:run
```

A API responde em `http://localhost:8080/api/health`. Abra essa URL no navegador para verificar o servidor. O endpoint indica disponibilidade da API, não o estado do banco de dados.

Em outro terminal, execute a interface:

```bash
mvn -f desktop/pom.xml javafx:run
```

Clique em **Verificar conexão** na tela inicial. O perfil padrão `standalone` permite testar essa etapa sem um banco configurado.

## Gerar o JAR

Na raiz do repositório:

```bash
mvn clean package
java -jar desktop/target/Regor.jar
```

O Maven também gera `backend/target/regor-backend.jar`. O JAR desktop inclui as dependências do JavaFX da plataforma usada na compilação. Gere e teste o arquivo no mesmo sistema operacional e arquitetura do computador de destino (por exemplo, Windows x64). O destinatário precisa de Java 21 compatível; o JAR não inclui o próprio JDK.

Para conectar a um backend publicado, utilize a URL HTTPS do serviço, sem barra final:

```bash
java -Dregor.api.url=https://SEU-BACKEND.onrender.com -jar desktop/target/Regor.jar
```

A URL também pode ser definida pela variável `REGOR_API_URL`. Antes da entrega definitiva, a URL real poderá ser configurada como padrão no código, para dispensar parâmetros adicionais.

## Banco de dados e hospedagem

A configuração JDBC está preparada, mas nenhum projeto Supabase foi conectado. Crie um banco PostgreSQL no Supabase e obtenha os dados de conexão em seu painel. Use preferencialmente o pooler em modo de sessão se o servidor não oferecer IPv6. Para produção, use SSL com a configuração adequada ao provedor.

No ambiente do backend (IDE, terminal ou Render), configure as variáveis abaixo com os valores do seu projeto:

| Variável | Valor |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `database` |
| `DB_ENDPOINT` | URL JDBC PostgreSQL, com SSL |
| `DB_USER` | Usuário informado pelo Supabase |
| `DB_PASSWORD` | Senha do banco |
| `PORT` | Porta HTTP (opcional, padrão 8080) |

O Dockerfile pode ser usado em um serviço web Docker no Render. Configure as variáveis no painel do serviço. Não publique senhas, chaves privadas ou arquivos `.env`. Não há tabelas ou migrações nesta etapa.

## Próximas etapas

- [ ] Conectar o PostgreSQL hospedado e criar migrações.
- [ ] Implementar autenticação, perfis e controle de acesso.
- [ ] Implementar amizades, comunidades e publicações.
- [ ] Implementar mensagens, notificações e ferramentas de bloqueio e denúncia.
- [ ] Publicar a API e validar o JAR final.

A proteção de dados pessoais, a moderação, a segurança das contas e a separação adequada de permissões devem acompanhar o desenvolvimento das funcionalidades sociais.

## Distribuição automatizada

Veja [o guia de releases](docs/releases.md) para gerar e publicar o launcher e os pacotes multiplataforma.
