# Comunidades compartilhadas

O catálogo inicial contém Programação, Ciências, Design e Estudos e projetos. O usuário autenticado pode pesquisar, participar e sair. A inscrição fica no Supabase e é preservada em outros dispositivos. Os avisos de cada comunidade são exibidos somente a membros, sem divulgar nomes, perfis, lista de membros ou dados de contato. A administração controla o catálogo e os avisos pelo SQL Editor, com acesso privilegiado.

A migração 20261211214550_add_shared_study_communities cria três tabelas com RLS e funções SQL invocadoras. Clientes não podem criar ou editar avisos nem alterar inscrições de terceiros. O feed apresenta até 50 avisos, o catálogo até 100 comunidades ativas. Não existe chat em grupo nem conteúdo publicado por usuários.

## Administração

Administradores autorizados podem criar temas e publicar avisos de estudo sem dados pessoais, usando as tabelas study_communities e study_community_notices no painel. Para retirar uma comunidade do catálogo, marque active=false. O acesso aos avisos é imediatamente bloqueado pelo servidor.

## Validação

Com duas contas fictícias, verifique catálogo, ingresso repetido, aviso após ingresso, isolamento das inscrições, tentativa de saída por outra conta e perda de acesso após saída. A migração foi aplicada e essas verificações passaram em transação revertida no projeto Regor. Testar manualmente o JavaFX em cada plataforma antes de distribuição ampla.
