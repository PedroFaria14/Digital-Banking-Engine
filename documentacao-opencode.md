# Documentação técnica — Finora

## Fontes e escopo

Implementação baseada em `Docs/Finora-Projeto-Atualizado.md` e
`Docs/Finora-Clean-Architecture.md`, fornecidos fora do repositório Git interno.
Os documentos originais permanecem intactos. A matriz consolidada de requisitos
fica em `docs/escopo-e-etapas.md`.

Não existe `.agent/`. O catálogo de erros inicial fica em `docs/error-catalog.yaml`.
Não aplicar bibliotecas, envelopes ou stack de outra plataforma: este backend é
Java/Spring Boot, com contrato de erro centralizado específico do Finora.

## Arquitetura

Monólito com Clean Architecture e frontend Angular separado.

| Camada | Responsabilidade | Dependências permitidas |
|---|---|---|
| `domain` | Entidades, value objects, invariantes e erros bancários | Java e o próprio domínio |
| `application` | Casos de uso, portas e coordenação dos patterns | Domínio e Java |
| `adapter` | HTTP/DTOs, persistência JPA, mapeadores e eventos | Portas, domínio e ferramentas externas |
| `infrastructure` | Composição Spring, segurança e transações | Camadas internas e frameworks |

Após o incremento 6, há autenticação, contas, operações, extrato e notificações
no backend e uma interface Angular integrada para esses fluxos e o perfil próprio.
Portas isolam persistência, numeração, idempotência, eventos, hash, token e identidade.
Strategy/Factory/Chain/Facade ficam na aplicação em Java puro; o decorador
transacional fica na infraestrutura. Controllers/DTOs chamam portas de entrada.
Nenhum caso de uso importa Spring/JPA/JWT. `BankingApplication` compõe o Spring.

## Estrutura e pontos de alteração

- `backend/pom.xml`: Spring Boot 3.5.16 e dependências gerenciadas pelo BOM.
- `backend/.mvn/`, `mvnw`, `mvnw.cmd`: Maven 3.9.11 com checksum SHA-256.
- `backend/src/main/resources/application.yml`: configuração externa, JPA, Flyway,
  pool, health, CORS e logs JSON.
- `backend/src/main/resources/db/migration/`: migrações versionadas.
- `backend/.../domain/model/`: `Money`, `EmailAddress`, `User`, `Account`,
  `BankTransaction`, `Notification` e enums.
- `backend/.../application/port/out/`: repositórios sem tipos Spring/JPA.
- `backend/.../adapter/out/persistence/`: entidades, mapeadores, repositórios
  Spring Data e adaptadores injetados por construtor.
- `backend/.../infrastructure/security/SecurityConfiguration.java`: segurança atual.
- `backend/.../infrastructure/security/JwtConfiguration.java`: chave externa,
  encoder/decoder e validação de algoritmo/claims.
- `backend/.../infrastructure/security/AuthRateLimitFilter.java`: limite local de tentativas.
- `backend/.../application/usecase/`: cadastro, login e perfil sem frameworks.
- `backend/.../adapter/in/web/`: controllers, DTOs, validação e erros localizados.
- `backend/.../application/pattern/`: estratégias de depósito/saque/transferência,
  factory, cadeia de validação e facade.
- `backend/.../infrastructure/transaction/TransactionalTransactionFacade.java`:
  unidade de trabalho `READ_COMMITTED`, timeout de 10 segundos.
- `backend/.../adapter/out/persistence/PostgresTransactionIdempotencyAdapter.java`:
  lock transacional por usuário/chave e ponteiro para o histórico persistido.
- `backend/.../domain/event/TransactionCompleted.java`: evento imutável com ID da
  operação, tipo e destinatários distintos; sem nomes, e-mails, valores ou credenciais.
- `backend/.../adapter/out/event/`: ponte Spring e Observer `AFTER_COMMIT`.
- `backend/.../infrastructure/transaction/TransactionalNotificationDelivery.java`:
  persistência do lote de notificações em `REQUIRES_NEW`, separada do dinheiro.
- `backend/.../application/usecase/GetStatementService.java`: autoriza a conta antes
  de consultar histórico; `StatementQuery` é independente de framework.
