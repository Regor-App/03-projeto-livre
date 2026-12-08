package app.regor.desktop;

/** Local, self-contained OAuth return page. Never includes callback parameters. */
final class CallbackPage {
    enum State { RECEIVED, DENIED, INVALID, EXPIRED }
    private CallbackPage() {}

    static String render(State state) {
        String title = switch (state) {
            case RECEIVED -> "Retorno recebido.";
            case DENIED -> "Autenticação não autorizada.";
            case INVALID -> "Retorno inválido.";
            case EXPIRED -> "Esta solicitação já foi encerrada.";
        };
        String detail = switch (state) {
            case RECEIVED -> "O Regor recebeu o retorno e vai confirmar a sessão no aplicativo.";
            case DENIED -> "A autorização não foi concluída. Você pode iniciar uma nova tentativa no aplicativo.";
            case INVALID -> "Não foi possível identificar o retorno. Inicie uma nova tentativa no Regor, se necessário.";
            case EXPIRED -> "Volte ao Regor para conferir o resultado ou iniciar uma nova tentativa.";
        };
        String symbol = state == State.RECEIVED
            ? "<path d=\"m7 12 3 3 7-7\"/>"
            : "<path d=\"M12 7v6m0 4h.01\"/>";
        String eyebrow = state == State.RECEIVED ? "RETORNO RECEBIDO" : "ATENÇÃO";
        return """
            <!doctype html>
            <html lang="pt-BR">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <meta name="referrer" content="no-referrer">
            <title>Regor — Autenticação</title>
            <style>
            *{box-sizing:border-box}
            :root{color-scheme:light dark;--bg:#f8f5f2;--panel:#fffdfb;--ink:#30292b;--muted:#716267;--line:#e8dfe0;--brand:#790811;--soft:#f5e5e7;--accent:#741823}
            body{margin:0;min-height:100vh;min-height:100svh;background:var(--bg);color:var(--ink);font:16px/1.6 system-ui,sans-serif;display:grid;place-items:center;padding:24px}
            .shell{width:min(100%%,480px)}
            header{display:flex;align-items:center;gap:12px;margin:0 0 24px}
            .mark{display:grid;place-items:center;width:42px;height:42px;border-radius:10px;background:var(--brand);color:white;font:bold 30px Georgia,serif}
            .brand{font:bold 28px Georgia,serif;letter-spacing:-.6px}
            main{background:var(--panel);border:1px solid var(--line);border-radius:20px;padding:36px;box-shadow:0 10px 36px #3b19200d}
            .icon{display:grid;place-items:center;width:54px;height:54px;border-radius:16px;color:var(--accent);background:var(--soft);margin-bottom:22px}
            .icon svg{width:30px;height:30px;fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}
            .eyebrow{color:var(--accent);font-size:11px;font-weight:750;letter-spacing:1.6px}
            h1{font:700 clamp(27px,5vw,34px)/1.17 Georgia,serif;letter-spacing:-.6px;margin:10px 0 14px}
            p{margin:0;color:var(--muted)}
            .next{border-top:1px solid var(--line);margin-top:26px;padding-top:20px}
            .next strong{display:block;margin-bottom:4px;color:var(--ink)}
            .next p,footer{font-size:13px}
            footer{margin:20px 0 0;color:var(--muted);text-align:center}
            @media(max-width:400px){main{padding:25px}body{padding:18px}}
            @media(prefers-color-scheme:dark){:root{--bg:#201c1e;--panel:#292427;--ink:#f3ebed;--muted:#c2b3b8;--line:#42383d;--brand:#790811;--soft:#493039;--accent:#f4aebd}}
            </style>
            </head>
            <body>
            <div class="shell">
            <header><span class="mark" aria-hidden="true">R</span><span class="brand">Regor</span></header>
            <main>
            <div class="icon" aria-hidden="true"><svg viewBox="0 0 24 24">%s</svg></div>
            <div class="eyebrow">%s</div>
            <h1>%s</h1>
            <p>%s</p>
            <div class="next"><strong>Volte ao aplicativo Regor</strong>
            <p>Você pode fechar esta aba e retornar à janela do aplicativo para continuar.</p></div>
            </main>
            <footer>Regor · Autenticação local</footer>
            </div>
            </body>
            </html>
            """.formatted(symbol, eyebrow, title, detail);
    }
}
