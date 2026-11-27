# Melhorias após o review — segurança, navegação e qualidade

## Resultado verificado em 27/11/2026

- Backend: **213 testes aprovados** (124 sem PostgreSQL + 89 integração), sem falhas/skips.
- Frontend: **54 testes aprovados**, typechecks/build e `format:check` aprovados.
- E2E: **6 testes aprovados** com Nginx/backend/PostgreSQL reais e cleanup concluído.
- Trivy **0.76.2**, fixado pelo digest em `scripts/security-scan.mjs`.
- JAR Maven: 79 pacotes inventariados, zero HIGH/CRITICAL bloqueante e **duas exceções aprovadas**.
- Imagem backend: 157 pacotes inventariados, zero HIGH/CRITICAL bloqueante e as mesmas duas exceções.
- Imagem frontend: 31 pacotes inventariados, zero HIGH/CRITICAL e nenhuma exceção.

Esses resultados são locais e representam a base de vulnerabilidades consultada
nessa data, não garantia de ausência de vulnerabilidades futuras. Não houve
commit, push, deploy ou execução do CI no GitHub.

## Correção da navegação

`paramMap` e `queryParamMap` passam a ser observados em detalhes, operações e extrato.
Assim, a reutilização do componente e o histórico do navegador não deixam a tela
usando a conta anterior. Mudanças de query também reavaliam o guard de operações.

Envio em andamento bloqueia a mudança; resultado incerto exige consentimento antes
de descartar a intenção. Rejeitar a navegação preserva o payload e a chave do retry.
O seletor também mantém a opção correta quando as opções chegam depois do ID inicial.

As cinco regressões de `account-navigation.spec.ts` falharam antes da correção e
passaram depois. O E2E `account-navigation.e2e.ts` reproduz os saltos de histórico
entre duas contas para detalhes, formulário e extrato.

## Rate limit e confiança no proxy

O limite continua **10 requisições por cliente/rota em 15 minutos**, em memória local.
Não há limiter distribuído. Clientes atrás do mesmo NAT continuam compartilhando IP.

### Configuração opcional

Gere **outra chave aleatória de pelo menos 32 bytes**, independente de `JWT_SECRET`
e da senha do banco, e configure `PROXY_SHARED_SECRET` no `.env` local. Use o comando
de geração Base64 do guia novamente, produzindo uma saída nova. Não versione ou
envie essa saída. A chave aceita 32..128 caracteres Base64/hex seguros.

O Compose fornece a mesma chave somente ao processo Nginx e ao backend.
Ela não é incluída no bundle Angular. O entrypoint Nginx substitui somente essa
variável no template de configuração, sem substituir `$host`/`$remote_addr`.

O Nginx **sobrescreve** `X-Finora-Client-IP` com `$remote_addr` e
`X-Finora-Proxy-Key` com a chave de runtime. O backend só aceita essa identidade
após comparação da chave em tempo constante e validação do formato do endereço.
`X-Forwarded-For` não define a identidade usada no limite.

Sem chave, com chave errada ou com endereço inválido, o backend usa o endereço
da conexão e mantém a quota estrita anterior. Isso preserva instalações existentes;
**para isolar clientes pelo Nginx é necessário configurar a chave opcional**.
O backend direto em 8080 continua protegido pelo fallback. O proxy de desenvolvimento
Angular não recebe essa chave e usa o mesmo fallback.

Não confiar em um cabeçalho IP enviado livremente pela internet, não expor a chave
em logs/config dumps e não reutilizá-la para assinar JWT. Se exposta, rotacione-a
nos dois processos e recrie os containers. Essa credencial autentica o proxy para
rate limiting; não substitui JWT nem autorização por titularidade.

Testes unitários cobrem chave ausente/incorreta, identidade independente, configuração
inválida e fallback. `z-proxy.e2e.ts` verifica a cadeia HTTP real e a sobrescrita dos
cabeçalhos forjados. Esse teste roda por último porque esgota deliberadamente a quota.

## Patches e exceções revisadas

O primeiro scan Java encontrou 14 ocorrências HIGH/CRITICAL. Foram aplicados patches
compatíveis nas linhas existentes, sem migrar Spring Boot ou alterar contratos:

| Dependência | Anterior | Atual |
|---|---|---|
| Jackson BOM | 2.21.4 | **2.21.7** |
| Tomcat | 10.1.55 | **10.1.59** |
| PostgreSQL JDBC | 42.7.11 | **42.7.12** |

