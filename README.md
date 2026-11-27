# Finora — Digital Banking Platform

Aplicação bancária **educacional e exclusivamente web**, baseada nas especificações
`Finora-Projeto-Atualizado.md` e `Finora-Clean-Architecture.md`.
Não utiliza dinheiro real, Pix real nem dados bancários reais.

## Estado atual

**Incrementos 1 a 7 concluídos localmente:** backend REST e interface Angular integrada para
cadastro/login, dashboard, contas, operações, extrato, notificações e perfil.
Os cinco Design Patterns previstos estão implementados no backend.
Swagger, suíte E2E, workflow de CI e evidências reais estão implementados.
Publicação/execução do CI no GitHub ainda dependem de commit e push autorizados;
não há alegação de pipeline remoto aprovado.

## Tecnologias

- Java 21, Spring Boot 3.5.16, Maven Wrapper 3.9.11.
- Angular 22.3, TypeScript 6.0, RxJS e Vitest.
- PostgreSQL 17.11, Spring Data JPA e Flyway.
- Spring Security/OAuth2 Resource Server, JWT, BCrypt e Bean Validation.
- Actuator, JUnit 5, Mockito, ArchUnit e Testcontainers.
- Docker Compose; imagens de aplicação com runtime non-root.

## Executar com Docker

Na raiz deste repositório (a pasta interna `Digital-Banking-Engine/`):

1. Copie `.env.example` para `.env`.
2. Substitua `POSTGRES_PASSWORD` por uma senha **local**, não reutilizada.
3. Gere uma chave aleatória em Base64 de pelo menos 32 bytes e preencha `JWT_SECRET`.
   Veja o comando seguro em [guia-do-projeto.md](guia-do-projeto.md).
4. Com o Docker Engine ativo, execute:

```shell
docker compose up --build --wait
```

- Interface: <http://localhost:4200>.
- Swagger UI: <http://localhost:4200/docs/>.
- Backend/readiness: <http://localhost:8080/actuator/health/readiness>.
- PostgreSQL: `localhost:5432` (uso local apenas).

Para parar sem apagar os dados: `docker compose down`.

## Usar a interface

1. Abra a interface e escolha **Criar meu acesso**. Não existem usuários de exemplo.
2. Cadastre-se e faça login. Em **Minhas contas**, confirme a criação de uma conta.
3. Em **Operações**, faça um depósito simulado; revise os dados antes de confirmar.
4. Experimente saque e transferência. O destino de transferência usa o **ID** da
   conta, não seu número; o destinatário pode ser outro cliente cadastrado.
5. Consulte **Extrato**, **Notificações** e **Meu perfil** pela navegação.

O token fica **somente em memória**: recarregar a página exige novo login.
Uma resposta financeira perdida não é apresentada como rejeição ou sucesso:
**Tentar com a mesma chave** repete a intenção original sem duplicar o efeito.
Sair/recarregar perde essa chave em memória; confira o extrato antes de criar outra intenção.

As páginas privadas são `/inicio`, `/contas`, `/contas/:id`, `/operacoes`,
`/extrato`, `/notificacoes` e `/perfil`. `/entrar` e `/cadastro` são públicas;
`/status` mantém a verificação de disponibilidade da fundação.

## APIs disponíveis

| Método | Endpoint | Acesso |
|---|---|---|
| POST | `/api/auth/register` | Público; cria um cliente, HTTP 201 |
| POST | `/api/auth/login` | Público; retorna JWT de 15 minutos |
| GET | `/api/users/me` | `Authorization: Bearer <token>`; somente o próprio perfil |
| POST | `/api/accounts` | Bearer; body `{}`; cria conta própria com saldo zero |
| GET | `/api/accounts` | Bearer; contas próprias paginadas por `page`/`size` |
| GET | `/api/accounts/{id}` | Bearer; consulta de conta própria e saldo |
| POST | `/api/transactions` | Bearer e `Idempotency-Key`; depósito, saque ou transferência simulados |
| GET | `/api/accounts/{id}/transactions` | Bearer; extrato próprio com período/tipo e paginação |
| GET | `/api/notifications` | Bearer; notificações próprias paginadas, em pt-BR/en |
| PATCH | `/api/notifications/{id}/read` | Bearer e `{}`; marca leitura sem alterar o primeiro horário |