- `backend/src/main/resources/messages*.properties`: mensagens pt-BR/en.
- `frontend/src/app/core/health/`: cliente HTTP de readiness e testes.
- `frontend/src/app/core/api/`: cliente `BankingApi`, contratos/decoders runtime,
  modelos com IDs/montantes como strings e normalização de falhas.
- `frontend/src/app/core/auth/`: sessão em memória, serviço de autenticação,
  interceptor Bearer/correlação e guards de entrada pública/privada.
- `frontend/src/app/core/money/`: validação/formatação decimal sem perda de precisão.
- `frontend/src/app/core/dates/`: tradução de dias UTC para filtros do extrato.
- `frontend/src/app/core/operations/`: intenção imutável com UUID e estado pendente.
- `frontend/src/app/core/navigation/`: guard de saída de operações em andamento/incertas.
- `frontend/src/app/core/state/`: estado de leitura cancelável com loading/erro/valor.
- `frontend/src/app/features/`: auth, layout, dashboard, accounts, operations,
  statement, notifications, profile e welcome (status da fundação em `/status`).
- `frontend/src/app/shared/`: seletor de contas, paginação, tabela de transações,
  alertas, validação de formulários, money pipe e ícones SVG locais.
- `frontend/src/app/app.routes.ts`: rotas lazy, títulos e guards.
- `frontend/e2e/` e `playwright.config.ts`: testes integrados em Chromium, sem traces/HAR/vídeo.
- `scripts/run-e2e.mjs`: provisionamento/cleanup de Compose exclusivo por execução.
- `.github/workflows/ci.yml`: checks backend/frontend e E2E dependente, sem deploy.
- `backend/.../infrastructure/config/DocumentationConfiguration.java`: Swagger local,
  com WebJar 5.36.0; Maven empacota o único `docs/openapi.yaml`.
- `frontend/src/styles.scss`: tokens visuais, estilos compartilhados e responsividade.
- `frontend/proxy.conf.json`: proxy Angular para desenvolvimento.
- `frontend/nginx.conf`: proxy e fallback SPA no container.
- `docker-compose.yml`: serviços, healthchecks, portas e volume PostgreSQL.
- `docs/openapi.yaml`: contrato apenas dos endpoints implementados.

## Fluxos implementados

```text
Navegador → Angular WelcomeComponent → HealthService
  → GET /actuator/health/readiness
  → proxy Angular (dev) ou Nginx (Docker)
  → SecurityFilterChain → Actuator
  → readinessState + DataSourceHealthIndicator → PostgreSQL
  → {"status":"UP"} ou HTTP 503 → feedback na interface
```

O cliente valida a resposta em runtime e aplica timeout de 5 segundos.
Não expõe detalhes técnicos de falha e cancela a assinatura ao destruir a página.
Esse fluxo operacional é acessível em `/status`; não é mais a página de entrada.

```text
LoginComponent → AuthService → BankingApi → POST /api/auth/login
  → Session (JWT/TTL em memória) → GET /api/users/me → perfil em memória
  → ShellComponent e páginas privadas
Página → BankingApi → authInterceptor (Bearer + X-Correlation-ID)
  → proxy same-origin → API Java → PostgreSQL
  → texto JSON → parsing lossless/decoder → estado da tela
```

As chamadas bancárias têm timeout de 20 segundos. `ReadState` cancela leituras
substituídas/destruídas e mantém estados explícitos de carregamento/erro/resultado.
O cliente envia `Accept-Language: pt-BR`; as APIs continuam oferecendo pt-BR/en.

```text
Formulário de operação → validação → intenção imutável + UUID → revisão
  → confirmação → POST /api/transactions com Idempotency-Key
  → recibo validado OU rejeição definitiva OU resultado incerto
Resultado incerto → mesma intenção/chave → replay no backend → mesmo recibo
```

Durante envio não há novo submit/navegação; resultado incerto não permite editar
o payload. O guard confirma a saída e `beforeunload` solicita aviso do navegador.
Chaves não são persistidas no navegador: sair/recarregar exige conferir o extrato
antes de criar uma nova intenção. Não há retry financeiro automático.

```text
Inicialização Spring → Hikari → Flyway → V1__create_banking_schema.sql
  → V2__create_banking_tables.sql → Hibernate com ddl-auto=validate → aplicação disponível
```

V3 é aplicada depois de V2 para numeração e idempotência.