As 12 ocorrências relacionadas a esses componentes deixaram de ser reportadas.
Permaneceram os dois achados abaixo, aprovados explicitamente pelo proprietário
para manutenção da stack educacional atual em **27/11/2026**:

| CVE | PURL exato | Condição ausente no Finora |
|---|---|---|
| CVE-2026-47884 | `pkg:maven/org.springframework/spring-webmvc@6.2.19` | XsltView/XsltViewResolver com view dinâmica e mapeamento wildcard |
| CVE-2026-47890 | `pkg:maven/org.springframework/spring-webmvc@6.2.19` | SSE com renderização de fragmentos de views |

**Não se afirma que a biblioteca está corrigida.** São exceções por não utilização
do caminho afetado, restritas a CVE/pacote/versão e registradas em
`security/trivy-ignore.yaml`, com **vencimento em 27/12/2026**. O Trivy deixa de
aplicá-las após o vencimento; não há renovação automática.

Evidências: controllers REST retornam DTOs/JSON, não há endpoint SSE ou configuração
XSLT; a documentação usa um forward estático explícito. As regras ArchUnit
`noXsltViewRendering` e `noSseOrDynamicViewFragments` proíbem dependências dessas
funcionalidades, incluindo ModelAndView, SseEmitter, ResponseBodyEmitter e FragmentsRendering.

Antes de adicionar views dinâmicas, SSE/WebFlux ou atualizar a versão do Spring MVC,
remova/reavalie a exceção e corrija a dependência. A correção publicada indicada pelo
scanner é Spring 7.0.9; uma migração para Boot 4 será uma mudança arquitetural separada.
Referências: <https://spring.io/security/cve-2026-47884> e
<https://spring.io/security/cve-2026-47890>.

### Imagem Nginx

O scan da imagem antiga reportou 91 ocorrências HIGH/CRITICAL. A base foi atualizada
para a linha 1.30 Alpine, fixada por digest, com **nginx 1.30.8-r0** dos repositórios
assinados Alpine e atualização dos patches do runtime. Módulos não usados de GeoIP,
image filter, njs e XSLT foram removidos; eles prendiam a versão antiga do Nginx e
adicionavam bibliotecas desnecessárias. O runtime final permanece `USER 101`.

A imagem final passou no scan sem exceções. Como `apk upgrade` consulta patches
assinados, reconstruções futuras podem variar nos pacotes de SO; o gate avalia a
imagem efetivamente construída e registra seu inventário, não apenas a tag base.

## Executar os scans

Primeiro execute `.\mvnw.cmd verify` em `backend/` (Linux: `sh mvnw verify`).
Depois, na raiz do repositório:

```shell
node scripts/security-scan.mjs maven
node scripts/security-scan.mjs images
# ou ambos:
node scripts/security-scan.mjs all
```

O SCA analisa o JAR de runtime e dependências transitivas, não apenas o pom.xml.
O modo `rootfs` habilita análise de arquivos JAR; um inventário vazio falha o gate.
Os scans de imagens exportam arquivos temporários, sem expor o Docker socket ao
scanner. Archives e tags temporárias são removidos em `finally`.

Relatórios JSON ficam em `security-reports/<execução>/` (ignorados pelo Git), com
pacotes e achados suprimidos preservados por `--show-suppressed`. Não são publicados
archives, logs ou variáveis de ambiente. O volume `finora-trivy-cache` armazena
somente as bases do scanner e é mantido para evitar downloads repetidos; não é
volume de banco/E2E e pode ser removido deliberadamente para atualizar/limpar cache.

Falhas de rede, DB indisponível, relatório inválido/vazio ou HIGH/CRITICAL sem
exceção válida retornam erro. Não há `continue-on-error`, `ignore-unfixed` ou
supressão global. No CI, SCA integra o job backend; scan das imagens antecede E2E.
Artifacts `maven-security`/`image-security` contêm somente JSON, por sete dias.

## Legibilidade

Templates maiores de perfil, autenticação, seletor, paginação e movimentações foram
extraídos para HTML. Todos os HTMLs do frontend usam Prettier 3.10.1 fixado no lockfile:

```shell
# Em frontend/
npm run format
npm run format:check
```

O CI verifica a formatação. Essa extração/formatação foi validada pelos testes e
pelas telas reais; não altera o contrato, cálculos ou códigos de erro.
