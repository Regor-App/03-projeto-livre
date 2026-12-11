# Moderação de denúncias

A revisão de denúncias é uma responsabilidade de administradores autorizados. O fluxo abaixo funciona pelo SQL Editor do projeto Supabase; não existe painel gráfico de moderação no Regor. Não conceda acesso administrativo a usuários comuns e não distribua credenciais privadas.

## Fluxo

1. Consulte somente as denúncias pendentes que você está autorizado a revisar.
2. Avalie o contexto disponível de acordo com as regras da comunidade. Uma denúncia não comprova uma infração.
3. Registre a decisão como revisada ou descartada, sem impor punições automáticas.
4. Confira o histórico de decisões. Em situações envolvendo segurança de menores, encaminhe para o responsável adulto pela moderação.

## Consultar a fila

```sql
select id, reason, created_at
from regor_moderation.pending_reports
order by created_at, id
limit 50;
```

A consulta contém identificadores de denúncias, categoria e data, sem e-mail ou nome de perfil. Administradores autorizados podem consultar detalhes estritamente necessários no registro original de `public.user_reports`.

## Registrar decisão

Substitua o identificador de exemplo pelo da denúncia que foi efetivamente revisada. A função retorna falso quando a denúncia já foi resolvida ou não existe.

```sql
select regor_moderation.resolve_report('00000000-0000-0000-0000-000000000000', 'reviewed');
```

Use `dismissed` se a denúncia for descartada. Nenhuma decisão bloqueia, exclui ou suspende uma conta automaticamente.

## Histórico

```sql
select report_id, previous_status, new_status, decided_at, database_role
from regor_moderation.report_decisions
order by decided_at desc
limit 50;
```

O histórico registra mudanças de estado, inclusive as realizadas diretamente na tabela original por um administrador. O papel do banco não identifica individualmente a pessoa responsável pela decisão: contas que compartilham o mesmo papel aparecerão com o mesmo valor. O histórico não contém dados de perfil; sua política de retenção e a identificação individual de moderadores deverão ser definidas antes da adoção ampla.

## Segurança e validação

O schema administrativo não é disponibilizado à API dos clientes. As permissões de anon, authenticated e service_role são revogadas no schema e nas funções administrativas. A RPC de denúncia continua funcionando. O teste transacional usa contas fictícias e é revertido. O bloqueio de usuários permanece independente da revisão.
