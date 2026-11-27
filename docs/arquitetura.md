# Arquitetura e Design Patterns — Finora

Monólito modular Java/Spring Boot com Clean Architecture e SPA Angular.
O escopo é educacional; não há dinheiro real ou integrações bancárias externas.

```mermaid
flowchart TD
  Browser["Navegador · Angular"] --> Proxy["Nginx / proxy de desenvolvimento"]
  Proxy --> Security["Spring Security · JWT e correlação"]
  Security --> Rest["Controllers e DTOs"]
  Rest --> UseCases["Portas de entrada / casos de uso"]
  UseCases --> Facade["TransactionFacade · Java puro"]
  Facade --> Chain["Chain of Responsibility"]
  Facade --> Factory["TransactionStrategyFactory"]
  Factory --> Strategy["Deposit / Withdrawal / Transfer Strategy"]
  Strategy --> Domain["Domínio imutável · Money / Account"]
  Facade --> Ports["Portas de persistência / idempotência / eventos"]
  JPA["Adaptadores JPA"] -. implementam .-> Ports
  JPA --> DB[("PostgreSQL")]
  Decorator["Decorador transacional · locks ordenados"] --> Facade
  Ports --> Event["Evento de operação concluída"]
  Event --> Observer["Observer · AFTER_COMMIT"]
  Observer --> Notification["Notificações · REQUIRES_NEW"]
  Notification --> DB
  Proxy --> Swagger["Swagger UI local · YAML versionado"]
```

As setas de fluxo não substituem a regra de dependência: domínio e aplicação não
importam Spring/JPA; infraestrutura e adaptadores dependem das portas internas.
ArchUnit verifica essas fronteiras. A composição Spring aplica o decorador
transacional antes da execução da facade.

## Por que cada pattern existe

| Pattern | Problema resolvido | Implementação | Trade-off |
|---|---|---|---|
| Strategy | Depósito, saque e transferência alteram contas de formas diferentes | `application/pattern/strategy/` | Evita um algoritmo financeiro cheio de condicionais; novos tipos ainda exigem contrato/validação |
| Factory | Escolha central e explícita da estratégia por tipo | `application/pattern/factory/TransactionStrategyFactory` | Registry pequeno e fechado; não há reflection ou descoberta mágica |
| Chain of Responsibility | Validar pré-condições em ordem e falhar antes de movimentar saldo | `application/pattern/chain/` | A ordem é relevante e testada; não é um motor genérico de regras |
| Facade | Coordenar identidade, replay, locks, validação, execução e histórico | `application/pattern/facade/TransactionFacade` | Centraliza o caso de uso, sem carregar detalhes HTTP/JPA/Spring |
| Observer | Reagir à operação confirmada sem misturar notificações na transação financeira | `adapter/out/event/observer/TransactionNotificationObserver` | Pós-commit síncrono/best-effort; não oferece entrega durável externa |

Os caminhos são relativos a `backend/src/main/java/com/finora/banking/`.
Detalhes e testes: [núcleo bancário](nucleo-bancario.md) e
[extrato/notificações](extrato-e-notificacoes.md).

## Garantias e fronteiras importantes

- Saldo, journal e idempotência são atômicos. A chave é única por usuário.
- Contas são bloqueadas por ID crescente para reduzir deadlocks; concorrência,
  rollback e replay são testados com PostgreSQL real.
- Autorização por titular é do backend, não do guard Angular.
- Domínio usa BigDecimal; PostgreSQL usa NUMERIC com checks sem arredondamento.
- Frontend mantém strings/BigInt e transporte JSON lossless. Não usar Number para dinheiro/IDs.
- Sessão e intenção financeira ficam somente em memória. Resultado incerto exige
  repetir a mesma intenção ou consultar o extrato, nunca assumir uma rejeição.
- Observer usa nova transação após commit: falha de notificação não desfaz o saldo.
  Não há broker, outbox, retry durável ou garantia de entrega externa.
