# Etapa 4 — núcleo bancário e Design Patterns

## Escopo entregue

Implementação das operações educacionais descritas nos dois documentos de origem,
preservando Clean Architecture, SOLID, Clean Code e contratos REST. Não há dinheiro
real, Pix ou integração bancária externa. Interface completa, extrato e notificações
ainda não fazem parte deste incremento.

## Endpoints

| Método e rota | Entrada e resultado |
|---|---|
| `POST /api/accounts` | Bearer e `{}`; HTTP 201, conta própria ativa e saldo zero; Location para consulta |
| `GET /api/accounts` | Bearer, page 0..10000 e size 1..100; contas próprias por ID decrescente |
| `GET /api/accounts/{id}` | Bearer; conta própria e saldo; 403 para terceiro, 404 para inexistente |
| `POST /api/transactions` | Bearer, JSON e Idempotency-Key em UUID; operação concluída, HTTP 201 |

A identidade vem exclusivamente do JWT validado. Titular, número, saldo inicial,
status e versão não são campos aceitos no cadastro de conta. A resposta de conta
não expõe userId/versão. `POST /api/accounts` cria outra conta a cada chamada e não
deve receber retry automático como se fosse idempotente.

Contas têm números gerados por sequência PostgreSQL, com 12 dígitos para novos
cadastros. Não dependem de aleatoriedade ou contador em memória. Lacunas são normais.
Números anteriores válidos são preservados; numeração não é mecanismo de autorização.

## Contrato das operações

```json
{"type":"DEPOSIT","destinationAccountId":1,"amount":50.00}
```

```json
{"type":"WITHDRAWAL","sourceAccountId":1,"amount":30.00}
```

```json
{"type":"TRANSFER","sourceAccountId":1,"destinationAccountId":2,"amount":50.00}
```

- Depósito: destino próprio; não exige saldo anterior.
- Saque: origem própria e saldo suficiente.
- Transferência: origem própria, destino distinto; pode receber em conta de outro
  cliente, sem revelar saldo/nome/titularidade desse destino na resposta.
- Toda conta envolvida deve existir e estar ativa.
- Valor positivo, no máximo 17 dígitos inteiros e duas casas; zeros finais excedentes
  também são rejeitados (`1.000` não é arredondado).
- Valores são números JSON recebidos diretamente como BigDecimal, não strings.
  IDs fracionários, coerção de strings numéricas e enums numéricos são rejeitados.
- Clientes devem usar aritmética decimal adequada, não cálculos financeiros em float.

O contrato completo e os erros estão em `openapi.yaml` e `error-catalog.yaml`.
400 inclui details por campo; conta inativa/saldo insuficiente/limite de saldo e
conflitos usam 409. Erros e validações são localizados em pt-BR/en. Nenhuma rejeição
altera saldo ou cria histórico de operação concluída.

## Por que estes patterns

| Pattern | Problema real | Implementação e trade-off |
|---|---|---|
| Strategy | Três algoritmos alteram contas diferentes e têm regras de débito/crédito distintas | DepositStrategy, WithdrawalStrategy e TransferStrategy produzem planos imutáveis; evita um serviço com um switch crescente, ao custo de três classes pequenas |
| Factory | Seleção da implementação e garantia de configuração completa | TransactionStrategyFactory seleciona instâncias stateless por tipo; recusa duplicatas/ausências no startup; é Simple Factory, não Abstract Factory artificial |
| Chain of Responsibility | Validações reutilizáveis precisam de ordem e interrupção na primeira rejeição | Valor → existência → titularidade → situação → saldo/limite; nós imutáveis e thread-safe, sem decisões de negócio nos controllers |
| Facade | Uma operação coordena identidade, locks, regras, algoritmo e várias persistências | TransactionFacade expõe uma chamada e coordena as portas; não se torna dependente de HTTP/JPA/Spring |

Alternativa mais simples considerada: um único serviço com condicionais para os
três tipos. Os patterns foram escolhidos por serem exigidos pelo desafio e por
separarem variações reais, permitindo testes isolados; não foram espalhados pelo CRUD
de contas ou autenticação sem necessidade.

Na entrega da etapa 4, Observer não foi simulado com classes vazias. Sua implementação
foi concluída na etapa 5; ver `extrato-e-notificacoes.md` para o comportamento atual.

## Atomicidade e concorrência

```text
HTTP → DTO/header → ProcessTransactionUseCase
  → TransactionalTransactionFacade (@Transactional READ_COMMITTED, 10s)
  → TransactionFacade
  → usuário autenticado existente
  → lock por usuário/chave e consulta de resultado anterior
  → contas bloqueadas em ordem de ID crescente
  → cadeia de validação → factory → strategy → plano imutável
  → saldos → histórico → chave de idempotência → commit
  → HTTP 201
```

O decorador mantém Spring fora da aplicação/domínio. Repositórios participam da mesma
transação. `@Version` permanece como proteção adicional contra atualização obsoleta.
Transfers nos dois sentidos adquirem as mesmas contas na mesma ordem, evitando o
ciclo clássico de deadlock. Locks têm timeout PostgreSQL de 5 segundos; conflitos
transitórios/timeout são mapeados para TRANSACTION_CONFLICT/409, sem esconder falhas
inesperadas como erro de entrada.

