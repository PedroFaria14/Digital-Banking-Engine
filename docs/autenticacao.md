# Etapa 3 — autenticação REST

## Contratos disponíveis

| Método | Rota | Resultado |
|---|---|---|
| POST | `/api/auth/register` | 201, perfil do cliente criado e Location `/api/users/me` |
| POST | `/api/auth/login` | 200, `accessToken`, `tokenType: Bearer` e `expiresIn: 900` |
| GET | `/api/users/me` | 200, perfil exclusivamente do subject autenticado |

Contrato completo: `openapi.yaml`. Erros: `error-catalog.yaml`.
As respostas de autenticação e os erros usam `Cache-Control: no-store`.
Não há novas tabelas/migrações nesta etapa; V1 e V2 permanecem inalteradas.

## Arquitetura e responsabilidade

- `RegisterUserService`, `LoginService` e `GetCurrentUserService` usam Java puro.
- Portas de entrada expõem os casos de uso; controllers recebem DTOs validados.
- `PasswordHasher`, `TokenIssuer` e `CurrentUserIdentity` isolam infraestrutura.
- Spring compõe BCrypt, Nimbus JWT e identidade de `SecurityContext` nos adaptadores.
- Os casos de uso retornam `UserProfile` sem hash ou `AccessToken` redigido em toString.
- DTOs, comandos, modelos de token e perfil evitam credenciais/dados pessoais em toString.

## Cadastro

Entrada:

```json
{
  "name": "Cliente de teste",
  "email": "cliente@example.com",
  "password": "uma senha de teste 123!"
}
```

Nome/e-mail são aparados; e-mail é normalizado para minúsculas. O DTO também usa
validação de e-mail do Jakarta, além das invariantes do domínio. Role/ID e quaisquer
campos extras são rejeitados. Todo cadastro recebe role `CUSTOMER` pelo domínio.

Senhas não são aparadas nem truncadas: ao menos 12 caracteres Unicode e no máximo
72 bytes UTF-8. Isso evita a truncagem histórica do BCrypt. A infraestrutura usa
BCrypt com custo 12 e salt aleatório por hash. Nenhuma senha em claro é persistida.

A aplicação verifica e-mail existente; a constraint `uk_users_email` continua sendo
a proteção definitiva em concorrência. O adaptador converte apenas essa constraint
em `EmailAlreadyExistsException`; outras falhas não são disfarçadas de duplicidade.

## Login e JWT

O login recebe `email` e `password`. E-mail inexistente e senha incorreta retornam
o mesmo `AUTH_INVALID_CREDENTIALS`/401. Um hash fictício com custo real é comparado
quando o e-mail não existe, reduzindo diferenças de tempo óbvias. Isso não é garantia
de tempo constante de toda a requisição nem elimina a indicação de e-mail existente
no endpoint de cadastro, que retorna 409 por contrato.

O JWT contém somente identificador do usuário (`sub`), `iss`, `aud`, `iat`, `exp`
e `jti` aleatório. Não inclui e-mail, nome, senha ou hash. O payload não é cifrado;
HS256 fornece autenticação/integridade por HMAC, não confidencialidade ou assinatura
assimétrica com verificação pública.

O Resource Server valida:

- Algoritmo restrito a HS256 e autenticador correspondente à chave configurada.
- Issuer `finora` e audience contendo `finora-web`.
- Subject decimal positivo dentro do intervalo de `long`.
- `iat` e `exp` obrigatórios, coerentes, validade de no máximo 15 minutos.
- Expiração, `nbf` quando fornecido e ausência de `iat` futuro; sem tolerância de relógio.

Envie somente `Authorization: Bearer <accessToken>`. Cookies e parâmetro
`access_token` não autenticam. Relógios devem estar sincronizados entre instâncias.

## Perfil e autorização

`GET /api/users/me` não recebe ID do usuário. O caso de uso resolve o subject pela
porta de identidade e lê esse usuário no banco. Parâmetros como `userId` não alteram
a identidade. Um subject válido sem usuário correspondente resulta em `USER_NOT_FOUND`/404.

Desde as etapas 4/5, contas, operações, extrato e notificações estão disponíveis
com titularidade validada pela mesma porta de identidade. Detalhes em
`nucleo-bancario.md` e `extrato-e-notificacoes.md`.

## Contrato de erro e i18n