```text
POST register → DTO/Bean Validation → RegisterUserUseCase → PasswordHasher/BCrypt
  → UserRepository/JPA → perfil sem credenciais
POST login → LoginUseCase → comparação BCrypt → TokenIssuer → JWT de 15 minutos
GET users/me → Resource Server → assinatura/claims → CurrentUserIdentity
  → GetCurrentUserUseCase → UserRepository → perfil do subject autenticado
```

```text
POST transactions → DTO/header validados → decorador @Transactional → TransactionFacade
  → identidade/usuário → lock e consulta de idempotência → replay ou execução nova
  → locks de contas por ID crescente → Chain → Factory → Strategy
  → saldos → journal → chave → registro do evento → COMMIT
  → Observer AFTER_COMMIT → nova transação de notificações → HTTP 201
```

Replay financeiro retorna antes da publicação do evento. Notificações não participam
da transação dos saldos. Falhas no lote são registradas sem payload/stack sensível e
não transformam um sucesso financeiro em erro. O Observer é síncrono e best-effort.

```text
GET extrato → DTOs de paginação/período/tipo → GetStatementUseCase
  → GetAccountUseCase (titularidade) → consulta Criteria paginada e ordenada
GET notificações → identidade → consulta por userId → localização de message na apresentação
PATCH leitura → identidade/titularidade → UPDATE atômico com COALESCE(read_at, ...) → DTO
```

## Banco

PostgreSQL 17.11. A primeira migração cria o schema `banking`.
O histórico do Flyway fica em `public.flyway_schema_history`.
O Hibernate utiliza `banking` como schema padrão, mas **não cria ou atualiza** DDL.
V2 cria `banking.users`, `banking.accounts`, `banking.transactions` e
`banking.notifications`, com FKs, unicidade, checks e índices. Não há seeds.
`open-in-view` permanece desativado.

V3 cria `account_number_seq` e `transaction_idempotency(user_id, request_key,
transaction_id)`. A chave é única por usuário e aponta para uma operação concluída.
Não há registros pendentes ou com transaction_id nulo, nem TTL nesta versão.

A etapa 5 não altera migrações: reutiliza índices e unicidade `(user_id, transaction_id)`
de notificações. Novas notificações armazenam uma chave i18n no campo `message`,
resolvida para texto no controller; textos legados continuam legíveis como fallback.
`INSERT ON CONFLICT DO NOTHING` evita duplicação/reset de leitura em reentrega.
Leitura usa `UPDATE ... RETURNING` com filtro de titular e COALESCE, preservando o
primeiro readAt sob concorrência; o horário não é fornecido pelo cliente.

Montantes usam `NUMERIC` com checks explícitos de escala e intervalo, em vez de
`NUMERIC(19,2)`, para impedir que o PostgreSQL arredonde silenciosamente um valor
inválido antes da validação. O domínio aceita no máximo duas casas, normaliza para
duas e limita o montante a `99999999999999999.99`. Detalhes em
`docs/dominio-e-persistencia.md`.

`AccountEntity` usa `@Version`; seu valor acompanha o modelo puro `Account`.
`findByIdForUpdate` exige transação externa via `Propagation.MANDATORY`, evitando
retornar uma conta com um lock que já foi liberado. A facade adquire as contas por
ID crescente. Idempotência usa advisory lock transacional antes dos locks de contas,
também quando o registro ainda não existe; o lookup usa a chave completa.

Não editar migrações já aplicadas: adicionar uma nova versão. O banco da aplicação
é persistente em Compose; os bancos dos testes são descartáveis.

## Endpoints efetivos

| Método | Rota | Comportamento |
|---|---|---|
| GET | `/actuator/health/liveness` | Público; não depende do PostgreSQL |
| GET | `/actuator/health/readiness` | Público; depende de aplicação e PostgreSQL |
| POST | `/api/auth/register` | Público; cadastro de cliente, HTTP 201 |
| POST | `/api/auth/login` | Público; autenticação, JWT e TTL em segundos |
| GET | `/api/users/me` | Bearer validado; perfil próprio sem hash/senha |
| POST | `/api/accounts` | Conta própria com saldo zero e número gerado |
| GET | `/api/accounts` | Contas próprias paginadas, por ID decrescente |
| GET | `/api/accounts/{id}` | Consulta de saldo somente pelo titular |
| POST | `/api/transactions` | Operação simulada; Idempotency-Key obrigatório |
| GET | `/api/accounts/{id}/transactions` | Extrato próprio; from inclusivo/to exclusivo, tipo e paginação |
| GET | `/api/notifications` | Notificações próprias paginadas e mensagens localizadas |
| PATCH | `/api/notifications/{id}/read` | Leitura própria, natural/idempotente; body `{}` |