Os endpoints também passam pelo proxy da interface em `http://localhost:4200/api/...`.
Senhas têm pelo menos 12 caracteres e no máximo 72 bytes UTF-8, sem truncamento.
Cadastro/login têm limite local de 10 requisições por rota/endereço de conexão a
cada 15 minutos. Com `PROXY_SHARED_SECRET` independente configurado, o proxy
autenticado aplica essa quota por IP de cliente; sem ele permanece o fallback por
conexão. [Configuração e confiança](docs/seguranca-e-scans.md). Não há refresh token ou login por cookie.

Operações financeiras exigem `Idempotency-Key` em UUID. Repita a mesma chave e
payload para recuperar o resultado sem movimentar dinheiro novamente; use uma chave
nova somente para uma nova intenção. Saldos e histórico são atômicos. Depósitos são
simulados e não representam entrada real de dinheiro.

Notificações são simuladas por Observer após commit e persistidas em nova transação.
Falha de notificação não desfaz a operação financeira já confirmada. Não há garantia
de entrega externa, broker ou outbox nesta versão educacional.

## Testes

Backend, dentro de `backend/`:

```powershell
.\mvnw.cmd verify
.\mvnw.cmd -P integration verify
```

O segundo comando exige Docker e cria um PostgreSQL descartável.
Em Linux/macOS, use `sh mvnw` no lugar de `.\mvnw.cmd`.

Frontend, dentro de `frontend/`:

```shell
npm ci
npm test
npm run typecheck
npm run build
npm run typecheck:e2e
npm run contract:lint
npm run e2e:install
npm run e2e
npm run format:check
```

Validação após o review em 27/11/2026: **213 testes backend, 54 frontend e 6 E2E aprovados**;
builds, typechecks, contrato e actionlint aprovados. `npm audit` não reportou
vulnerabilidades conhecidas. O E2E usa Compose isolado com PostgreSQL real, sem `.env`
ou dados do ambiente normal, e remove seus recursos ao terminar.
Detalhes e limites em [entrega final](docs/entrega-final.md).
Scans do JAR e das imagens aprovados sem HIGH/CRITICAL bloqueante, mantendo apenas
as duas [exceções Spring aprovadas até 27/12/2026](docs/seguranca-e-scans.md).

## Arquitetura e interface

Veja o [diagrama e justificativas dos cinco patterns](docs/arquitetura.md) e os
[exemplos de chamadas HTTP](docs/exemplos-api.http).

![Dashboard Finora com dados fictícios](docs/evidencias/dashboard-1440.png)

Mais capturas reais: [galeria desktop/mobile](docs/evidencias/README.md).

## Documentação

- [Guia do projeto](guia-do-projeto.md): execução, variáveis e solução de problemas.
- [Documentação técnica](documentacao-opencode.md): camadas, fluxos e decisões.
- [Escopo e acompanhamento](docs/escopo-e-etapas.md): requisitos das duas especificações.
- [Contrato OpenAPI](docs/openapi.yaml): endpoints efetivamente disponíveis.
- [Catálogo de erros](docs/error-catalog.yaml): códigos, status e mensagens localizadas.
- [Autenticação e segurança](docs/autenticacao.md): fluxos, configuração, testes e limitações.
- [Validação da fundação](docs/validacao-fundacao.md): resultados de testes, Docker e navegador.
- [Domínio e persistência](docs/dominio-e-persistencia.md): modelo, invariantes e resultados da etapa 2.
- [Núcleo bancário e patterns](docs/nucleo-bancario.md): operações, idempotência, transações e validação da etapa 4.
- [Extrato e notificações](docs/extrato-e-notificacoes.md): filtros, Observer, leitura e garantias da etapa 5.
- [Segurança e melhorias do review](docs/seguranca-e-scans.md): navegação, proxy autenticado, patches, scans e exceções com vencimento.

## Entrega e publicação

As sete etapas técnicas foram concluídas. O workflow está em `.github/workflows/ci.yml`;
após commit/push autorizados, confirme a execução no GitHub Actions.
Nenhum deploy automático é realizado. Este projeto continua exclusivamente educacional.
