# Solicitações de Atendimento — API REST

Desafio Backend SEA · **Java 21 + Spring Boot 3.3** · Gradle · PostgreSQL · Elasticsearch · JWT · AOP · Docker Compose

Monólito modular com camadas simples em cada módulo (`model` → `repository` → `service` → `web`): entidades JPA com as regras de negócio dentro, serviços orquestrando, controllers finos.

API para o ciclo de vida de uma **Solicitação de Atendimento**: o cliente preenche em 3 etapas (com rascunho que pode ser retomado), submete, e um analista da UF correspondente analisa e decide. Solicitações são indexadas no Elasticsearch para busca com filtros, e as ações críticas ficam numa trilha de auditoria via AOP.

---

## Como rodar

Pré-requisito: Docker + Docker Compose.

```bash
docker compose up --build
```

Na primeira vez leva alguns minutos (build Gradle + subida do Elasticsearch). Depois disso:

| O quê | Onde |
|---|---|
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |

**ADMIN inicial** (criado automaticamente na subida): `admin@sea.local` / `Admin@123`
(configurável por `ADMIN_EMAIL` / `ADMIN_PASSWORD`; ver [Variáveis de ambiente](#variáveis-de-ambiente)).

### Testando com o Bruno

A pasta `bruno/` é uma coleção do [Bruno] com **todas as rotas**, na
ordem de um fluxo real, cada uma com testes e uma explicação (aba *Docs*):

| Pasta | O que cobre |
|---|---|
| 01 - Autenticação | cadastro de cliente, login (cliente, segundo cliente, admin), erros de credencial e validação |
| 02 - Admin | ADMIN cria analista com coverage SP; erros de role, UF inválida e acesso por role |
| 03 - Cliente | rascunho parcial e retomado, submit incompleto (422), etapas 2 (ViaCEP) e 3, submit, edição bloqueada, dono, etapa pulada, CEP inexistente, segunda solicitação no RJ |
| 04 - Analista | busca com UF forçada (pedir RJ é ignorado), texto com erro de digitação, filtros, ordenação, detalhe fora do coverage (403), start, decide, decisão final; ADMIN rejeita a do RJ e consulta a auditoria |
| 05 - Erros gerais | 401, 403, JSON malformado, enum inválido, paginação, período invertido, UF inválida, sort inválido, id inexistente |

1. Suba a aplicação (`docker compose up --build`).
2. No Bruno: **Open Collection** → pasta `bruno/` → ambiente **local**.
3. Botão direito na coleção → **Run** (ou request por request, na ordem).

Tokens e ids passam de um request para o outro por variáveis; os e-mails ganham um sufixo com a
hora, então a coleção pode rodar várias vezes. Pela linha de comando:

```bash
npm install -g @usebruno/cli
cd bruno && bru run --env local
```

### Rodando local (sem Docker para a app)

Pré-requisito: JDK 21 (o Gradle Wrapper baixa o Gradle 8.14.3 sozinho).

```bash
docker compose up -d postgres elasticsearch
./gradlew bootRun            # Windows: gradlew.bat bootRun
```

### Comandos Gradle

| Comando | O que faz |
|---|---|
| `./gradlew build` | Compila, roda todos os testes, gera o relatório JaCoCo e **verifica a meta de cobertura** |
| `./gradlew test` | Roda os testes (o JaCoCo é gerado em seguida) |
| `./gradlew test --tests '*SolicitationTest'` | Roda uma classe de teste |
| `./gradlew jacocoTestReport` | Relatório em `build/reports/jacoco/test/html/index.html` |
| `./gradlew jacocoTestCoverageVerification` | Falha se `model` + `service` tiverem < 80% de linhas cobertas |
| `./gradlew bootJar` | Gera `build/libs/solicitations-api.jar` |

---

## Endpoints

### Auth
| Método | Rota | Quem | Descrição |
|---|---|---|---|
| POST | `/auth/register` | público | Cadastro — **sempre cria CLIENT** (o perfil nunca vem do request) |
| POST | `/auth/login` | público | Retorna JWT (`accessToken`, `expiresIn`, `role`) |

### Cliente (`ROLE_CLIENT`, só as próprias solicitações)
| Método | Rota | Descrição |
|---|---|---|
| POST | `/solicitations` | Cria rascunho (DRAFT) com a etapa 1 (pode ser parcial) |
| GET | `/solicitations/{id}` | Detalhe com `currentStep`, `readyToSubmit` e `pendingIssues` (para continuar o rascunho de onde parou) |
| PUT | `/solicitations/{id}/basic-data` | Etapa 1 — dados básicos |
| PUT | `/solicitations/{id}/address` | Etapa 2 — CEP (ViaCEP) + número/complemento |
| PUT | `/solicitations/{id}/confirmation` | Etapa 3 — prioridade, data, valor, termos |
| POST | `/solicitations/{id}/submit` | Submit com validação completa — só o dono, só em DRAFT |

### Analista (`ROLE_ANALYST` restrito ao coverage; `ROLE_ADMIN` irrestrito)
| Método | Rota | Descrição |
|---|---|---|
| GET | `/analyst/solicitations/search` | Busca no Elasticsearch: `q, status, serviceType, priority, state, dateFrom, dateTo, page, size, sort` → `Page` do Spring (`content`, `totalElements`, `totalPages`, `number`, `size`...) |
| GET | `/analyst/solicitations/{id}` | Só se a UF estiver no coverage do analista |
| POST | `/analyst/solicitations/{id}/start` | SUBMITTED → IN_REVIEW (opcional) |
| POST | `/analyst/solicitations/{id}/decide` | `{"decision":"APPROVE|REJECT","comment":"10..1000 chars"}` |

### Admin (`ROLE_ADMIN`)
| Método | Rota | Descrição |
|---|---|---|
| POST | `/admin/users` | Cria ANALYST ou ADMIN; as UFs do analista vão em `coverageUfs` |
| GET | `/admin/audit-logs` | Trilha de auditoria, mais recentes primeiro. Filtros opcionais: `action`, `targetId`; `page`, `size` |

A trilha de auditoria fica na tabela `audit_logs` do PostgreSQL.

---

## Regras de negócio implementadas

**Etapas e rascunho**
- Cada etapa é um `PUT` independente; campos podem ser enviados parcialmente. O que vem no request é validado no **formato** (Bean Validation, com trim); a **obrigatoriedade** é verificada para concluir a etapa.
- `currentStep` = primeira etapa incompleta (1, 2, 3) ou **4** quando todas estão completas (pronta para submit). Ele é sempre recalculado a partir dos dados, então "continuar de onde parou" é só ler a solicitação.
- **Não é possível pular etapas**: preencher a etapa N exige as anteriores completas (`409 STEP_LOCKED`).
- Só é possível editar em **DRAFT** (`409 SOLICITATION_NOT_EDITABLE`).
- Toda resposta em DRAFT traz `pendingIssues` (`field`, `message`, `step`) — o cliente sabe exatamente o que falta.

**Etapa 2 / ViaCEP**
- Rua, bairro, cidade e **UF vêm sempre do ViaCEP**, nunca do cliente. Isso importa porque a UF é a base do controle de acesso dos analistas — o cliente não consegue "escolher" a UF.
- CEP inexistente → `422 CEP_NOT_FOUND`; ViaCEP fora/timeout (3s) → `503 CEP_SERVICE_UNAVAILABLE`. Nos dois casos nada é alterado e a etapa 2 não conclui.
- `number`: 1 a 20 caracteres, aceita `12A`, `S/N`; `complement` opcional.

**Etapa 3**
- `priority` LOW/MEDIUM/HIGH; `preferredDate` não pode estar no passado (revalidada no submit, pois um rascunho antigo pode "vencer"); `estimatedValue ≥ 0`; `termsAccepted = true`; **HIGH ⇒ estimatedValue ≥ 100**.

**Submit** — validação completa de todas as etapas. Falha → `422 SUBMISSION_INCOMPLETE` com a lista de campos e etapas pendentes:

```json
{
  "timestamp": "2026-11-27T20:10:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "code": "SUBMISSION_INCOMPLETE",
  "message": "A solicitação não pode ser submetida. Etapas com pendências: 2, 3.",
  "path": "/solicitations/7b1c.../submit",
  "errors": [
    { "field": "cep", "message": "CEP é obrigatório.", "step": 2 },
    { "field": "estimatedValue", "message": "Para prioridade HIGH o valor estimado deve ser maior ou igual a 100.", "step": 3 },
    { "field": "termsAccepted", "message": "É necessário aceitar os termos.", "step": 3 }
  ]
}
```

**Fluxo de status** — `DRAFT → SUBMITTED → IN_REVIEW → APPROVED | REJECTED`, implementado como máquina de estados no enum (`SolicitationStatus.canTransitionTo`). `IN_REVIEW` é opcional: é possível decidir direto de SUBMITTED. Status finais são imutáveis. Se um analista iniciou a análise, outro analista não pode decidir (`409`), mas o ADMIN pode.

---



## Busca (Elasticsearch)

- **Índice `solicitations`**, mapeado por `SolicitationDocument`. Texto livre usa o analisador `brazilian` (stemming e stopwords em português); título e cidade têm subcampo `keyword` para ordenação.
- `q` → `multi_match` com `fuzziness: AUTO` sobre título (peso 3), cidade (2), descrição e bairro — tolera erros de digitação (`paulsta` encontra *Paulista*).
- Filtros exatos (`status`, `serviceType`, `priority`, UFs, intervalo de `createdAt`) vão em `bool.filter`: não afetam o score e são cacheáveis.
- `sort=campo,direcao` com allowlist (`createdAt, submittedAt, updatedAt, priority, estimatedValue, preferredDate, title`). `priority` ordena por um `priorityRank` numérico (LOW < MEDIUM < HIGH), não alfabeticamente. Sem `sort`: relevância quando há `q`, senão mais recentes primeiro.
- **Regra x tecnologia**: o escopo de UF vem da `SolicitationAccessPolicy` (regra de negócio, testada isoladamente); o `SolicitationSearchService` valida filtros e ordenação (`SearchSort`) e monta a consulta do Elasticsearch.
- **Consistência**: o PostgreSQL é a fonte da verdade. Os serviços publicam um `SolicitationChangedEvent` e o `SolicitationIndexer` indexa **após o commit** (`@TransactionalEventListener(AFTER_COMMIT)`) — nunca se indexa um estado que sofreu rollback. Indexamos ao criar, ao salvar cada etapa, no submit, no start e na decisão. Se o Elasticsearch estiver fora, a operação de negócio não falha: o erro é logado e o documento é atualizado de novo na próxima alteração da solicitação.

---

## Auditoria (AOP)

Métodos de serviço anotados com `@Audit` são interceptados pelo `AuditAspect`:

```java
@Audit(action = "SOLICITATION_SUBMIT", targetType = "SOLICITATION", targetId = "#id")
public SolicitationResponse submit(AuthenticatedUser user, UUID id) { ... }
```

- Registra ator (id + role do JWT), ação, alvo (expressão **SpEL** sobre os parâmetros ou `#result`), resultado `SUCCESS/FAILURE`, código do erro e duração.
- Grava na tabela `audit_logs` **depois** que a transação de negócio terminou (o aspecto roda por fora dela): tentativas que falham (ex.: submit incompleto) continuam registradas mesmo com rollback do negócio.
- O aspecto roda **por fora** da transação de negócio (`@Order(HIGHEST_PRECEDENCE)`), então um SUCCESS só é registrado depois do commit.
- Falha na auditoria nunca derruba a operação de negócio.
- Ações auditadas: `USER_REGISTER`, `ADMIN_CREATE_USER`, `SOLICITATION_CREATE`, `SOLICITATION_SUBMIT`, `SOLICITATION_START_REVIEW`, `SOLICITATION_DECIDE`.
- Consulta: o ADMIN lista a trilha em `GET /admin/audit-logs` (ex.: `?targetId=<id da solicitação>` mostra o histórico dela). Também dá para ver direto na tabela ou no log da aplicação (linhas `audit action=...`).

---

## Erros

Todas as respostas de erro têm o mesmo formato (`ApiError`): `timestamp, status, error, code, message, path, errors[]`.

| Status | Quando | Exemplos de `code` |
|---|---|---|
| 400 | Formato inválido | `VALIDATION_ERROR`, `MALFORMED_REQUEST`, `INVALID_PARAMETER`, `INVALID_SORT_FIELD`, `INVALID_SORT_DIRECTION`, `INVALID_DATE_RANGE`, `INVALID_UF`, `INVALID_COVERAGE`, `ANALYST_COVERAGE_REQUIRED`, `INVALID_ROLE` |
| 401 | Sem token / token inválido / credenciais | `UNAUTHORIZED`, `INVALID_CREDENTIALS`, `TOKEN_USER_NOT_FOUND` |
| 403 | Role ou coverage | `ACCESS_DENIED`, `REVIEW_NOT_ALLOWED`, `UF_OUT_OF_COVERAGE` |
| 404 | Inexistente ou de outro cliente | `SOLICITATION_NOT_FOUND`, `NOT_FOUND` (rota) |
| 409 | Estado não permite a operação | `STEP_LOCKED`, `SOLICITATION_NOT_EDITABLE`, `INVALID_STATUS_TRANSITION`, `REVIEW_ASSIGNED_TO_ANOTHER_ANALYST`, `COVERAGE_ONLY_FOR_ANALYSTS`, `EMAIL_ALREADY_REGISTERED`, `CONCURRENT_MODIFICATION` |
| 422 | Regra de negócio sobre o conteúdo | `SUBMISSION_INCOMPLETE`, `CEP_NOT_FOUND` |
| 503 | Dependência externa | `CEP_SERVICE_UNAVAILABLE` |

**Catálogo de erros.** Nenhum `throw` escreve código ou mensagem à mão: o enum `ErrorCode` reúne, em cada constante, **código + status HTTP + mensagem**, agrupados por assunto (requisição, autenticação, identity, solicitation). Modelos e serviços lançam sempre a mesma `BusinessException`, e o `GlobalExceptionHandler` só copia status e mensagem para o JSON. O mesmo handler também responde os 401/403 dos filtros do Spring Security, então todo erro da API sai de uma classe só.

```java
throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED);
throw new BusinessException(ErrorCode.STEP_LOCKED, currentStep, step); // "Conclua a etapa %d antes de preencher a etapa %d."
```

Enum inválido informa os valores aceitos (ex.: `Valor 'URGENT' inválido. Aceitos: LOW, MEDIUM, HIGH`). Concorrência é tratada com **lock otimista** (`@Version`).

---

## Arquitetura

**Monólito modular** (um único módulo Gradle) organizado por assunto, com **camadas simples** dentro de cada módulo. Como o desafio não pede evolução futura nem troca de tecnologia, evitei portas/adapters.

```
com.sea.solicitations
├── shared/                         comum aos módulos
│   ├── error/                      ErrorCode (catálogo), BusinessException, FieldIssue, ApiError,
│   │                               GlobalExceptionHandler (todo JSON de erro, inclusive 401/403)
│   ├── security/                   Role, AuthenticatedUser, @CurrentUser, SecurityConfig (JWT)
│   ├── config/                     Clock, OpenAPI
│   └── BrazilianStates
├── identity/                       usuários, cadastro, login, criação de analistas
│   ├── model/                      User (@Entity)
│   ├── repository/                 UserRepository (Spring Data)
│   ├── service/                    AuthService, AdminUserService
│   ├── security/                   TokenService (JWT), CurrentUserArgumentResolver
│   ├── config/                     AdminBootstrap (ADMIN inicial)
│   └── web/                        AuthController, AdminUserController, dto/request, dto/response
├── solicitation/                   núcleo do negócio
│   ├── model/                      Solicitation (@Entity com as regras), BasicData, Address, Confirmation,
│   │                               Review, SolicitationRules, SolicitationStatus…
│   ├── repository/                 SolicitationRepository (Spring Data)
│   ├── service/                    ClientSolicitationService, AnalystSolicitationService,
│   │                               SolicitationAccessPolicy, SearchScope, SolicitationChangedEvent
│   ├── search/                     SolicitationSearchService, SearchSort, SearchFilter, SolicitationSummary,
│   │                               SolicitationDocument, SolicitationIndexer (Elasticsearch)
│   ├── cep/                        CepClient + ViaCepClient
│   └── web/                        controllers + DTOs
└── audit/                          @Audit + aspecto + tabela audit_logs
```

**Como as camadas conversam:** `web` (controllers + DTOs) → `service` (regras de orquestração, permissões, transações) → `model` (regras de negócio da entidade) e `repository`. `search` e `cep` são integrações técnicas usadas pelos serviços.

**Decisões de simplicidade**
- **Entidade = modelo rico**: `Solicitation` e `User` são `@Entity` sem setters; mudanças só por métodos com intenção (`updateAddress`, `submit`, `startReview`, `decide`). Cada etapa é um objeto de valor `@Embeddable` (`BasicData`, `Address`, `Confirmation`, `Review`) gravado nas colunas da própria tabela `solicitations`, e o `Review` sabe se iniciar e se decidir.
- **Repositórios enxutos**: estendem `Repository` (não `JpaRepository`) e declaram só os métodos usados (`save`, `findById`…). Com poucos métodos, os mocks dos testes também ficam simples.
- **Uma interface só, onde há serviço externo**: `CepClient` (implementada pelo `ViaCepClient`), para testar sem rede.
- **Uma exceção de negócio** (`BusinessException`) com um catálogo único de erros (`ErrorCode`).

**Princípios aplicados**
- **DRY**: `SolicitationRules` é a única fonte das regras de completude (currentStep, pendências e submit); `SearchFilter` valida UF e período na construção; `SolicitationAccessPolicy` concentra "quem vê o quê" (detalhe, ações e busca).
- **SRP**: cada serviço cuida de um perfil (cliente, analista); busca, CEP, token e auditoria em classes próprias; tradução para HTTP só no `GlobalExceptionHandler`.
---

## Testes

```bash
./gradlew test       # ou ./gradlew build para incluir a verificação de cobertura
```

A estratégia prioriza as regras de negócio. Modelos e serviços são testados **sem Spring e sem banco**: repositórios, cliente de CEP, `PasswordEncoder` e publicador de eventos são *mocks* do Mockito. No teste de integração, o Mockito também troca o cliente de CEP num contexto Spring real.

| Teste | Cobre |
|---|---|---|
| `SolicitationTest` |  Progressão/bloqueio de etapas, regras de cada etapa, HIGH ≥ 100, data revalidada no submit, máquina de estados, analista vs ADMIN |
| `UserTest` |  Normalização de e-mail, coverage obrigatório para ANALYST e proibido para os outros, UFs inválidas |
| `ErrorCatalogTest` |  Todo código de erro tem status e mensagem; mensagens com argumentos |
| `ClientSolicitationServiceTest` |  Pré-preenchimento pelo CEP, CEP inexistente/serviço fora não alteram o rascunho, etapa bloqueada não chama o CEP, dono, submit incompleto, eventos de indexação |
| `AnalystSolicitationServiceTest` |  Coverage (403), rascunho invisível (404), ADMIN irrestrito, cliente sem acesso |
| `SolicitationAccessPolicyTest` |  Coverage no detalhe/ações e **filtro de UF forçado na busca** (UF do coverage restringe, UF de fora é ignorada, rascunhos ocultos, ADMIN irrestrito) |
| `SearchSortTest` / `SearchFilterTest` |  Ordenação padrão e allowlist de campos/direção; UF normalizada e período não invertido |
| `AuthServiceTest` / `AdminUserServiceTest` |  Cadastro sempre CLIENT, login sem enumeração de e-mails, usuário carregado do banco com o coverage, ADMIN inicial idempotente |
| `SolicitationPersistenceTest` |  Etapas `@Embeddable` gravam e voltam iguais, etapa vazia volta como `EMPTY`, `@Version` barra gravação concorrente |
| `SolicitationFlowIntegrationTest`  | Fluxo HTTP completo com JWT, coverage, busca com UF forçada e texto com erro de digitação, start/decide, auditoria, 401 |

Os testes de persistência e de integração precisam de Docker e são **ignorados automaticamente** sem ele (`@Testcontainers(disabledWithoutDocker = true)`).

### Cobertura (JaCoCo)

A meta de **≥ 80% de linhas** é verificada pelo `./gradlew check` sobre os pacotes `**/model/**` e `**/service/**` — onde estão as regras de negócio. Controllers, busca, CEP e JWT são cobertos pelo teste de integração, sem testes artificiais só para subir o número.

Cobertura medida dos testes unitários (sem o teste de integração):

| Pacote | Linhas | Branches |
|---|---|---|
| `solicitation.model` | 97,1% (168/173) | 83,3% (75/90) |
| `solicitation.service` | 98,6% (72/73) | 100% (24/24) |
| `identity.model` | 94,1% (32/34) | 92,9% (13/14) |
| `identity.service` | 100% (31/31) | 100% (8/8) |
| **Total model + service** | **97,4% (303/311)** | **88,2% (120/136)** |

---

## Extras implementados

- **Tabela `audit_logs`**, preenchida pelo aspecto `@Audit`.
- **OpenAPI/Swagger** com autenticação Bearer (botão *Authorize*).


## Decisões e trade-offs

- **Camadas simples em vez de hexagonal**: o desafio não pede evolução nem troca de tecnologia, então portas/adapters e entidades de persistência separadas só adicionariam classes. Se o projeto crescesse, o primeiro passo seria isolar `search` e `cep` atrás de interfaces.
- **404 (e não 403) para solicitação de outro cliente**: evita enumeração de ids. Já para o analista fora do coverage uso **403**, porque o recurso é da área dele e a negativa é por escopo, conforme o enunciado.
- **Indexação síncrona pós-commit**: simples e suficiente para o escopo; uma falha do ES só é corrigida na próxima alteração da solicitação.
- **Filtro de coverage decidido num lugar só, o que poderia ser feito com `Specification`**: a cada request o usuário logado é recarregado do banco (com as UFs dele) e a `SolicitationAccessPolicy` decide o escopo (ADMIN vê tudo; ANALYST só as UFs do coverage, sem rascunhos, e um `state` fora do coverage é ignorado). Esse escopo (`SearchScope`) vira um `terms` do Elasticsearch. Uma `Specification` do JPA faria o mesmo filtro, mas gera `WHERE` no PostgreSQL, usar as duas espalharia a regra "quem vê o quê" em dois lugares. Em uma listagem feita no PostgreSQL.
- **UFs do usuário lidas do banco, não do JWT**: custa uma consulta por id a cada request, mas uma mudança de coverage vale na hora. Com as UFs no token, o coverage antigo valeria até o token expirar.


## Variáveis de ambiente

| Variável | Padrão | Descrição |
|---|---|---|
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/solicitations` / `sea` / `sea` | PostgreSQL |
| `ELASTICSEARCH_URIS` | `http://localhost:9200` | Elasticsearch |
| `JWT_SECRET` | chave aleatória de 64 caracteres (só para avaliação) | Segredo HS256, **mínimo de 32 bytes**. Fora da avaliação, gere outro (`openssl rand -base64 48`) e passe por variável de ambiente |
| `JWT_TTL` | `PT2H` | Validade do token |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | `admin@sea.local` / `Admin@123` | ADMIN criado na primeira subida |
| `VIACEP_URL` | `https://viacep.com.br/ws` | Base do ViaCEP |
