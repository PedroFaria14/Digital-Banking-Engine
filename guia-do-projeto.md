# Guia do projeto — Finora

## Objetivo e estágio

Simular operações bancárias para o desafio de Design Patterns da DIO.
Os incrementos 1 a 6 implementam o backend e as telas Angular integradas:
autenticação, contas, saldo, operações, extrato, notificações simuladas e perfil.
O incremento 7 acrescenta Swagger, CI e testes E2E/evidências reproduzíveis.
As sete etapas técnicas estão concluídas localmente; publicação e validação do CI
no GitHub dependem de commit/push autorizados.

## Pré-requisitos

- Docker Desktop/Engine com suporte a containers Linux e Docker Compose.
- Para executar sem containers de aplicação: Java 21 e Node.js 24.15 ou superior
  da linha 24 (também são aceitas as versões descritas em `frontend/package.json`).
- Não é necessário instalar Maven globalmente: use o Wrapper de `backend/`.
- Internet no primeiro build para baixar dependências e imagens.

## Opção 1 — ambiente completo em Docker

Na raiz do repositório:

1. Copie `.env.example` para `.env` usando seu editor ou gerenciador de arquivos.
2. Troque a senha de exemplo. O arquivo `.env` é ignorado pelo Git.
3. Gere a chave descrita abaixo e preencha `JWT_SECRET` no `.env`.
4. Execute `docker compose up --build --wait`.
5. Acesse <http://localhost:4200>.

A entrada sem sessão abre o login. A página pública `/status` verifica
`/actuator/health/readiness` por um proxy no mesmo host. Esse status confirma backend
e PostgreSQL, não a execução de uma operação bancária.

### Primeiro uso pela interface

- Em **Criar meu acesso**, informe nome, e-mail, senha e confirmação. A senha exige
  pelo menos 12 caracteres e no máximo 72 bytes UTF-8; não é truncada.
- Faça login e abra **Minhas contas → Nova conta → Confirmar criação**. Não há seeds;
  cada confirmação cria outra conta própria com saldo zero.
- Em **Operações**, selecione conta, tipo e valor. Use `100,00` ou `100.00`, sem
  separadores de milhar. Revise os dados e confirme para obter o comprovante.
- Transferência exige o **ID** da conta de destino. Para simular outro cliente,
  cadastre-o em outro perfil/contexto de navegador e crie sua conta.
- O dashboard mostra o saldo da conta selecionada, não a soma de todas as contas.
  O botão de ocultar saldo apenas altera sua exibição.
- No **Extrato**, selecione a conta e confirme os filtros. As datas são UTC e o
  último dia informado é incluído. **Limpar** remove os filtros.
- Em **Notificações**, marque mensagens como lidas; **Meu perfil** apresenta somente
  os dados próprios, sem senha ou token.

### Sessão e resposta financeira incerta

O acesso dura até 15 minutos. Token e perfil ficam somente em memória, nunca em
localStorage, sessionStorage ou cookies. Reload, saída ou expiração exigem novo login.
Sair limpa o navegador, mas não revoga individualmente um JWT já emitido.

Se a rede falhar após a confirmação, a operação pode ter sido concluída no servidor.
A tela bloqueia edição e permite **Tentar com a mesma chave**, enviando exatamente
a mesma intenção. Não inicie outra operação para resolver uma resposta perdida.
Sair/recarregar perde a chave em memória; confira o extrato antes de reenviar com
uma chave nova. A criação de conta não tem essa garantia de idempotência.

### Gerar JWT_SECRET

Em PowerShell 5.1, execute localmente:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
[Convert]::ToBase64String($bytes)
```

Grave a saída de uma única linha em `JWT_SECRET` no `.env`. Não envie essa chave,
não a coloque no frontend e não a versione. Em sistemas com OpenSSL, a alternativa
é `openssl rand -base64 32`. Não use uma senha humana como chave.

A mesma chave deve permanecer configurada entre reinicializações se desejar manter
tokens válidos até sua expiração. Alterá-la invalida todos os tokens anteriores.

### Comandos úteis

```shell
docker compose ps
docker compose logs -f backend
docker compose stop
docker compose start
docker compose down
```

`down` preserva o volume `postgres_data`. Não use `down -v` em ambientes com dados
que deseja manter. Não altere a senha de um volume já inicializado sem atualizar
também a credencial no PostgreSQL.

## Opção 2 — desenvolvimento com recarga automática

Suba apenas o banco após preparar `.env`:

```shell
docker compose up -d postgres
```

Em um terminal PowerShell aberto em `backend/`, informe a mesma senha do `.env`:

```powershell
$env:DB_PASSWORD = '<sua-senha-local>'
$env:JWT_SECRET = '<chave-base64-do-seu-.env>'
.\mvnw.cmd spring-boot:run
```

Em outro terminal, em `frontend/`:

```shell
npm ci
npm start
```

A interface usa `http://127.0.0.1:4200` e um proxy de desenvolvimento para o backend
em `http://localhost:8080`. Não execute o frontend em Docker e o servidor Angular
na mesma porta simultaneamente.

