# Etapa 5 — extrato, Observer e notificações

## Endpoints

| Endpoint | Comportamento |
|---|---|
| `GET /api/accounts/{id}/transactions` | Extrato de conta própria com filtros e paginação |
| `GET /api/notifications` | Notificações próprias lidas/não lidas, paginadas |
| `PATCH /api/notifications/{id}/read` | Body `{}`; marcação própria e idempotente |

Todos exigem Bearer validado. Identidade não vem de query/body. Notificação
inexistente retorna NOTIFICATION_NOT_FOUND/404; de outro usuário, ACCESS_DENIED/403.
Validações usam VALIDATION_ERROR/400 com details por campo. Campos/códigos estão em
inglês e mensagens seguem pt-BR/en via Accept-Language.

## Extrato

Exemplo:

```text
GET /api/accounts/1/transactions?page=0&size=20&type=TRANSFER&from=2026-11-01T00:00:00Z&to=2026-12-01T00:00:00Z
```

- `from`: início inclusivo; `to`: fim exclusivo. Ambos são opcionais.
- Se ambos forem fornecidos, from deve ser anterior a to; igualdade é inválida.
- Datas exigem fuso, intervalo UTC 0001..9999 e precisão representável em
  microssegundos. Não há arredondamento silencioso dos limites. Ao usar offset com
  sinal `+` na URL, codifique-o como `%2B`.
- Tipo opcional: DEPOSIT, WITHDRAWAL ou TRANSFER.
- Page 0..10000, size 1..100 (padrões 0/20); página além do total é vazia.
- Ordenação por occurredAt DESC, id DESC para desempate estável.
- Uma operação aparece se a conta é origem OU destino. Não há duplicação na mesma
  página; transferência entre duas contas próprias aparece uma vez no extrato de cada conta.

O caso de uso autoriza a conta antes de consultar o histórico. A consulta Criteria
contém somente filtros presentes, sem parâmetros temporais nulos ambíguos. Os
índices de origem/destino e data existentes em V2 são reutilizados. Modelos retornam
por mapeamento explícito, sem entidades JPA ou acesso ilimitado a coleções.

## Observer e fronteira de commit

```text
Facade financeira: saldos → histórico → chave → TransactionCompleted
  → COMMIT financeiro
  → TransactionNotificationObserver (AFTER_COMMIT)
  → DeliverNotificationsUseCase decorado com REQUIRES_NEW
  → criação idempotente do lote → commit das notificações
```

`TransactionCompleted` é um evento imutável de domínio com ID da operação, tipo e
destinatários distintos. Não inclui valores, contas, nomes, e-mails ou credenciais.
O publisher Spring implementa uma porta e exige transação ativa (MANDATORY).
O Observer só recebe eventos após commit; rollback não cria notificações.

Depósito/saque notificam o titular. Transferência entre clientes notifica ambos;
entre contas do mesmo cliente, somente uma notificação é criada. Replay financeiro
retorna antes da publicação do evento e não representa uma nova movimentação.

Este é o quinto pattern previsto. A alternativa de gravar notificações diretamente
na facade misturaria uma preocupação complementar com o dinheiro. Observer separa
o consumidor e permite extensão, ao custo de fluxo indireto e necessidade de testes
explícitos de commit/falha.

## Persistência, duplicação e mensagens

`INSERT ... ON CONFLICT (user_id, transaction_id) DO NOTHING` protege contra eventos
repetidos ou concorrentes. Não há catch de constraint dentro de uma transação já
invalidada; duplicidade não reseta createdAt, message ou readAt. O ID do histórico é
a identidade natural da operação/evento neste processo, não um UUID novo por retry.

Novas notificações guardam uma chave i18n em `message`. A apresentação resolve o
texto conforme o locale da consulta/leitura, sem guardar uma língua fixa por usuário.
Textos legados permanecem legíveis como fallback. As mensagens são simuladas:
depósito concluído, saque concluído e transferência concluída; não incluem detalhes
financeiros ou dados do outro participante.

