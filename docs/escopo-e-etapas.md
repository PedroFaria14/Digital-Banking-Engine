# Escopo consolidado e etapas — Finora

Este acompanhamento combina `Finora-Projeto-Atualizado.md` e
`Finora-Clean-Architecture.md`. Requisitos comuns são cumulativos; o segundo
documento detalha as fronteiras arquiteturais sem descartar SOLID ou Clean Code.

## Incremento 1 — fundação implementada

- Backend Java 21, Spring Boot/Maven Wrapper.
- Angular/TypeScript exclusivamente web, com rota inicial e cliente HTTP.
- PostgreSQL em Compose, Flyway, schema inicial e healthchecks.
- Estrutura das camadas, configuração externa e segurança default-deny.
- Testes iniciais de segurança, health, persistência da fundação e frontend.
- Dockerfiles, execução documentada e contrato operacional OpenAPI 3.1.

## Incremento 2 — domínio e persistência implementados

- Modelos imutáveis `User`, `Account`, `BankTransaction` e `Notification`.
- Value objects `Money` e `EmailAddress`, com validações e normalização.
- Portas de saída e adaptadores JPA/mapeadores separados do domínio.
- V2: quatro tabelas, FKs, unicidade, checks e índices.
- Versão otimista de conta, porta de lock pessimista com transação obrigatória.
- Testes de domínio, ArchUnit, persistência, rollback e concorrência.

Os casos de uso, portas de entrada e DTOs são implementados por funcionalidade,
sem confundir modelos/persistência com APIs prontas.

## Incremento 3 — autenticação REST implementada

- Cadastro, login e perfil próprio com portas/casos de uso/DTOs separados.
- BCrypt, JWT de 15 minutos e OAuth2 Resource Server.
- Validação de assinatura, algoritmo, issuer/audience, subject e timestamps.
- Identidade autenticada no backend; perfil não aceita identidade fornecida pelo cliente.
- OpenAPI 3.1, catálogo de erros e mensagens pt-BR/en, inclusive details de validação.
- Limite local de tentativas, erro de login uniforme e proteção contra e-mail duplicado concorrente.

Telas de login/cadastro e sessão em memória foram entregues na etapa 6.

## Incremento 4 — núcleo bancário REST implementado

- Criação, listagem paginada e consulta de contas próprias, com autorização no backend.
- Depósitos próprios, saques e transferências, inclusive para destino de outro cliente.
- Strategy, Factory, Chain of Responsibility e Facade em Java puro.
- Decorador transacional com locks ordenados e atomicidade de saldos/histórico.
- Idempotency-Key persistida por usuário; replay não duplica a operação.
- Migração V3 e testes de concorrência, rollback, titularidade e upgrade preservando dados.

## Incremento 5 — extrato e notificações implementados

- Extrato paginado com filtros de período/tipo e titularidade no backend.
- Observer após commit, notificações próprias localizadas e leitura idempotente.
- Testes de falha do lote, deduplicação, rollback e concorrência.

## Incremento 6 — interface Angular integrada implementada

- Login/cadastro, dashboard, contas/detalhes, depósito, saque, transferência,
  extrato, notificações/leitura e perfil integrados às APIs existentes.
- Formulários reativos, confirmação antes do envio, recibos e estados de erro/loading/vazio.
- Sessão somente em memória, guards, interceptor Bearer/correlação e expiração.
- Transporte JSON lossless, IDs/montantes em strings e aritmética de centavos com BigInt.
- Intenção financeira imutável com UUID, bloqueio de duplo envio e retry com a mesma
  chave/payload quando o resultado é desconhecido, sem inventar sucesso.
- Navegação responsiva, labels/semântica/foco e tabelas com rolagem interna.
- 49 testes frontend, build/typecheck/audit aprovados e smoke E2E com backend/banco reais.
- Fluxos e layouts verificados em 390/768/1440 px, inclusive precisão além do limite
  seguro de Number e resposta financeira perdida sem duplicação.

Resultados e limites da validação em `../documentacao-opencode.md`.

## Incremento 7 — entrega técnica implementada e validada localmente

- Swagger UI local com contrato único, URL relativa, sem persistência de Bearer
  e sem afrouxar autenticação/titularidade das APIs bancárias.
- Playwright versionado, runner Compose isolado, quatro testes E2E e capturas reais.
- GitHub Actions com testes/builds, validação de contrato, audit, actionlint e E2E.
- Diagrama arquitetural, exemplos HTTP, galeria desktop/mobile e relatório final.
- Validação: 207 testes backend, 49 frontend e 4 E2E aprovados; builds/typechecks,
  contrato e sintaxe/expressões do workflow aprovados.

**Sete de sete etapas técnicas concluídas.** Publicação, commit/push e primeira
execução do CI no GitHub não foram realizados e dependem do proprietário.
Isso não é evidência de pipeline remoto verde nem deploy. Ver `entrega-final.md`.

### Melhorias pós-review

- Navegação reativa e regressões do histórico entre contas, inclusive proteção de intenção pendente.
- Proxy autenticado opcional para quota por cliente, com fallback estrito e teste contra spoofing.
- SCA Maven e scans das imagens com gate HIGH/CRITICAL, patches compatíveis e duas
  exceções Spring aprovadas com vencimento em 27/12/2026.
- Templates extraídos/formatados e checagem no CI.
- Resultado atual: **213 testes backend, 54 frontend e 6 E2E aprovados**.
  Ver `seguranca-e-scans.md` para evidências, configuração e limites.

## Contratos REST do backend

Todos os dez endpoints previstos nas especificações têm contrato/implementação em
`openapi.yaml`, incluindo os três de extrato/notificações. Não expor entidades ou hashes.
Status previstos: 400 para entrada inválida, 401 para credencial ausente/inválida,
403 para acesso proibido, 404 para inexistência e 409 para conflitos de negócio.
O catálogo de autenticação, núcleo bancário e notificações está em `error-catalog.yaml`.
Erros futuros serão adicionados apenas com os endpoints, reutilizando os existentes.

## Invariantes bancárias obrigatórias

- `BigDecimal`/`NUMERIC` com duas casas; rejeitar precisão excessiva.
- Valores positivos; contas existentes e ativas.
- Saques e transferências exigem saldo; depósitos simulados não exigem saldo prévio.
- Não transferir para a mesma conta.
- Rejeição não altera saldos ou histórico de operações confirmadas.
- Transferência altera ambas as contas e histórico na mesma transação.
- Bloquear contas em ordem consistente; testar saques simultâneos e saldo não negativo.
- Validar titularidade no backend, inclusive consultas e conta de origem.
- Notificações somente após commit; sem garantia de entrega externa.

## Critérios de aceite a preservar

- Depósito de 50 sobre 100 resulta em 150.
- Saque de 30 sobre 80 resulta em 50.
- Saldo insuficiente, valor zero/negativo e tipo inválido não causam movimentação.
- Falha em transferência desfaz todas as alterações.
- Usuário não consulta nem movimenta conta de origem de terceiros.
- Cada pattern possui motivação concreta e testes de comportamento.
- Domínio e casos de uso independentes de Spring, JPA e controllers.
- Interface apresenta erros da API, carregamento e resultados sem inventar sucesso.
- Entrega inclui instruções, diagrama, exemplos, capturas e justificativas dos patterns.

## Fora do escopo

Dinheiro/Pix real, dados bancários reais, serviços regulatórios, antifraude de
produção, Ionic, Capacitor e aplicativos nativos. Não é um banco de produção.