**Importante:** o Spring Boot não carrega o `.env` do Compose automaticamente.
Configure as variáveis do backend no processo ou pela sua IDE. Em Linux/macOS,
use `export DB_PASSWORD=...`, `export JWT_SECRET=...` e `sh mvnw spring-boot:run`.

## Variáveis de ambiente

| Variável | Consumidor | Padrão/finalidade |
|---|---|---|
| `POSTGRES_DB` | Compose | `finora` |
| `POSTGRES_USER` | Compose | `finora` |
| `POSTGRES_PASSWORD` | Compose | Obrigatória; senha local do banco |
| `POSTGRES_PORT` | Compose | `5432`, porta local do banco |
| `BACKEND_PORT` | Compose | `8080`, porta local do backend |
| `FRONTEND_PORT` | Compose | `4200`, porta local da interface |
| `DB_URL` | Backend fora do Compose | `jdbc:postgresql://localhost:5432/finora` |
| `DB_USERNAME` | Backend fora do Compose | `finora` |
| `DB_PASSWORD` | Backend | Obrigatória; nunca gravar no código |
| `JWT_SECRET` | Backend/Compose | Obrigatória; Base64 de pelo menos 32 bytes aleatórios |
| `PROXY_SHARED_SECRET` | Nginx/backend em Compose | Opcional; chave independente para quota por IP do proxy autenticado; vazia mantém o fallback por conexão |
| `SERVER_PORT` | Backend fora do Compose | `8080` |
| `FRONTEND_ORIGIN` | Backend | Origem CORS permitida; `http://localhost:4200` |

No Compose, `DB_URL`, `DB_USERNAME` e `DB_PASSWORD` são preenchidas a partir das
variáveis do PostgreSQL. Se mudar portas no desenvolvimento local, ajuste também
o proxy Angular e/ou a configuração CORS conforme necessário.

O Compose valida todas as variáveis obrigatórias ao carregar o arquivo, inclusive
quando o comando seleciona apenas `postgres`. Prepare o `.env` completo antes de usá-lo.

## Validação

- `backend/`: `.\mvnw.cmd verify` executa os testes sem banco real.
- `backend/`: `.\mvnw.cmd -P integration verify` inclui PostgreSQL real com
  Testcontainers, migrações Flyway, adaptadores JPA, constraints, rollback,
  concorrência e sondas HTTP via MockMvc.
- `frontend/`: `npm test`, `npm run typecheck` e `npm run build`.
- `frontend/`: `npm audit` verifica vulnerabilidades conhecidas das dependências.

Em 27/11/2026, os 49 testes frontend, build, typecheck e audit passaram. O smoke E2E
em navegador real validou os fluxos integrados e as larguras 390/768/1440 px.
Essa execução local não equivale a uma suíte E2E de CI nem a uma auditoria WCAG completa.
Resultados detalhados e localização dos artefatos temporários em `documentacao-opencode.md`.

### Validação final e E2E reproduzível

Em `frontend/`, após `npm ci`, execute:

```shell
npm run typecheck:e2e
npm run contract:lint
npm run e2e:install
npm run e2e
```

O último comando constrói as imagens e sobe Compose isolado com portas/credenciais
efêmeras; não exige `.env`. Ao terminar remove somente seus containers, rede, volume
e imagens locais. Precisa de Docker ativo. Em Linux, instale dependências do navegador
com `npm run e2e:install -- --with-deps`.
Relatório JUnit e PNGs ficam em `frontend/test-results/`. Use
`npm run e2e -- --evidence` apenas para atualizar as capturas de `docs/evidencias/`.

Resultado após o review: 213 testes backend, 54 frontend e 6 E2E aprovados; builds/typechecks,
contrato e actionlint aprovados. Detalhes/limitações em `docs/entrega-final.md`.

### Consultar Swagger

Com o ambiente normal ativo, abra <http://localhost:4200/docs/>. A documentação
também existe em <http://localhost:8080/docs/> e usa a mesma origem para os requests.
No desenvolvimento Angular, `/docs/` passa pelo proxy.

Para rotas privadas use **Authorize** com um JWT emitido pelo login, sem o prefixo
Bearer no campo. A autorização não persiste após reload. Nunca use ou compartilhe
credenciais reais. Para valores muito grandes, use Finora ou cliente lossless;
o editor Swagger genérico não garante a mesma precisão decimal da aplicação.

Exemplos de requests com placeholders: `docs/exemplos-api.http`.

Os testes de integração **falham** quando não há Docker. Eles não são silenciosamente
ignorados e não substituem PostgreSQL por H2.
Os testes geram sua própria chave aleatória somente no contexto de teste;
não exigem exportar credenciais de produção. Execute Maven a partir de `backend/`.

## Solução de problemas

- **Cannot connect to Docker / pipe inexistente:** inicie o Docker Desktop e espere
  o Engine ficar pronto antes de executar testes ou Compose.