Não foi necessária migração: V1/V2/V3 permanecem inalteradas nesta etapa. São usados
a tabela, índices e unicidade existentes. `PaginationResponse` foi compartilhada
entre contas/extrato/notificações sem mudar o JSON de paginação anterior.

## Leitura idempotente

O backend valida titularidade e obtém o horário do próprio Clock. Cliente não define
userId/readAt; body contém somente `{}`. Se já estiver lida, o estado é retornado sem
reescrever. Caso contrário, UPDATE com filtro de titular e COALESCE preserva o
primeiro readAt, inclusive com requisições simultâneas. UPDATE RETURNING devolve o
estado realmente persistido, evitando um resultado montado de uma leitura obsoleta.

Correção regressiva de relógio é tratada sem violar readAt >= createdAt. Não existe
endpoint para voltar ao estado não lido. A rota não exige Idempotency-Key porque a
transição é naturalmente idempotente. A resposta não expõe userId nem entidade JPA.

## Garantias e limites

- O lote de notificações usa uma nova transação. Se falhar no segundo destinatário,
  o primeiro insert desse lote também é desfeito; movimentação financeira permanece
  confirmada e a resposta continua sendo de sucesso.
- Observer é síncrono, em memória, best-effort. Falhas são registradas em JSON,
  somente com tipo técnico e correlation ID quando houver request, sem payload ou stack sensível.
- Há janela de perda em crash após commit e falha de entrega. Replay financeiro não
  reemite evento para recuperar notificações perdidas. O consumidor suporta reentrega
  interna idempotente, mas não há endpoint público ou retry automático para isso.
- Não há Kafka, outbox, inbox externa, DLQ, SMTP ou garantia de entrega externa.
  Antes de exigir entrega durável, projetar outbox/relay/retry/monitoramento adequados.
- REQUIRES_NEW pode precisar de uma segunda conexão enquanto a transação original
  termina. Dimensionar pool/concorrência antes de uso externo; sob saturação, entrega
  pode falhar sem comprometer a integridade do dinheiro.
- Paginação é offset, não snapshot entre várias requisições; novas operações podem
  deslocar páginas. Não há promessa de ordenação de entrega de eventos por commit.

## Verificação

Comando backend: `mvnw.cmd -B -ntp -P integration verify` dentro de `backend/`.
Testes cobrem fronteiras de período, offsets, tipo, desempate, isolamento por titular,
paginação, mensagens pt-BR/en, leitura concorrente e timestamps não controlados pelo cliente.

Também comprovam: nenhuma notificação antes do commit ou após rollback; deduplicação
de evento/replay; falha do consumidor mantendo dinheiro/recibo válidos; rollback do
lote após falha no segundo destinatário e compatibilidade com texto legado.
Resultados consolidados em 27/11/2026:

| Verificação | Resultado |
|---|---|
| Testes sem PostgreSQL (domínio/aplicação/patterns/arquitetura/contratos/segurança) | 116 aprovados |
| Integração PostgreSQL/Testcontainers | 89 aprovados, incluindo 17 cenários do novo StatementNotificationsIT |
| Total backend | **205 aprovados, zero falhas e zero skips** |
| Regressão frontend | 10 testes, build e typecheck aprovados |
| Total backend + frontend | **215 testes aprovados** |
| OpenAPI/Redocly | Válido; somente avisos de licença ausente e URL localhost |
| Docker | Builds aprovados, três serviços saudáveis, aplicações non-root |
| HTTP real via Nginx | Extrato filtrado por período/tipo, notificações por titular, texto localizado, leitura repetida, replay sem duplicação e 403 para leitura alheia verificados |

O ambiente `finora-notifications-validation` e seu volume de fixtures foram
encerrados/removidos após a conferência. Nenhum volume do usuário foi apagado e
as credenciais temporárias não foram gravadas no repositório.

Os cinco patterns estão agora implementados no backend, mas isso não é auditoria de
segurança ou aprovação para produção. Próximas etapas: interface Angular completa (6)
e entrega/CI/Swagger/evidências (7).
