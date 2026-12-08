# Distribuição automática

O launcher Swing consulta o manifesto da release estável mais recente, seleciona a plataforma e verifica SHA-256 antes de executar. Cada pacote inclui backend e desktop. Java 21 e internet são necessários; macOS Intel e Apple Silicon têm pacotes distintos. Linux ARM64 não é suportado nesta versão.

## Configuração única

Em Settings > Secrets and variables > Actions > Variables, crie SUPABASE_URL e SUPABASE_PUBLISHABLE_KEY com a URL HTTPS e a chave pública publishable do projeto. Nunca use service_role, senha do banco ou segredo OAuth. Configure RLS no Supabase. O repositório de distribuição precisa estar público.

## Publicar

Após merge na main e CI verde, altere `.github/release-version` para a nova tag (por exemplo, `v1.3.0`) em um commit na main. A versão deve corresponder ao POM raiz; o workflow compila, testa e publica os pacotes antes de tornar a release pública. Não altere esse arquivo em commits de desenvolvimento comuns.

Alternativamente, para publicar por tag (não use os dois métodos para a mesma versão), execute:

    git pull origin main
    git tag v1.3.0
    git push origin v1.3.0

Use uma tag nova para cada release. O workflow compila, testa, gera manifesto e publica todos os arquivos juntos. Se uma publicação falhar deixando uma release draft, revise e remova somente o draft antes de tentar novamente, ou use uma nova tag. Não substitua pacotes publicados. O launcher novo deve ser baixado uma vez da página Releases; o anterior não consulta o manifesto. As atualizações do aplicativo ocorrem ao abrir o launcher e instalar a versão indicada. O launcher não se atualiza sozinho.

O script Bash é o caminho oficial de release (Linux/CI); o script PowerShell antigo é apenas local. A primeira versão com manifesto é necessária para o novo launcher funcionar. Os checksums garantem integridade dos downloads, não assinatura independente. Teste em cada sistema antes da entrega.

## Checklist de entrega

- Execute `mvn -B -ntp clean verify` e `bash scripts/test-launchers.sh`.
- Verifique que as variáveis públicas de Supabase estão configuradas e as migrações existentes aplicadas.
- Gere os quatro pacotes em um diretório dist sem JARs antigos.
- Confira `SHA256SUMS` e o manifesto `release.properties`.
- Em Windows x64, macOS Intel, macOS Apple Silicon e Linux x64, com Java 21 instalado, execute o pacote correspondente com `java -jar Regor-PLATAFORMA.jar`.
- Valide início automático do backend, login, recuperação, perfil, configurações, encerramento e atualização pelo launcher. Use uma conta de teste.

O launcher de download necessita de internet. O JAR da plataforma inicia o backend local automaticamente; a autenticação e os dados remotos ainda exigem internet. Não publique uma release estável antes de verificar os pacotes.

## Escolher versões anteriores

No launcher 1.2.0 ou superior, escolha a versão na lista e clique em **Apenas baixar JAR** ou **Instalar e abrir**. A maior versão estável disponível com manifesto válido é selecionada inicialmente, mesmo se o redirecionamento latest estiver desatualizado. O histórico lista releases estáveis com os quatro pacotes e manifesto, e verifica o manifesto da versão selecionada antes do download. Os arquivos são armazenados em `~/.regor/downloads/<tag>/`. Em falhas da API do GitHub, a versão mais recente continua disponível se o manifesto puder ser consultado. Releases sem checksums publicados não são oferecidas para execução automática. Versões antigas podem não funcionar com o backend ou banco atuais.

Em caso de problemas após a instalação, consulte **Ajuda** no painel e execute o diagnóstico da API. Revise o relatório antes de compartilhá-lo.