- **Porta ocupada:** pare o serviço conflitante ou ajuste as portas no `.env`.
- **Senha não definida:** confira `.env` para Compose e `DB_PASSWORD` para execução
  Java direta; são mecanismos diferentes.
- **Interface sem conexão:** confira o readiness, os logs do backend e se o banco
  está saudável. Uma falha não é convertida em status disponível.
- **Erro JWT_SECRET ausente/inválido:** gere uma chave Base64 de pelo menos 32 bytes
  aleatórios. Em execução Java direta, exporte-a no processo/IDE.
- **401 em `/api/users/me`:** forneça Bearer válido; tokens expiram em 15 minutos.
- **401 em contas/operações:** forneça Bearer válido. **403:** a conta consultada,
  debitada ou usada para depósito não pertence ao usuário autenticado.
- **400 em operações:** confira os campos, o valor e o header `Idempotency-Key` em UUID.
- **409 em operações:** confira o código do erro; saldo/estado da conta e chave
  incompatível não devem ser corrigidos por retry cego. Em conflito transitório,
  repita a mesma operação com a mesma chave.
- **429 em cadastro/login:** respeite `Retry-After`. No Compose, o backend vê o Nginx
  como endereço de conexão quando `PROXY_SHARED_SECRET` não está configurado.
  Configure uma chave aleatória independente de 32+ bytes nos dois serviços pelo
  Compose para aceitar o IP sobrescrito pelo proxy autenticado. Não confie em X-Forwarded-For.
- **Retorno ao login após recarregar:** comportamento esperado da sessão em memória,
  não perda de cadastro ou das contas persistidas.
- **Resposta financeira não confirmada:** mantenha a mesma intenção/chave e use o
  retry da tela. Se já saiu, consulte o extrato antes de criar outra operação.
- **Tabela no celular:** deslize horizontalmente dentro da tabela para consultar
  as demais colunas; o restante da página não deve rolar horizontalmente.

## Limitações

As correções de navegação, formatação (`npm run format:check`), scans (`node
scripts/security-scan.mjs all` na raiz), patches e as duas exceções Spring aprovadas
até **27/12/2026** estão documentados em `docs/seguranca-e-scans.md`.

Sem Pix, dinheiro real, integrações regulatórias, antifraude de produção ou app
nativo. Sem refresh token, revogação individual, MFA ou rate limit distribuído.
Não há garantia de adequação para produção. Detalhes em `docs/autenticacao.md`.

## Banco e migrações

O Flyway aplica V1 (schema) e V2 (tabelas `users`, `accounts`, `transactions` e
`notifications`) e V3 (sequência de números e tabela de idempotência) automaticamente.
Não são criados usuários ou saldos de exemplo.
Ao atualizar a partir da fundação, preserve o volume existente: não é necessário
apagá-lo para aplicar V2. As migrações já versionadas não devem ser editadas.

V3 também preserva contas/números existentes e inicia a sequência acima dos números
de 12 dígitos já usados. Não apague o volume para atualizar. Números podem ter lacunas.

## Executar uma operação

Após cadastro/login pela API, crie uma conta com body `{}` em `POST /api/accounts`.
Exemplo de depósito, substituindo o ID pela conta própria retornada:

```http
POST /api/transactions
Authorization: Bearer <token>
Idempotency-Key: <um-novo-UUID>
Content-Type: application/json

{"type":"DEPOSIT","destinationAccountId":1,"amount":50.00}
```

Para saque use `WITHDRAWAL` e `sourceAccountId`; para transferência, `TRANSFER` e
ambas as contas, distintas. O destino pode ser de outro cliente; a origem deve ser
própria. Valores são números JSON decimais, não strings. Não arredonde valores com
mais de duas casas: eles são rejeitados.

Se a resposta se perder, reenvie o mesmo payload e UUID. Gerar outro UUID nesse caso
pode duplicar a intenção. `POST /api/accounts` não é idempotente: cada chamada cria
outra conta. Exemplos e limitações em `docs/nucleo-bancario.md`.

## Extrato e notificações

Consulte `GET /api/accounts/{id}/transactions?page=0&size=20&type=TRANSFER` com
Bearer válido. `from` é inclusivo e `to` exclusivo, em data/hora com fuso; use os
instantes exatos em microssegundos e envie o início antes do fim. Ambos os filtros
são opcionais. Datas/IDs/tipos inválidos retornam 400 sem ecoar os valores enviados.

`GET /api/notifications` retorna somente notificações próprias paginadas. Use
`Accept-Language: pt-BR` ou `en` para as mensagens. Marque uma como lida com
`PATCH /api/notifications/{id}/read`, body `{}` e Content-Type application/json.
Repetir preserva o primeiro readAt; não envie horário ou identidade no body.

Falha no Observer não desfaz dinheiro já confirmado, e replay financeiro não serve
de retry de notificação. Detalhes e garantias em `docs/extrato-e-notificacoes.md`.