As respostas são as nativas do Actuator, sem componentes/detalhes internos.
Indisponibilidade retorna 503; os testes verificam o corpo estrito do contrato.
As sondas não exigem token; um Bearer inválido explicitamente enviado é rejeitado.
Os dez endpoints funcionais previstos estão implementados. O contrato OpenAPI
inclui extrato/notificações; Swagger UI está disponível em `/docs/` desde a etapa 7.
Somente GET da documentação é público, sem liberar as APIs bancárias.

## Segurança atual e futura

- Cadastro/login e GET das sondas são públicos; os demais endpoints funcionais exigem
  autenticação, com autorização por recurso nos casos de uso. Rotas desconhecidas são negadas.
- HTTP Basic, form login, logout e cache de requisições desativados.
- Sem usuário/senha de segurança gerados automaticamente no runtime.
- Sessão stateless; nenhum cookie de autenticação é aceito.
- CSRF desativado por não haver autenticação por cookie ou credencial gerenciada
  pelo navegador; revisar obrigatoriamente se o transporte de credenciais mudar.
- CORS permite uma origem explícita e não permite credenciais de navegador.
- Credenciais de banco são externas; `.env` e chaves são ignorados pelo Git.
- `logServerErrorDetail=false` no driver PostgreSQL remove detalhes de erros que
  poderiam incluir e-mail, hash ou a linha rejeitada; há teste de regressão.
- Portas do Compose expostas somente em `127.0.0.1`; aplicações non-root.
- Logs JSON em inglês pelo suporte nativo do Spring Boot. `CorrelationIdFilter`
  valida/gera um UUID, propaga `X-Correlation-ID` e preenche o MDC durante o request,
  inclusive em erros de segurança; não cria metadata manual no corpo da resposta.
  Tracing distribuído e métricas adicionais permanecem para a evolução de observabilidade.

BCrypt tem custo 12 e salt aleatório. JWT HS256 dura 900 segundos, exige chave
externa em Base64, issuer `finora`, audience `finora-web`, subject positivo,
iat/exp coerentes e assinatura/expiração válidas. Não aceita token em cookie/query.
Erros usam `code/message` e `details` obrigatórios em 400, em pt-BR/en. O catálogo,
enum, traduções e schemas dos DTOs têm testes de consistência.

O perfil resolve sua identidade exclusivamente do JWT, não de parâmetros do cliente.
A mesma porta determina o titular em criação, consulta/listagem e operações de conta.
Depósito exige destino próprio; saque/transferência exigem origem própria. Transferir
para outro cliente é permitido, sem expor saldo ou dados do titular de destino.
O Angular mantém token/perfil somente em memória. Timer, verificação ao recuperar
foco e interceptor tratam expiração; 401 privado limpa a sessão e volta ao login.
Respostas de uma sessão anterior não atualizam a sessão atual. Reload exige novo
login; localStorage, sessionStorage e cookies não armazenam autenticação.
Guards protegem navegação por UX, sem substituir autorização no backend.

O rate limiter tem memória limitada, janela de 15 minutos e 10 requisições por
rota/cliente. Não confia em X-Forwarded-For e não é distribuído. Com
`PROXY_SHARED_SECRET`, aceita o IP sobrescrito pelo Nginx autenticado; sem chave
mantém o fallback por endereço de conexão. Limites e riscos estão em
`docs/autenticacao.md`.

## SOLID, Clean Code e patterns

Separar regras de domínio de HTTP/JPA, injetar dependências por construtor e definir
interfaces pequenas nos consumidores. Não criar repositório genérico, herança de
serviços ou abstrações sem uso concreto.

Strategy, Factory, Chain of Responsibility, Facade e Observer estão implementados.
Motivação/trade-offs em `docs/nucleo-bancario.md` e `docs/extrato-e-notificacoes.md`.

