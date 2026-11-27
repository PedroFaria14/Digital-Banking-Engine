# Entrega final — Finora

## Estado

As sete etapas de implementação estão concluídas e validadas localmente.
Código, documentação, workflow e evidências estão preparados para versionamento.
**Não houve commit, push, publicação DIO ou execução do workflow no GitHub nesta entrega.**
Essas ações externas dependem de autorização/publicação pelo proprietário.

## Evidências da validação local — 27/11/2026

| Validação | Resultado |
|---|---|
| Backend `mvnw -P integration verify` | 213 testes: 124 sem PostgreSQL + 89 de integração; zero falhas/skips |
| Frontend `npm test` | 54 testes aprovados; dependências fixadas no lockfile |
| `npm run typecheck` e `npm run typecheck:e2e` | Aprovados |
| `npm run build` | Aprovado; inicial 319,26 kB bruto / 86,58 kB transferência estimada |
| `npm run format:check` | HTMLs aprovados por Prettier 3.10.1 |
| `npm run contract:lint` | OpenAPI 3.1 válido, sem avisos com a configuração versionada |
| `npm audit --audit-level=low` | Nenhuma vulnerabilidade conhecida reportada nessa execução |
| `npm run e2e -- --evidence` | Seis testes aprovados em Chromium com Nginx/backend/PostgreSQL reais |
| SCA Maven / imagem backend | Zero HIGH/CRITICAL bloqueante, duas exceções Spring aprovadas até 27/12/2026 |
| Imagem frontend | Zero HIGH/CRITICAL, nenhuma exceção; Nginx 1.30.8-r0 e 31 pacotes |
| Workflow `.github/workflows/ci.yml` | Sintaxe/expressões aprovadas por actionlint 1.7.12 |
| Encerramento E2E | Containers, rede, volume e imagens locais do projeto aleatório removidos |

Ambiente host: Windows, Node 24.18.0, Java 21.0.11 e Docker Engine 29.6.2.
Containers de aplicação também foram construídos/testados em Linux, com runtime
non-root. Não apresentar essa validação local como um run do GitHub Actions.

### Cobertura E2E

1. Jornada por interface: cadastro/login, contas/detalhes, depósito, saque,
   transferência entre clientes, dashboard, extrato filtrado, notificações/leitura
   e perfil. Saldo da origem 100 − 30 − 20 = 50; destino recebe 20.
2. Depósito confirmado no backend com resposta abortada no navegador: tela incerta,
   bloqueio de edição, aviso ao sair e retry com body/chave idênticos, um único efeito.
3. `9007199254740993.01` preservado na revisão, corpo HTTP, resposta real e recibo.
4. 401 induzido encerra sessão, novo login funciona e reload exige login;
   nenhum token em storage/cookies. Nenhuma exceção JavaScript não tratada na jornada.
5. Login/cadastro e telas principais em 390/768/1440 px, inclusive comprovante com
   valor grande. Tabela mantém rolagem própria sem alargar a página.
6. Cadastro com idioma/heading e Tab de nome para e-mail e senha.
7. Swagger renderiza as 12 operações do contrato; YAML servido é byte a byte igual
   ao arquivo fonte; assets same-origin, override por query ignorado, Try it out de
   readiness retorna 200. Autorização de teste não persiste depois de reload.
8. Segurança REST real: token ausente/inválido, conta de terceiro, valor zero,
   saldo insuficiente e chave reutilizada com payload diferente são rejeitados;
   saldos e histórico permanecem coerentes.
9. Histórico entre duas contas atualiza detalhes, links de ação, formulário e extrato.
   Cinco testes de router/componentes protegem também a intenção pendente e seu retry.
10. Proxy autenticado separa quotas por cliente; Nginx sobrescreve cabeçalhos forjados.
    Esse teste esgota a quota de login intencionalmente e roda por último.

Somente a perda da resposta e o 401 de expiração da jornada foram induzidos por
interceptação. As operações financeiras não foram substituídas por respostas mockadas.
Não há retries automáticos de testes: falhas não são ocultadas por nova tentativa.

## Reproduzir

Com Docker Engine ativo, Java 21 e Node 24 compatível:

Em `backend/`:

```powershell
.\mvnw.cmd -B -ntp -P integration verify
```

Em `frontend/`:

```shell
npm ci
npm test
npm run format:check
npm run typecheck
npm run typecheck:e2e
npm run build
npm run contract:lint
npm audit --audit-level=low
npm run e2e:install
npm run e2e
```

