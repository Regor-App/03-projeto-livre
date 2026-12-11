# Comunidades compartilhadas

Qualquer conta autenticada pode criar uma comunidade, participar ou sair de um grupo e enviar avisos nas comunidades de que participa. Novos espaços e avisos passam por revisão antes de aparecerem aos demais usuários. A seção Minhas solicitações exibe o status de cada envio. O criador entra automaticamente na comunidade aprovada.

O catálogo inicial contém Programação, Ciências, Design e Estudos e projetos. A participação é persistente, privada e não revela a identidade dos demais membros. Não há chat em grupo. Limites: 10 envios por dia por conta, título de 80 caracteres, descrição de 500 e aviso de 2.000.

## Administração

A revisão deve ser feita por administradores autorizados, no SQL Editor do Supabase. Avaliar relevância, dados pessoais, segurança e adequação ao espaço de estudo antes de aprovar. A tabela study_community_submissions contém a fila pendente; o procedimento privado regor_moderation.review_community_submission(uuid, boolean) aprova ou recusa, registrando data e estado. Na aprovação de um aviso, a associação do autor ao grupo é novamente verificada. Não conceder acesso de revisão a clientes. A administração pode desativar comunidades e retirar avisos inadequados.

## Validação

Aplicar as duas migrações de comunidades antes da distribuição. Testes com duas contas fictícias, em transações revertidas, confirmaram participação, isolamento, envio pendente, rejeição de avisos de não membros, bloqueio de aprovação por clientes e visibilidade após aprovação. A revisão manual deve ser operada antes de oferecer a funcionalidade amplamente. Validar a interface JavaFX nas plataformas de destino.