Transações ficam no decorador de infraestrutura. Transferências persistem ambos os
saldos, histórico e chave na mesma transação, com testes de rollback/concorrência.
Eventos são publicados pela porta somente em transação ativa; o listener processa
apenas após commit. A persistência do lote usa um decorador `REQUIRES_NEW` e consumer
idempotente. Não há Kafka, outbox, retry automático ou garantia de entrega externa.

## Testes

- `SecurityConfigurationTest`: acesso negado, ausência de sessão e CORS.
- `OperationalHealthTest`: Actuator real com indicador de banco substituído por
  stub; verifica UP, DOWN/503 e independência do liveness. Não comprova conexão real.
- `FoundationIT`: PostgreSQL real com Testcontainers, migração e sondas.
- Testes puros de domínio: valores monetários, contas, usuário, transação e notificação.
- `DependencyRulesTest`: ArchUnit proíbe dependências externas no domínio e
  dependências de infraestrutura/JPA/Spring na aplicação.
- `PersistenceIT`: round-trip das quatro portas, constraints reais, versão obsoleta,
  lock obrigatório, rollback e dois saques concorrentes na mesma conta.
- `AuthenticationUseCasesTest`: lógica de aplicação com doubles somente nas portas.
- `JwtConfigurationTest`: BCrypt, algoritmo fixo, chave e claims obrigatórios.
- `AuthenticationIT`: cadastro/login/perfil com PostgreSQL, inclusive corrida de e-mail,
  tokens inválidos/expirados, i18n e rate limit na cadeia real.
- `ApiContractTest`: catálogo/enum/status/traduções e propriedades dos DTOs/OpenAPI.
- `ApiErrorsTest`: 406, dependência indisponível/503 e erro inesperado/500 sem detalhes sensíveis.
- `TransactionPatternsTest` e `TransactionFacadeTest`: algoritmos, cadeia fail-fast,
  seleção e orquestração/ordem de locks, com doubles apenas nas portas externas.
- `AccountUseCasesTest`: titular do servidor, paginação e acesso a conta própria.
- `BankingIT`: APIs reais com JWT/PostgreSQL, idempotência concorrente, rollback,
  saques simultâneos, transferências opostas e upgrade V2 → V3 preservando dados.
- `StatementNotificationUseCasesTest`: filtros, autorização, destinatários únicos,
  criação/leitura e clocks injetados, sem framework nos casos de uso.
- `StatementNotificationsIT`: extrato real, datas com fuso/fronteiras/tipo, paginação,
  notificação pós-commit/rollback, falha do lote, deduplicação e leitura concorrente.
- Frontend: sete arquivos de testes com 54 casos sobre health, estados/retry,
  precisão decimal e IDs, parsing/serialização da API, sessão/interceptor/guards,
  confirmação, bloqueio de duplo envio e retry da mesma intenção financeira.

`verify` padrão executa `*Test`; `-P integration verify` acrescenta `*IT` com Failsafe.
A ausência de Docker produz erro na suíte de integração, nunca sucesso artificial.
Comandos de execução e variáveis estão em `guia-do-projeto.md`.

### Validação da interface — etapa 6

Execução local de 27/11/2026, com Angular servido pelo Nginx e backend/PostgreSQL
reais em Compose isolado (`finora-ui-validation`), portas 14200/18080/15432.
O ambiente de validação não utiliza dados ou credenciais reais.
Após os testes, o navegador e esse projeto Compose foram encerrados; somente seu
volume descartável foi removido. O script e as capturas temporárias foram preservados.

