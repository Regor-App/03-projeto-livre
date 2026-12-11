# Mensagens — etapa inicial

O chat é textual, fechado por padrão, separado da descoberta e limitado a contatos conhecidos cuja amizade esteja ativa. A autorização depende da revisão de um adulto responsável pela moderação, confirmação das idades e consentimento de ambas as pessoas; não é concedida automaticamente pelo aplicativo. A aprovação é temporária (até 30 dias). Faixas etárias incompatíveis e informações de idade ausentes são recusadas; data informada no cadastro não é, isoladamente, verificação de idade.

O cliente lista somente contatos autorizados, consulta até 100 mensagens recentes, envia texto de até 1.000 caracteres e permite marcar mensagens como lidas, bloquear e denunciar. Não há anexos, localização, chamadas, mensagens a desconhecidos ou links permitidos. O filtro de padrões de links e contatos é limitado e não substitui moderação. Limites de envio são aplicados no servidor.

As tabelas ficam em um schema privado, sem acesso direto dos clientes. Cada RPC usa a identidade da sessão, verifica amizade, bloqueios, faixa etária e validade da aprovação. A remoção da amizade elimina a aprovação e as mensagens associadas por cascata. As mensagens não têm criptografia de ponta a ponta.

A atualização da interface é manual nesta etapa. O contador de mensagens não lidas aparece na lista de contatos, não na central geral de notificações. Não há aprovações reais criadas pelo schema inicial. Antes de disponibilizar conversas reais, a instituição precisa definir processo de verificação e moderação por adultos autorizados, retenção e resposta a incidentes. Os testes usam registros fictícios revertidos por transação.
