# Regor — sistema visual 1.17 ("Midnight Rose")

As referências orientam a composição e a identidade, preservando integralmente os controles funcionais e de privacidade.

## Tipografia
- Família principal: **Plus Jakarta Sans** empacotada localmente (`Regular`, `Medium`, `SemiBold`, `Bold`, `ExtraBold`, licença SIL OFL 1.1), com fallback para `System`.
- Relatórios técnicos de diagnóstico em fonte monoespaçada (`Fira Code` / `Monospaced`).

## Paleta por tokens semânticos
- **Tema escuro (padrão):** fundo `#0e0a0d`, menu `#130e12`, superfícies `#1a1319` / `#241a22`, borda `#2d212a`, texto `#f9eff4`, secundário `#bba7b2`.
- **Tema claro:** fundo `#faf6f8`, menu e superfícies `#ffffff` / `#f5edf1`, borda `#eadbe3`, texto `#1e1218`, secundário `#67525d`.
- **Marca e estados:** ação principal `#e11d48` (hover `#f43f5e` / `#be123c`), destaque suave `#361420` (escuro) / `#ffe4eb` (claro), anel de foco `#ffa2b6` (escuro) / `#e11d48` (claro).

## Componentes e ergonomia
- Alvos interativos com altura mínima de 44 px, espaçamento em múltiplos de 4/8 px e contraste mínimo de 4.5:1 nos dois temas.
- Ícones vetoriais SVG consistentes (sem emojis estruturais), avatares circulares determinísticos por iniciais e pílulas semânticas de estado.
- Alternância rápida de tema claro/escuro diretamente no cabeçalho e em Configurações.
- Login com as ilustrações originais e tipografia unificada; onboarding em cartão elevado com indicador de etapa; painel com hero de duas ações e grade 2×2 de acesso rápido.
- Rótulos acessíveis e navegação por teclado; nenhum dado de exemplo é apresentado como real em execução normal.

## Verificação manual
Conferir login, recuperação de senha, onboarding, redimensionamento, temas claro e escuro, navegação, fotos, amizades, mensagens, notificações e diálogos. Preservar todas as escolhas de privacidade e bloqueios. Não adicionar localização, correspondência romântica, métricas de popularidade ou recursos não implementados.
