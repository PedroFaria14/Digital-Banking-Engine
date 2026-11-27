# Evidências reais — Finora

As capturas desta pasta são geradas por `npm run e2e -- --evidence`, dentro de
`frontend/`, com dados fictícios em Compose isolado. Nunca use credenciais reais.

O comando padrão `npm run e2e` grava PNGs e JUnit somente em
`frontend/test-results/` (ignorado pelo Git). Não há gravação de trace, HAR ou vídeo,
que podem conter credenciais e Authorization. O CI publica apenas PNGs e JUnit.

As capturas são evidências de uma execução local, não prova de execução no GitHub
ou de conformidade WCAG completa. Consulte `../entrega-final.md` para resultados.

## Galeria — execução local de 27/11/2026

### Dashboard desktop
![Dashboard desktop](dashboard-1440.png)

### Dashboard mobile
![Dashboard mobile](dashboard-390.png)

### Operações
![Operações desktop](operations-1440.png)

### Extrato
![Extrato desktop](statement-1440.png)

### Notificações
![Notificações desktop](notifications-1440.png)

### Comprovante com precisão decimal
![Comprovante mobile](receipt-390.png)

### Swagger local
![Swagger desktop](swagger-1440.png)

Também há capturas de login, cadastro, contas/detalhes e perfil em 390/1440 px.
Os testes verificam adicionalmente 768 px, com PNGs no diretório temporário de resultados.
