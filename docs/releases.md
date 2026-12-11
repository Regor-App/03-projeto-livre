# Distribuição automática

Uma release contém dois executáveis Java: `Regor.jar` (desktop JavaFX) e `regor-backend.jar` (Spring Boot), além de `SHA256SUMS`. Não há pacotes separados por sistema nem launcher de download. Cada JAR é compilado e testado pelo respectivo POM sem construir o outro programa.

## Configuração

Em Settings > Secrets and variables > Actions > Variables, crie SUPABASE_URL e SUPABASE_PUBLISHABLE_KEY com a URL HTTPS e a chave pública publishable. Nunca use service_role, senha do banco ou segredo OAuth na distribuição. O cliente aceita substituição via variáveis de ambiente. Configure o backend separadamente em tempo de execução; o schema inicial está em `db/schema.sql`.

## Publicar

Mantenha a versão igual nos três POMs. Após CI verde, altere `.github/release-version` para uma nova tag correspondente à versão Maven e faça merge na main, ou publique a tag correspondente na main (não use ambos os métodos). O workflow único executa os dois builds independentes, verifica a estrutura dos JARs, calcula SHA-256 e publica os dois em uma release inicialmente draft. Uma release já publicada não é sobrescrita.

Para testar localmente com as variáveis públicas configuradas:

```bash
bash scripts/build-release.sh v1.19.0
(cd dist && sha256sum -c SHA256SUMS)
```

No PowerShell, `./build.ps1` compila os dois artefatos sem unir seus conteúdos. Execute os programas separadamente:

```bash
java -jar regor-backend.jar
java -jar Regor.jar
```

Para produção, configure o servidor conforme README e aponte o desktop para a URL HTTPS via REGOR_API_URL. Para trocar de versão, baixe o JAR desejado em Releases. Versões anteriores podem ter um formato diferente.

## Limitações e testes

O JAR desktop contém os módulos JavaFX nativos de Windows x64, macOS Intel, macOS Apple Silicon e Linux x64. Os módulos são preservados em diretórios internos distintos porque os binários das duas arquiteturas macOS usam os mesmos nomes. Um bootstrap do desktop seleciona os módulos pelo sistema e arquitetura do JDK, sem iniciar o servidor. A persistência segura da sessão ainda utiliza os cofres nativos de cada sistema; não substitua por armazenamento em texto puro.

É necessário JDK 21 compatível, internet para serviços remotos e dependências gráficas do sistema. Não são suportados Windows ARM64 ou Linux ARM64. O CI Linux verifica os quatro conjuntos de módulos, mas não comprova execução gráfica em outros sistemas. Teste manualmente o mesmo Regor.jar em todos os destinos antes da entrega.