| Verificação | Resultado observado |
|---|---|
| `npm test` | 49 testes, seis arquivos, zero falhas |
| `npm run build` | Aprovado; inicial 319,04 kB bruto / 86,53 kB de transferência estimada |
| `npm run typecheck` | Aprovado |
| `npm audit` | Nenhuma vulnerabilidade conhecida reportada nessa execução |
| Docker frontend | Rebuild e healthcheck aprovados |
| Cadastro/login e acesso privado sem sessão | Aprovados em navegador real |
| Criação/detalhe de conta, depósito, saque e transferência entre clientes | Aprovados; 100 − 30 − 20 = 50 na origem e 20 no destino |
| Resposta financeira perdida | POST confirmado pelo servidor e resposta abortada no navegador; retry com chave/body idênticos, um único depósito no extrato |
| Precisão acima de Number.MAX_SAFE_INTEGER | `9007199254740993.01` exato na revisão, wire, resposta real e recibo |
| Extrato filtrado e leitura de notificação | Filtro TRANSFER confirmado na requisição/resultado; readAt preenchido e contador de não lidas atualizado |
| Sessão | 401 simulado limpa memória; novo login seguido de reload exige login; storage/cookies vazios |
| Responsividade | Login, cadastro, dashboard, contas, detalhes, operações, extrato, notificações e perfil sem overflow de página em 390/768/1440 px |
| Tabela mobile | Rolagem interna preservada, inclusive após deslizar até a coluna de valores |
| Semântica básica | Um h1 e campos/botões nomeados nas telas principais; cadastro com labels e lang pt-BR; Tab de nome para e-mail e senha |
| Exceções JavaScript não tratadas | Zero no smoke E2E completo |

O E2E foi executado com Playwright CLI, não com mocks das operações bancárias.
Somente a perda da resposta já confirmada e o 401 de expiração foram induzidos.
Essas falhas intencionais geram registros de rede/console esperados; não significam
que todo o console esteve vazio. Capturas de dashboard desktop/mobile, extrato e
login mobile também foram abertas para inspeção visual.

Artefatos locais temporários: `%TEMP%/opencode/finora-ui-validation.js` e PNGs
`finora-<tela>-390.png`, `finora-<tela>-768.png`, `finora-<tela>-1440.png`
(sem capturas de detalhes de conta). Não são arquivos versionados nem uma suíte de CI.
A etapa 7 deve consolidar a suíte E2E e evidências reproduzíveis dentro do repositório.
**Atualização da etapa 7:** essa consolidação foi concluída em `frontend/e2e/`,
`scripts/run-e2e.mjs` e `docs/evidencias/`. O bloco acima registra a execução histórica
da etapa 6; resultados atuais ficam em `docs/entrega-final.md`.

Correções verificadas no navegador: Nginx preserva a porta do Host com `$http_host`
para não quebrar a verificação same-origin; `.table-scroll` é posicionada para conter
os textos `.sr-only`, eliminando overflow sem escondê-los da árvore de acessibilidade.
O smoke aguarda os dados iniciais do extrato antes de selecionar/aplicar o filtro.

Limites: smoke local em Chromium, não teste em dispositivos físicos ou matriz
cross-browser. Labels/teclado/semântica e inspeção visual não equivalem a auditoria
WCAG completa; não foi realizada validação com leitor de tela real ou teste de carga.
O backend não foi alterado nesta correção visual; seu resultado anterior de 205
testes (116 sem PostgreSQL e 89 de integração) permanece registrado na etapa 5,
sem apresentar esse resultado como uma nova execução nesta etapa de fechamento.

## Decisões importantes

- Spring Boot 3.5 e Java 21: linha compatível com o ecossistema Spring/JPA previsto.
- Angular 22.3 e TypeScript 6.0: versões estáveis compatíveis com Node 24.18 do
  ambiente; substituem a seleção inicial 21 para eliminar alertas conhecidos no CLI.
- Testcontainers em vez de H2: preservar o comportamento real do PostgreSQL.
- Modelos imutáveis: operações retornam uma nova conta; falhas não alteram o valor anterior.
- Histórico append-only pela porta: `append` recusa transação já identificada;
  não há update/delete de transações no contrato de aplicação.
- Contas, extrato e notificações usam paginação limitada (page 0..10000, size 1..100).
  Consultas Criteria incluem apenas filtros presentes; não expor coleções ilimitadas.
- Proxy same-origin em desenvolvimento e Docker: URLs relativas, sem endereço de
  container ou segredo incluído no bundle do navegador.
- Precisão no navegador: IDs e montantes são strings no modelo; centavos usam BigInt
  e HTTP usa `responseType: 'text'` com `lossless-json`. O wire mantém números JSON,
  conforme OpenAPI. Não converter montantes/IDs para Number ou usar toFixed para calculá-los.
- Formulários reativos, signals e OnPush; sessão compartilhada mínima e dados locais
  por tela, sem store global ou persistência de credenciais.
- Datas do extrato são UTC: o último dia inclusivo vira o início exclusivo do dia
  seguinte. Não interpretar esses campos no fuso local do navegador.