Não há chamada de rede externa durante a movimentação. Saldo de origem/destino,
histórico e chave confirmam ou desfazem juntos. A resposta só é entregue após o
decorador concluir o commit. O recibo não contém saldos de terceiros.

## Idempotência

`Idempotency-Key` é obrigatório, em UUID canônico. O escopo é `(usuário, chave)`
exclusivamente para o endpoint de operações. A tabela aponta para o histórico
concluído, que contém o payload canônico (tipo, contas e valor normalizado).

- Mesma chave/payload: mesmo recibo e HTTP 201, sem nova movimentação/histórico.
- JSON com ordem diferente e `50`/`50.0`/`50.00` representam o mesmo valor aceito.
- Mesma chave com tipo/contas/valor diferentes: IDEMPOTENCY_KEY_REUSED/409.
- Outro usuário pode usar o mesmo UUID sem ler o resultado ou afetar a chave alheia.
- Rejeições/rollback não reservam a chave. Após uma falha sem efeito, ela pode ser
  usada no retry. Não cacheamos falhas financeiras como se fossem sucesso.
- O registro permanece sem TTL; não remover chaves sem uma política que considere
  o risco de retries antigos repetirem efeitos.

Um advisory lock PostgreSQL transacional serializa a chave **mesmo antes de existir
uma linha**. O hash de distribuição não é usado como chave de negócio ou prova
criptográfica: uma colisão somente causa espera adicional; o lookup usa usuário/UUID
completos. Locks desaparecem ao terminar a transação. Não há linha PENDING órfã ou
apenas checagem em memória. A constraint é a proteção final contra duplicidade.

Gere um UUID por intenção do usuário e mantenha-o ao repetir após erro de rede.
Criar outro UUID para a mesma intenção pode duplicá-la; não há promessa de
"exactly-once" global ou deduplicação por valor/conta sem chave.

## Migração e dados

V1/V2 foram preservadas. V3 acrescenta:

- `banking.account_number_seq`, inicializada acima de números existentes da faixa.
- `banking.transaction_idempotency`, com FK para usuário/histórico, chave composta
  e transaction_id único/não nulo.

Não é necessário apagar volumes. O teste de upgrade cria um banco descartável em
V2, insere uma conta, aplica V3 e comprova saldo/número preservados e próximo número
sem colisão. A sequência é monotônica, limitada à faixa de 12 dígitos e sem ciclo;
exaurir essa faixa exige evolução explícita, nunca reutilização silenciosa.

## Verificação

Os testes incluem os exemplos de aceite (100 + 50 = 150 e 80 − 30 = 50), consulta
privada/lista paginada, invasão de titularidade, estado/saldo inválidos, precisão,
coerções, idempotência sequencial/concorrente/entre usuários e upgrade de migração.

Uma falha simulada na persistência do histórico desfaz ambos os saldos, versões,
histórico e chave. Dois saques de 80 contra saldo 100 resultam em um sucesso e saldo
20. Transferências simultâneas opostas preservam o total e ambas concluem.

Testes puros exercitam cada pattern e a ordem dos locks na facade. Os testes de
integração usam JWT validado pela cadeia real e PostgreSQL/Testcontainers, não H2 ou
mocks de saldo. O único fault injection de integração fica na porta de histórico.
Resultados consolidados em 27/11/2026:

| Verificação | Resultado |
|---|---|
| Testes sem PostgreSQL (domínio, aplicação, patterns, arquitetura, contratos e segurança) | 105 aprovados |
| Integração PostgreSQL/Testcontainers | 72 aprovados, incluindo 30 cenários do novo BankingIT |
| Total backend | **177 aprovados, sem falhas ou skips** |
| Regressão frontend | 10 testes, build e typecheck aprovados |
| Total backend + frontend | **187 testes aprovados** |
| OpenAPI/Redocly | Válido; apenas os avisos já conhecidos de licença ausente e servidor localhost |
| Docker | Builds aprovados, três serviços saudáveis, backend/frontend non-root |
| HTTP real pelo Nginx | Cadastro/login, contas, paginação, depósito, transferência entre clientes, replay exato e 403 por titularidade verificados |

No smoke HTTP, um depósito de 100 seguido de transferência de 30 e repetição da mesma
chave resultou em 70 na origem e 30 no destino, sem segundo débito. O ambiente
`finora-banking-validation` e seu volume com fixtures foram removidos ao final.
Nenhum dado ou volume do usuário foi apagado e nenhuma credencial real foi versionada.

## Limitações

Este documento registra a etapa 4; extrato/Observer/notificações foram acrescentados
na etapa 5 e estão descritos em `extrato-e-notificacoes.md`.
Sem dinheiro real, antifraude de produção ou auditoria adversarial.
Rate limit de operações, limites comerciais, retenção/privacidade e observabilidade
distribuída devem ser projetados antes de qualquer uso externo. O projeto permanece
educacional, não um motor financeiro aprovado para produção.