Exemplo de entrada inválida (400):

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Existem dados inválidos na requisição.",
  "details": [{"field": "password", "message": "A senha deve ter pelo menos 12 caracteres e no máximo 72 bytes UTF-8."}]
}
```

Erros não carregam dados de sucesso, timestamps ou IDs inventados. `details` é
obrigatório em 400 e omitido quando vazio nos demais erros. Campos/códigos são em
inglês; mensagens seguem `Accept-Language: pt-BR` (padrão) ou `en`, incluindo validação.

401 fornece desafio `WWW-Authenticate: Bearer`. 405 fornece `Allow`; 429 inclui
`Retry-After`. JSON inválido/campos extras retornam 400; media type não suportado
retorna 415 e Accept incompatível retorna 406. Falha de conexão/transação indisponível
retorna 503; falha inesperada retorna 500, sem expor stack traces ou valores internos.

Actuator continua fornecendo seu formato nativo; rejeições de CORS/firewall são
tratadas pelos componentes de segurança do framework, não por controllers bancários.

O header `X-Correlation-ID` aceita apenas UUID canônico; valores ausentes/inválidos
são substituídos. O ID aparece nos headers e no MDC dos logs JSON durante a chamada,
com limpeza/restauração do contexto ao término. Não é credencial e não aparece como
metadata montada manualmente nos corpos JSON.

## Limite local de tentativas

- 10 requisições por rota de cadastro/login e endereço da conexão a cada 15 minutos.
- Inclui requisições bem-sucedidas, inválidas e de senha incorreta.
- Memória limitada a 10.000 chaves; capacidade esgotada recusa novos clientes até
  liberação da janela, em vez de crescer sem limite.
- Operação sincronizada entre threads; não confia em X-Forwarded-For enviado pelo cliente.
- Não é distribuído/persistente: reiniciar ou alternar instância reinicia/altera o limite.
- No Compose, o peer do backend é o Nginx; os clientes desse proxy compartilham o limite.
  Antes de uso externo, adotar um gateway/limiter distribuído e proxy confiável explícito.

## Configuração e sessão

`JWT_SECRET` é obrigatória: Base64 de pelo menos 32 bytes criptograficamente aleatórios.
Geração local e execução estão em `../guia-do-projeto.md`. Não há chave embutida ou
fallback de desenvolvimento no runtime. Testes usam material aleatório próprio.

Sessão stateless, sem HTTP Basic/form login/cookie. CSRF está desativado somente
porque o transporte é Bearer explícito, sem credencial automática de navegador.
CORS permite uma origem configurada e não permite credentials. Nenhuma configuração
de segurança é enviada ao bundle Angular.

Não há refresh token, logout de servidor ou revogação individual. Um token capturado
pode ser reutilizado até expirar; `jti` não é uma blacklist. Rotacionar a chave revoga
todos os tokens. Na etapa de UI, o token ficará somente em memória e recarregar a
página exigirá novo login. HTTPS é obrigatório antes de exposição fora do localhost.

## Validação

Suíte completa: `mvnw.cmd -B -ntp -P integration verify` dentro de `backend/`.
Resultados consolidados da execução final:

| Grupo | Resultado |
|---|---|
| Domínio, arquitetura, aplicação, JWT/BCrypt, erros, catálogo, correlação e filtros | 87 testes aprovados |
| PostgreSQL/Testcontainers: persistência, fundação e autenticação | 42 testes aprovados |
| Total backend | **129 aprovados, zero falhas e zero skips** |
| Regressão Angular | 10 testes aprovados; build e typecheck aprovados |
| Total de testes backend + frontend | **139 aprovados** |
| Docker | Builds aprovados; três serviços saudáveis; aplicações non-root |
| HTTP real via Nginx | Cadastro 201, login 200, perfil 200 sem hash e correlation ID propagado |

O ambiente temporário `finora-auth-validation`, seus usuários artificiais e seu
volume foram removidos ao fim da conferência. Nenhum volume do usuário foi apagado;
as credenciais aleatórias existiram apenas no processo/ambiente temporário.

Cobertura relevante:

- Casos de uso isolados com mocks somente nas portas.
- BCrypt com salt distinto, custo 12 e rejeição de senha acima de 72 bytes.
- Chave fraca/malformada, algoritmo/chave incorretos, issuer/audience/subject
  inválidos, claims ausentes, expiração, iat/nbf futuros e duração excessiva.
- Registro/login/perfil com PostgreSQL e filtros reais via MockMvc.
- Cadastros concorrentes resultando em um 201 e um 409, com apenas um usuário persistido.
- Injeção de role, JSON/e-mail/senha inválidos, identidade via query/cookie rejeitada.
- Mensagens localizadas, 429 na cadeia real e erros 406/500/503 sem informação sensível.
- Catálogo, enum, status, traduções e campos dos DTOs alinhados ao OpenAPI.
- Regressão de domínio, persistência, concorrência, health e CORS.
- Build Docker e fluxo HTTP real pelo Nginx: cadastro 201, login 200, perfil 200 sem hash.

OpenAPI validado também pelo Redocly CLI. Os avisos remanescentes de metadados são
licença ainda não definida pelo autor e URL localhost por se tratar de execução local.
Nenhuma licença ou URL de produção foi inventada para suprimir esses avisos.

Verificação pontual de supply chain: a árvore Maven confirmou Nimbus JOSE JWT
9.37.4; a consulta OSV dessa versão não reportou vulnerabilidade conhecida em
27/11/2026. Essa checagem é restrita a essa biblioteca e não substitui SCA completa
das dependências Java nem scan das imagens.

Não é auditoria adversarial ou autorização para produção. Revisão independente de
segurança é recomendada antes de exposição externa.
