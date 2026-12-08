# Modelos OTP

No Supabase, Authentication > Emails > Templates, configure Confirm signup com o arquivo confirm-signup.html (assunto: Confirme seu e-mail — Regor) e Reset password com reset-password.html (assunto: Redefina sua senha — Regor). Preserve `{{ .Token }}` e mantenha confirmação de e-mail ativa. As versões anteriores a 1.7.0 esperam links de recuperação; atualize os clientes. Teste com código novo no aplicativo. Não altere o callback do Google.

A partir da versão 1.7.1, o campo aceita códigos de 6 a 8 dígitos; mantenha o código completo recebido e não o corte. A validação final é responsabilidade do Supabase.

Na versão 1.8.0, a confirmação por código abre o painel automaticamente usando a sessão retornada pelo Supabase. Para contas existentes, o aviso explícito depende de autenticação válida; sem comprovação, a interface oferece login e recuperação sem revelar a existência de contas.
