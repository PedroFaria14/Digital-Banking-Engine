# Validação da fundação

Data: 27/11/2026. Escopo: incremento 1, não a aplicação bancária completa.

## Resultados

| Verificação | Resultado |
|---|---|
| Maven Wrapper no Windows, `verify` | Aprovado; JAR executável gerado |
| Segurança e health sem banco real | 9 testes aprovados |
| `-P integration verify`, PostgreSQL 17.11/Testcontainers | 3 testes de integração aprovados, além dos 9 testes anteriores |
| Flyway | Schema `banking` e histórico da migração V1 verificados no PostgreSQL |
| Frontend `npm test` | 10 testes aprovados |
| Frontend `npm run typecheck` | Aprovado |
| Frontend `npm run build` | Aprovado; bundle inicial de aproximadamente 219 kB bruto / 61 kB estimados de transferência |
| `npm audit --audit-level=moderate` | Nenhuma vulnerabilidade conhecida reportada |
| Docker Compose | Builds de backend/frontend aprovados e 3 serviços saudáveis |
| Usuários dos containers de aplicação | Backend `finora` UID 100; frontend `nginx` UID 101; ambos non-root |
| Readiness via HTTP | HTTP 200 com `{"status":"UP"}` |
| Rota privada via HTTP | `/api/accounts` responde 401 nesta etapa |

## Navegador real — Chrome / Playwright

- Fluxo real validado: Angular → Nginx → Spring Boot → PostgreSQL.
- Mensagem de conexão disponível exibida a partir do readiness real.
- Falha HTTP 503 simulada no navegador para validar a mensagem de indisponibilidade.
- Retry por teclado (Enter) voltou a consultar o backend real e confirmou conexão.
- Sem overflow horizontal nas larguras 390, 768 e 1440 px.
- Página em `pt-BR`, um título principal e status acessível.
- Zero exceções JavaScript não tratadas durante o fluxo.
- Capturas desktop/mobile inspecionadas; artefatos temporários fora do repositório.
- O erro HTTP da simulação 503 é esperado e não representa exceção JavaScript.

## Isolamento do ambiente de validação

O Compose foi executado no projeto temporário `finora-foundation-validation`,
com senha aleatória em memória e portas alternativas. Nenhuma credencial foi
gravada no repositório. Esse ambiente temporário é encerrado após a validação;
para uso normal, seguir `README.md` e configurar o próprio `.env`.

O Docker estava inicialmente desligado; após sua inicialização pelo usuário,
os testes que dependem dele foram executados com sucesso, sem skips.

## O que este relatório não comprova

- Ainda não há domínio bancário, APIs privadas, autenticação JWT ou patterns implementados.
- Não é auditoria adversarial, teste de carga ou scan de CVEs das imagens/Java.
- Não comprova requisitos bancários das etapas seguintes, como concorrência e atomicidade.
- Não garante segurança ou adequação para produção.
