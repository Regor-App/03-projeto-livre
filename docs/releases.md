# Distribuição automática

O launcher Swing consulta o manifesto da release estável mais recente, seleciona a plataforma e verifica SHA-256 antes de executar. Cada pacote inclui backend e desktop. Java 21 e internet são necessários; macOS Intel e Apple Silicon têm pacotes distintos. Linux ARM64 não é suportado nesta versão.

## Configuração única

Em Settings > Secrets and variables > Actions > Variables, crie SUPABASE_URL e SUPABASE_PUBLISHABLE_KEY com a URL HTTPS e a chave pública publishable do projeto. Nunca use service_role, senha do banco ou segredo OAuth. Configure RLS no Supabase. O repositório de distribuição precisa estar público.

## Publicar

Após merge na main e CI verde, execute:

    git pull origin main
    git tag v0.8.0
    git push origin v0.8.0

Use uma tag nova para cada release. O workflow compila, testa, gera manifesto e publica todos os arquivos juntos. Se uma publicação falhar deixando uma release draft, revise e remova somente o draft antes de tentar novamente, ou use uma nova tag. Não substitua pacotes publicados. O launcher novo deve ser baixado uma vez da página Releases; o anterior não consulta o manifesto. As atualizações do aplicativo ocorrem ao abrir o launcher e instalar a versão indicada. O launcher não se atualiza sozinho.

O script Bash é o caminho oficial de release (Linux/CI); o script PowerShell antigo é apenas local. A primeira versão com manifesto é necessária para o novo launcher funcionar. Os checksums garantem integridade dos downloads, não assinatura independente. Teste em cada sistema antes da entrega.
