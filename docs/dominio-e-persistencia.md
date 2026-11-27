# Etapa 2 — domínio e persistência

## Escopo entregue

Baseado nas seções 5, 6, 8 e 11 de `Finora-Clean-Architecture.md` e nas seções
6 e 8 de `Finora-Projeto-Atualizado.md`. Nenhum endpoint bancário foi liberado;
o contrato operacional OpenAPI permanece inalterado.

## Modelos e invariantes

| Modelo | Responsabilidade |
|---|---|
| `Money` | Valor imutável não negativo, até duas casas, intervalo limitado, sem arredondamento implícito |
| `EmailAddress` | Normalização com `Locale.ROOT`, tamanho e sintaxe básica; não verifica existência da caixa postal |
| `User` | Identidade, nome, e-mail, hash já codificado, role `CUSTOMER` e criação |
| `Account` | Titular, número, saldo, status, versão e criação; depósito/saque devolvem nova instância |
| `BankTransaction` | Registro de operação concluída com contas coerentes com o tipo e valor positivo |
| `Notification` | Mensagem, usuário, transação e leitura; marcação em memória preserva o primeiro horário |

Contas novas começam ativas, sem ID/versão e com saldo zero. Contas persistidas
possuem ID positivo e versão não negativa. Depósitos e saques exigem conta ativa e
valor positivo; saque não ultrapassa o saldo. Não há método de transferência
isolado na entidade: a futura coordenação de duas contas ficará na aplicação.

Tipos: `DEPOSIT` tem apenas destino, `WITHDRAWAL` apenas origem e `TRANSFER` possui
origem/destino distintos. O histórico registra somente `COMPLETED` nesta versão.
Rejeições não são inseridas como transações concluídas.

Exceções semânticas: `InactiveAccountException`, `InsufficientFundsException` e
`TransactionAlreadyRecordedException`. Argumentos inválidos são rejeitados na
construção. Nenhum desses tipos define status HTTP, envelope ou código de API.

`User.toString()` não inclui nome, e-mail ou hash. E-mail, conta, histórico e
notificação também evitam dados sensíveis em suas representações de diagnóstico.
O hash não é calculado pelo domínio: BCrypt será implementado no adaptador de
segurança da etapa 3. Os hashes de fixtures são somente valores artificiais de teste.

## Portas e adaptadores

```text
application.port.out.UserRepository         ← JpaUserAdapter
application.port.out.AccountRepository      ← JpaAccountAdapter
application.port.out.TransactionRepository  ← JpaTransactionAdapter
application.port.out.NotificationRepository ← JpaNotificationAdapter
```

Cada adaptador recebe seu repositório Spring Data por construtor. Mapeadores
explícitos convertem entidades JPA em modelos puros e vice-versa, sem expor proxies,
sessões ou tipos de paginação do Spring à aplicação. Não há repositório genérico.

As consultas atuais retornam um registro por ID/e-mail; nenhuma listagem ilimitada
foi exposta. Filtros e paginação serão definidos junto ao extrato e às listas.

## Persistência

V1 foi preservada. V2 cria quatro tabelas no schema `banking`:

- `users`: e-mail único e normalizado, nome/hash obrigatórios, role válida.
- `accounts`: titular existente, número único, saldo válido e versão não negativa.
- `transactions`: contas existentes, valor positivo e combinação coerente com o tipo.
- `notifications`: usuário/transação existentes, leitura não anterior à criação e
  unicidade por `(user_id, transaction_id)`.

As FKs não usam remoção em cascata para apagar histórico. Índices antecipam o
acesso por titular e o extrato por conta/data/ID. Precisão temporal do PostgreSQL
é de microssegundos; testes de round-trip utilizam instantes representáveis.

### Por que NUMERIC com CHECK

`NUMERIC(19,2)` arredonda casas excedentes antes de avaliar checks. Para rejeitar
`1.001` em vez de armazenar `1.00`, as colunas são `NUMERIC` sem typmod com checks:
escala até 2, intervalo de até 17 dígitos inteiros e valor não negativo/positivo,
conforme saldo ou operação. O domínio aplica as mesmas regras. Testes também
rejeitam `NaN`, infinito e casas extras em SQL direto.

## Concorrência e transações

- `@Version` impede que uma conta carregada anteriormente sobrescreva uma versão nova.
- `findByIdForUpdate` usa `PESSIMISTIC_WRITE` e exige uma transação já aberta.
- `save`/`append` usam transações `REQUIRED`, participando da unidade de trabalho externa.
- Não há anotações transacionais no domínio/aplicação.
- A futura transferência deve bloquear as duas contas por ID crescente e persistir
  saldos/histórico na mesma transação; isso ainda não é um caso de uso disponível.
- Notificações pós-commit e atualização atômica de leitura sob concorrência pertencem
  à etapa 5, não à marcação de leitura do modelo isolado.

O histórico é append-only **pela porta da aplicação** e marcado `@Immutable` no ORM.
Isso não impede um administrador do banco de alterar dados por SQL; não é um ledger
criptográfico nem trilha de auditoria de um banco de produção.

## Validação executada

Comando: `backend/mvnw.cmd -B -ntp -P integration verify`.

- **36 testes puros de domínio**: precisão, limites, valores inválidos, saldos,
  conta inativa, combinação de contas, normalização e notificações.
- **3 regras ArchUnit**: domínio só depende de Java/domínio; aplicação só depende
  de Java/camadas internas; adaptadores não dependem da composição de infraestrutura.
- **9 testes existentes** de segurança e sondas preservados.
- **24 testes com PostgreSQL real**: 21 de persistência e 3 da fundação.
- **72 testes backend aprovados, zero falhas e zero skips.**
- Regressão frontend: **10 testes e build aprovados**, sem alteração no código da interface.

Casos relevantes de integração:

1. Round-trip das quatro portas e campos mapeados.
2. E-mail/número/notificação duplicados e titular inexistente rejeitados pelo banco.
3. Atualização obsoleta rejeitada; saldo mais recente preservado.
4. Lock fora de transação rejeitado.
5. Rollback das duas contas e do histórico após falha posterior às escritas.
6. Dois saques de 80 disputando saldo 100: apenas um conclui; saldo final 20.
7. Valores inválidos em SQL direto não são arredondados/armazenados.
8. Detalhes de erros PostgreSQL não expõem e-mail/hash da fixture.
9. Aplicação inicializa com V1/V2 e Hibernate `ddl-auto=validate`.

Os testes usam somente bancos descartáveis Testcontainers. Nenhum volume de dados
do usuário foi apagado. O build Docker da fundação não foi reexecutado nesta etapa;
o backend completo foi inicializado pelos testes de integração.

## Próximos passos

Definir OpenAPI de cadastro/login/perfil, catálogo de erros de autenticação,
casos de uso/portas de entrada, DTOs e mapeamento de erros HTTP. Implementar BCrypt,
JWT pelo Resource Server e identidade autenticada antes de liberar rotas privadas.
Os cinco patterns das operações permanecem nas etapas 4/5.