Linux/CI: `npm run e2e:install -- --with-deps` também instala dependências do SO.
Para atualizar deliberadamente as capturas desta entrega: `npm run e2e -- --evidence`.

O runner `scripts/run-e2e.mjs` usa portas disponíveis, projeto `finora-e2e-<aleatório>`,
senhas/chave JWT aleatórias somente no processo e `COMPOSE_DISABLE_ENV_FILE=1`.
Não exige `.env`, não usa dados do ambiente normal e não desativa o rate limit.
Um worker e cinco clientes sintéticos mantêm os fluxos normais abaixo do limite;
o teste final de proxy esgota o login deliberadamente. O runner gera também uma
chave de proxy independente e temporária, sem alterar o `.env` normal.
Portas são escolhidas antes do bind do Docker; uma disputa externa de porta pode
falhar a inicialização, sem reaproveitar um ambiente existente.

O `finally` executa cleanup inclusive após falha de teste/startup. Encerramento forçado
do processo/Engine pode impedir cleanup: remova apenas o nome aleatório informado
na saída, nunca volumes de outros projetos. Relatórios ficam em
`frontend/test-results/`; traces, HAR, vídeo e dump de ambiente estão desativados.

## Swagger e contrato

- Ambiente normal: <http://localhost:4200/docs/> ou <http://localhost:8080/docs/>.
- Fonte única: `docs/openapi.yaml`, versão documental 0.7.0; Maven copia esse YAML
  para o JAR, com teste que detecta divergência. Não editar uma segunda cópia.
- Swagger UI 5.36.0 via WebJar e assets locais; sem geração concorrente por annotations.
- GET da documentação é público; POST/PATCH da documentação não são liberados.
  As regras privadas da API e titularidade permanecem intactas.
- `servers: /` usa a origem atual, inclusive portas alternativas do E2E.
- Bearer apenas em memória, validator externo desativado e override por query desativado.
- O editor genérico Swagger usa JavaScript e não garante exatidão para montantes/IDs
  muito grandes. Para esses valores use Finora ou cliente que preserve o JSON decimal.
- O lint não exige licença porque nenhuma licença foi concedida pelo proprietário;
  não foi inventada uma licença para eliminar um aviso.

## CI sem deploy

`push`, `pull_request` e `workflow_dispatch` disparam o workflow. Backend e frontend
rodam em paralelo; E2E depende da aprovação dos dois. Frontend inclui lint do contrato,
audit e actionlint. Cache de Maven/npm usa manifests/lockfile.
Após o review, o backend inclui SCA do JAR, o frontend inclui formatação e o job E2E
constrói/escaneia as imagens antes de executar os fluxos. Falha do scanner bloqueia o job.

Actions estão fixadas por SHA, token tem somente `contents: read`, checkout não
persiste credenciais, há timeouts/cancelamento e nenhum secret de produção é necessário.
O artifact `e2e-evidence` inclui somente PNGs e JUnit, por sete dias; não inclui
logs de backend, credenciais, `.env`, traces, HAR ou vídeo. Não há push de imagem/deploy.
Artifacts separados de segurança incluem apenas JSONs de inventário/achados, com
as exceções aprovadas preservadas no relatório e retenção de sete dias.
Após publicação autorizada, confira os três jobs no GitHub e, se desejado, configure
branch protection para exigi-los. Ainda não há evidência de execução remota.

## Capturas e documentação

- [Galeria de capturas reais](evidencias/README.md).
- [Diagrama e justificativa dos cinco patterns](arquitetura.md).
- [Exemplos HTTP](exemplos-api.http); placeholders devem ser configurados localmente.
- [Guia de execução](../guia-do-projeto.md) e [documentação técnica](../documentacao-opencode.md).

## Limites preservados

Não é banco de produção: sem Pix/dinheiro real, MFA, revogação individual de JWT,
rate limit distribuído, outbox ou entrega durável de notificações. Não foram feitas
auditoria adversarial completa ou teste de carga,
certificação WCAG, testes com leitor de tela real/dispositivos físicos ou matriz
cross-browser. `npm audit` cobre as dependências npm conhecidas, não toda a segurança
do sistema. Uma auditoria de segurança independente é recomendada antes de qualquer
uso fora do contexto educacional.

Scans Maven e de imagens foram adicionados após o review. Resultados, política e
as **duas exceções Spring aprovadas até 27/12/2026** estão em
[segurança e scans](seguranca-e-scans.md). Não apresentar o gate aprovado como
ausência de vulnerabilidades ou como correção da biblioteca coberta pelas exceções.
