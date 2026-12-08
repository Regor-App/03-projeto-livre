# Modelos OTP

No Supabase, Authentication > Emails > Templates, configure Confirm signup com o arquivo confirm-signup.html (assunto: Confirme seu e-mail — Regor) e Reset password com reset-password.html (assunto: Redefina sua senha — Regor). Preserve `{{ .Token }}` e mantenha confirmação de e-mail ativa. As versões anteriores a 1.7.0 esperam links de recuperação; atualize os clientes. Teste com código novo no aplicativo. Não altere o callback do Google.
