# Guardanapo (Napkin)

## Regras de Curadoria

- Priorizar regras recorrentes; não usar como diário de execução.
- Máximo de 10 itens por categoria.
- Cada item contém data e uma ação explícita.

## Execução e Validação (Prioridade Máxima)

1. **[2026-11-27] O repositório Git está na pasta interna.**
   Faça isto em vez disso: execute comandos na pasta interna `Digital-Banking-Engine/`,
   não na pasta pai que contém `Docs/` e o repositório.
2. **[2026-11-27] Integração exige PostgreSQL real.**
   Faça isto em vez disso: use `backend/mvnw.cmd -P integration verify` com Docker
   ativo; não substitua por H2 nem apresente um teste com stub como integração real.

## Confiabilidade de Shell e Comandos

1. **[2026-11-27] O backend local não importa o .env do Compose.**
   Faça isto em vez disso: defina `DB_PASSWORD` e `JWT_SECRET` no processo Java;
   para Compose, configure `POSTGRES_PASSWORD` e `JWT_SECRET` no `.env` ignorado pelo Git.
2. **[2026-11-27] O backend Docker usa o contexto da raiz.**
   Faça isto em vez disso: execute `docker build -f backend/Dockerfile .` na raiz,
   permitindo aos testes ler os contratos em `docs/`; não use `backend/` como contexto.

## Diretivas do Usuário

1. **[2026-11-27] Seguir os dois documentos cumulativamente.**
   Faça isto em vez disso: preserve SOLID, Clean Code e os cinco patterns do escopo,
   usando o documento Clean Architecture para detalhar as fronteiras do backend.