- Dockerfiles multi-stage: dependências/ferramentas de build fora do runtime.
- O contexto Docker do backend é a raiz, para executar testes que leem os contratos
  em `docs/`; a `.dockerignore` raiz exclui secrets, frontend e artefatos. O frontend
  mantém contexto próprio. Build manual: `docker build -f backend/Dockerfile .`.
- CI versionado em GitHub Actions: backend e frontend paralelos, E2E dependente,
  permissões mínimas, Actions por SHA e artifacts restritos. Validação local por
  actionlint não equivale a execução remota; sem commit/push automáticos.
- Swagger estático com assets locais: usar o YAML versionado, não gerar um contrato
  paralelo. Maven copia apenas `openapi.yaml` de `../docs` e há teste byte a byte.
  URL de servidor relativa preserva mesma origem/portas alternativas. Sem persistência
  de Bearer, validator externo ou override de configuração pela query.

## Entrega final — etapa 7

Ver `docs/entrega-final.md` para comandos, resultados, isolamento e limitações.
Total validado localmente: 207 testes Java (118 + 89), 49 frontend e 4 E2E.
**Atualização após o review:** 213 testes Java (124 + 89), 54 frontend e 6 E2E.
O estado anterior acima é histórico. Navegação reativa, guard em mudança de query,
proxy autenticado, patches e scans foram validados; ver `docs/seguranca-e-scans.md`.
OpenAPI documental 0.7.0, sem novas APIs/códigos de erro/migrações financeiras.
Os novos testes verificam que liberar Swagger não abre rotas privadas, e que o YAML
empacotado é idêntico à fonte. O E2E também testa Try it out/mesma origem e ausência
de persistência de autorização no Swagger. A tabela de respostas expandida tem
rolagem interna em telas estreitas.

No E2E, trace/HAR/vídeo estão desativados para não capturar senhas/Bearer. O workflow
publica somente PNGs e JUnit por sete dias. O runner ignora `.env`, usa recursos
aleatórios e tenta cleanup em `finally`; um kill forçado pode impedir a finalização.
Não reutilizar esse comando para testar contra produção ou banco persistente de usuário.

## Cuidados adicionados após o review

- Em contas/detalhes, operações e extrato, observar `paramMap`/`queryParamMap`; não
  capturar apenas snapshot. A rota de operações reavalia guards em mudanças de query
  para não descartar chave/payload durante envio ou resultado incerto.
- Templates extensos são externos e os HTMLs passam por `npm run format:check`.
- `PROXY_SHARED_SECRET` é exclusiva entre processos Nginx/backend, nunca bundle ou
  log. Sem ela a quota compartilhada por conexão é um fallback deliberado.
- `scripts/security-scan.mjs` usa Trivy fixado por digest, inventário não vazio,
  relatórios JSON e erro em qualquer falha/achado HIGH/CRITICAL não aprovado.
- Não ampliar nem renovar automaticamente `security/trivy-ignore.yaml`. As duas
  exceções exatas expiram em 27/12/2026; ArchUnit proíbe as funcionalidades afetadas.
- Jackson 2.21.7, Tomcat 10.1.59 e pgjdbc 42.7.12 sobre Boot 3.5.16; runtime frontend
  Nginx 1.30.8-r0, sem módulos dinâmicos desnecessários e mantendo USER 101.

## Guia para agentes

1. Ler as duas especificações e a matriz de escopo antes de mudar comportamento.
2. Manter domínio e aplicação sem anotações Spring/JPA.
3. Definir contrato OpenAPI antes de implementar cada API bancária.
4. Não liberar rotas privadas sem autenticação e titularidade no servidor.
5. Valores com `BigDecimal`/`NUMERIC`, duas casas, sem arredondamento silencioso.
6. Não tratar testes com stub como evidência de persistência real.
7. Não alterar os documentos de origem, apagar volumes ou criar commits sem pedido.
8. Atualizar esta documentação quando mudar estrutura, fluxo ou configuração.
9. Consultar `docs/error-catalog.yaml` antes de adicionar códigos; não ecoar valores
   rejeitados, senhas, tokens, SQL ou mensagens de exceção nas respostas/logs.
10. Preservar o transporte lossless e o retry financeiro com intenção/chave imutáveis;
    não persistir token ou chave em storage para contornar o reload.
