# Solicitações de Atendimento API REST

Desafio Backend SEA · **Java 21 + Spring Boot 3.3** · Gradle · PostgreSQL · Elasticsearch · JWT · AOP · Docker Compose

Monólito em camadas (`api` → `application` → `domain`, com `infrastructure` para banco, busca, CEP e segurança): entidades JPA com as regras de negócio dentro, serviços orquestrando, controllers finos.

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
- Cada etapa é um `PUT` independente; campos podem ser enviados parcialmente. Cada regra é validada **num lugar só**: tamanho, formato e valor mínimo ficam no DTO (Bean Validation, com trim), e o domínio (`SolicitationRules`) confere só a **obrigatoriedade** para concluir a etapa e as regras que envolvem mais de um campo, como HIGH ⇒ valor ≥ 100.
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
  "message": "The solicitation cannot be submitted. Steps with pending issues: 2, 3.",
  "path": "/solicitations/7b1c.../submit",
  "errors": [
    { "field": "cep", "message": "CEP is required.", "step": 2 },
    { "field": "estimatedValue", "message": "For HIGH priority the estimated value must be at least 100.", "step": 3 },
    { "field": "termsAccepted", "message": "The terms must be accepted.", "step": 3 }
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
public Solicitation submit(AuthenticatedUser user, UUID id) { ... }
```

- Registra ator (id + role do JWT), ação, alvo (expressão **SpEL** sobre os parâmetros ou `#result`), resultado `SUCCESS/FAILURE`, código do erro e duração.
- O aspecto roda **por fora** da transação de negócio (`@Order(HIGHEST_PRECEDENCE)`) e grava em `audit_logs` numa transação própria: um SUCCESS só é registrado depois do commit, e tentativas que falham (ex.: submit incompleto) continuam registradas mesmo com rollback do negócio.
- O pointcut é `@Around("@annotation(Audit)")` e a anotação é lida da assinatura do método. Recebê-la como parâmetro do advice (`@annotation(audit)`) não funciona com `HIGHEST_PRECEDENCE`: o aspecto roda antes do interceptor do Spring que faz esse vínculo, e toda rota auditada respondia 500.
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

**Catálogo de erros.** Nenhum `throw` escreve código ou mensagem à mão: o enum `ErrorCode` reúne, em cada constante, **código + status HTTP + mensagem**, agrupados por assunto (requisição, autenticação, usuários, solicitação). Modelos e serviços lançam sempre a mesma `BusinessException`, e o `GlobalExceptionHandler` só copia status e mensagem para o JSON. O mesmo handler também responde os 401/403 dos filtros do Spring Security, então todo erro da API sai de uma classe só. As mensagens são em inglês, como os nomes dos campos e os códigos.

```java
throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED);
throw new BusinessException(ErrorCode.STEP_LOCKED, currentStep, step); // "Complete step %d before filling in step %d."
```

Enum inválido informa os valores aceitos (ex.: `Valor 'URGENT' inválido. Aceitos: LOW, MEDIUM, HIGH`). Concorrência é tratada com **lock otimista** (`@Version`).

---

## Arquitetura

**Monólito em camadas** (um único módulo Gradle). Cada pacote de primeiro nível é uma camada, e a dependência vai sempre para dentro: `api` usa `application`, que usa `domain`; `infrastructure` fornece o que é técnico (Spring Data, Elasticsearch, ViaCEP, JWT, AOP).

```
com.sea.solicitations
├── api/                            entrada HTTP
│   ├── controller/                 Auth, AdminUser, ClientSolicitation, AnalystSolicitation, AuditLog
│   ├── dto/request, dto/response   records com Bean Validation; a entidade nunca sai na resposta
│   ├── error/                      GlobalExceptionHandler (todo JSON de erro, inclusive 401/403), ApiError
│   └── security/                   @CurrentUser + CurrentUserArgumentResolver (usuário recarregado do banco)
├── application/                    casos de uso
│   ├── service/                    AuthService, AdminUserService, ClientSolicitationService,
│   │                               AnalystSolicitationService, SolicitationAccessPolicy ("quem vê o quê")
│   ├── search/                     SearchFilter, SearchSort, SearchScope (parâmetros e escopo da busca)
│   ├── event/                      SolicitationChangedEvent
│   └── security/                   AuthenticatedUser (quem executa o caso de uso)
├── domain/                         regras de negócio
│   ├── solicitation/               Solicitation (@Entity com as regras), BasicData, Address, Confirmation,
│   │                               Review, SolicitationRules, SolicitationStatus, Priority, ServiceType, Decision
│   ├── user/                       User (@Entity), Role
│   ├── audit/                      AuditLog (@Entity)
│   ├── exception/                  ErrorCode (catálogo), BusinessException, FieldIssue
│   └── BrazilianStates
└── infrastructure/                 detalhes técnicos
    ├── persistence/                SolicitationRepository, UserRepository, AuditLogRepository (Spring Data)
    ├── search/                     SolicitationSearchService, SolicitationDocument, SolicitationIndexer,
    │                               SolicitationSummary (Elasticsearch)
    ├── cep/                        CepClient + ViaCepClient
    ├── security/                   SecurityConfig, TokenService, JwtProperties (JWT)
    ├── audit/                      @Audit + AuditAspect
    └── config/                     Clock, OpenAPI, AdminBootstrap (ADMIN inicial)
```

**Como as camadas conversam:** o controller recebe e valida o DTO, chama um serviço de `application` (permissões, transação, orquestração), que usa a entidade de `domain` para as regras e os repositórios de `infrastructure` para gravar. A busca vai do controller ao `SolicitationSearchService`, que monta a consulta do Elasticsearch a partir do escopo decidido pela `SolicitationAccessPolicy`.

**Decisões de simplicidade**
- **Entidade = modelo rico**: `Solicitation` e `User` são `@Entity` sem setters; mudanças só por métodos com intenção (`updateAddress`, `submit`, `startReview`, `decide`). Cada etapa é um objeto de valor `@Embeddable` (`BasicData`, `Address`, `Confirmation`, `Review`) gravado nas colunas da própria tabela `solicitations`, e o `Review` sabe se iniciar e se decidir.
- **Repositórios enxutos**: estendem `Repository` (não `JpaRepository`) e declaram só os métodos usados (`save`, `findById`…). Com poucos métodos, os mocks dos testes também ficam simples.
- **Uma interface só, onde há serviço externo**: `CepClient` (implementada pelo `ViaCepClient`), para testar sem rede.
- **Uma exceção de negócio** (`BusinessException`) com um catálogo único de erros (`ErrorCode`).
- **Lombok com limite**: `@Getter` e `@NoArgsConstructor` nas entidades, `@RequiredArgsConstructor` nos serviços, controllers e componentes. Nada de `@Data` ou `@Setter` nas entidades: o modelo continua sem setters e sem `equals`/`hashCode` com todos os campos (que dá problema com o Hibernate). DTOs e objetos de valor são `record`.
- **Código sem comentários**: nomes de classes, métodos e testes dizem o que fazem; a documentação da API fica nas anotações do Swagger (`@Operation`, `@Parameter`, `@Schema`).

**Princípios aplicados**
- **DRY**: `SolicitationRules` é a única fonte das regras de completude (currentStep, pendências e submit); `SearchFilter` valida UF e período na construção; `SolicitationAccessPolicy` concentra "quem vê o quê" (detalhe, ações e busca).
- **SOLID**:
  - **S (responsabilidade única)**: cada serviço cuida de um perfil (cliente, analista); `SolicitationAccessPolicy` só decide "quem vê o quê"; busca, indexação, CEP, token e auditoria em classes próprias; tradução para HTTP só no `GlobalExceptionHandler`.
  - **O (aberto/fechado)**: auditar uma ação nova é só anotar o método com `@Audit`, sem mexer no `AuditAspect`; um erro novo é uma constante no `ErrorCode`, sem mexer no handler; reagir a mudanças na solicitação é criar outro ouvinte do `SolicitationChangedEvent`, sem mexer no serviço que publica.
  - **L (substituição de Liskov)**: o `ViaCepClient` e o mock dos testes cumprem o mesmo contrato do `CepClient` (devolvem o endereço ou lançam `CEP_NOT_FOUND`/`CEP_SERVICE_UNAVAILABLE`), e o serviço funciona igual com qualquer um. É o princípio menos presente, porque o projeto evita herança.
  - **I (segregação de interfaces)**: repositórios estendem `Repository` e declaram só os métodos usados, em vez de herdar os do `JpaRepository`; `CepClient` tem um método só.
  - **D (inversão de dependência)**: o serviço depende da interface `CepClient`, não do cliente HTTP; dependências chegam pelo construtor; o serviço não conhece o Elasticsearch, só publica um evento. Limite consciente: os serviços usam os repositórios do Spring Data direto, sem uma interface própria do domínio no meio.

---

## Testes

```bash
./gradlew test       # ou ./gradlew build para incluir a verificação de cobertura
```

A estratégia prioriza as regras de negócio. As camadas `domain` e `application` são testadas **sem Spring e sem banco**: repositórios, cliente de CEP, `PasswordEncoder` e publicador de eventos são *mocks* do Mockito. No teste de integração, o Mockito também troca o cliente de CEP num contexto Spring real.

São **73 testes**: 69 unitários, 3 de persistência e 1 de integração. Todos seguem o padrão `should_ExpectedBehavior_When_StateUnderTest`, por exemplo `should_RejectSubmitWithIssuesPerStep_When_StepsAreMissing`.

| Teste | Cobre |
|---|---|
| `SolicitationTest` | Progressão/bloqueio de etapas, regras de cada etapa, HIGH ≥ 100, data revalidada no submit, máquina de estados, analista vs ADMIN |
| `UserTest` | Normalização de e-mail, coverage obrigatório para ANALYST e proibido para os outros, UFs inválidas |
| `ErrorCatalogTest` | Todo código de erro tem status e mensagem; mensagens com argumentos |
| `ClientSolicitationServiceTest` | Pré-preenchimento pelo CEP, CEP inexistente/serviço fora não alteram o rascunho, etapa bloqueada não chama o CEP, dono, submit incompleto, eventos de indexação |
| `AnalystSolicitationServiceTest` | Coverage (403), rascunho invisível (404), ADMIN irrestrito, cliente sem acesso |
| `SolicitationAccessPolicyTest` | Coverage no detalhe/ações e **filtro de UF forçado na busca** (UF do coverage restringe, UF de fora é ignorada, rascunhos ocultos, ADMIN irrestrito) |
| `SearchSortTest` / `SearchFilterTest` | Ordenação padrão e allowlist de campos/direção; UF normalizada e período não invertido |
| `AuthServiceTest` / `AdminUserServiceTest` | Cadastro sempre CLIENT, login sem enumeração de e-mails, usuário carregado do banco com o coverage, ADMIN inicial idempotente |
| `SolicitationPersistenceTest` | Etapas `@Embeddable` gravam e voltam iguais, etapa vazia volta como `EMPTY`, `@Version` barra gravação concorrente |
| `SolicitationFlowIntegrationTest` | Fluxo HTTP completo com JWT, coverage, busca com UF forçada e texto com erro de digitação, start/decide, auditoria, 401 |

Os testes de persistência e de integração precisam de Docker e são **ignorados automaticamente** sem ele (`@Testcontainers(disabledWithoutDocker = true)`). O `build.gradle` fixa o Testcontainers na versão 1.21.4: a que vem com o Spring Boot 3.3.5 não conversa com o Docker 29+, e os testes eram pulados como se não houvesse Docker.

### Cobertura (JaCoCo)

A meta de **≥ 80% de linhas** é verificada pelo `./gradlew check` sobre as camadas `domain` e `application` — onde estão as regras de negócio. O `lombok.config` marca o código gerado pelo Lombok com `@Generated`, e o JaCoCo o ignora. Controllers, busca, CEP e JWT são cobertos pelo teste de integração, sem testes artificiais só para subir o número.

Cobertura medida com os 73 testes (unitários, persistência e integração):

| Camada | Linhas | Branches |
|---|---|---|
| `domain` | 99,6% (258/259) | 88,2% (97/110) |
| `application` | 100% (135/135) | 94,6% (70/74) |
| **Total** | **99,7% (393/394)** | **90,8% (167/184)** |

---

## Extras implementados

- **Tabela `audit_logs`**, preenchida pelo aspecto `@Audit`.
- **OpenAPI/Swagger** com autenticação Bearer (botão *Authorize*).


## Decisões e trade-offs

- **Camadas (`api` / `application` / `domain` / `infrastructure`) em vez de hexagonal**: é a organização que qualquer pessoa reconhece num projeto Spring. Por pragmatismo, as entidades JPA são o próprio modelo de domínio e os serviços usam os repositórios do Spring Data direto; separar entidade de persistência e entidade de domínio, e colocar portas entre `application` e `infrastructure`, dobraria as classes sem ganho para este escopo. Se o projeto crescesse, esse seria o próximo passo.
- **404 (e não 403) para solicitação de outro cliente**: evita enumeração de ids. Já para o analista fora do coverage uso **403**, porque o recurso é da área dele e a negativa é por escopo, conforme o enunciado.
- **Indexação síncrona pós-commit**: simples e suficiente para o escopo; uma falha do ES só é corrigida na próxima alteração da solicitação.
- **Filtro de coverage decidido num lugar só, o que poderia ser feito com `Specification`**: a cada request o usuário logado é recarregado do banco (com as UFs dele) e a `SolicitationAccessPolicy` decide o escopo (ADMIN vê tudo; ANALYST só as UFs do coverage, sem rascunhos, e um `state` fora do coverage é ignorado). Esse escopo (`SearchScope`) vira um `terms` do Elasticsearch. Uma `Specification` do JPA faria o mesmo filtro, mas gera `WHERE` no PostgreSQL, usar as duas espalharia a regra "quem vê o quê" em dois lugares. Em uma listagem feita no PostgreSQL, a `Specification` seria a escolha natural.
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
