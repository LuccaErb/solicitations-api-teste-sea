package com.sea.solicitations;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.sea.solicitations.solicitation.cep.CepClient;
import com.sea.solicitations.solicitation.cep.CepClient.CepAddress;

/**
 * Teste de integração ponta a ponta (Spring Boot Test + Testcontainers) com PostgreSQL e
 * Elasticsearch reais, passando por todas as camadas (web, JPA, Elasticsearch, JWT, AOP).
 * Cobre: cadastro/login JWT, as 3 etapas, submit, dono, coverage por UF, filtro de UF forçado
 * na busca, start/decide e auditoria. Só o cliente de CEP é mockado (serviço externo).
 * É ignorado automaticamente em máquinas sem Docker.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class SolicitationFlowIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static final GenericContainer<?> ELASTIC = new GenericContainer<>("docker.elastic.co/elasticsearch/elasticsearch:8.13.4")
            .withEnv("discovery.type", "single-node")
            .withEnv("xpack.security.enabled", "false")
            .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m")
            .withExposedPorts(9200)
            .waitingFor(Wait.forHttp("/_cluster/health").forPort(9200).forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(3)));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.elasticsearch.uris", () -> "http://" + ELASTIC.getHost() + ":" + ELASTIC.getMappedPort(9200));
        registry.add("app.bootstrap.admin.email", () -> "admin@sea.local");
        registry.add("app.bootstrap.admin.password", () -> "Admin@123");
    }

    @MockBean
    CepClient cepLookup;

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void fullLifecycleRespectsOwnershipCoverageAndForcedUfFilter() throws Exception {
        stubCepLookups();
        String client = registerAndLogin("Cliente Um", "cliente1@test.com");
        String otherClient = registerAndLogin("Cliente Dois", "cliente2@test.com");

        String spId = draftCanBeResumedAndSubmitValidatesEverything(client);
        String rjId = createAndSubmit(client, "Manutenção elétrica no Centro do Rio", "20040002");
        onlyTheOwnerAndTheRightRoleSeeTheSolicitation(spId, client, otherClient);

        String admin = login("admin@sea.local", "Admin@123");
        String analyst = adminCreatesAnalystCoveringSp(admin);
        analystOnlyReviewsUfsInCoverage(analyst, spId, rjId);
        searchForcesTheAnalystCoverage(analyst, spId);
        searchCombinesTextAndFiltersAndAdminSeesAllUfs(analyst, admin);

        analystStartsAndValidatesTheDecision(analyst, spId);
        approvedSolicitationCannotChangeAgain(analyst, spId);
        adminSeesTheAuditTrailOfTheSolicitation(admin, analyst, spId);
        requestWithoutTokenGetsStandardJson401(spId);
    }

    private void stubCepLookups() {
        when(cepLookup.lookup("01310100"))
                .thenReturn(new CepAddress("01310100", "Avenida Paulista", "Bela Vista", "São Paulo", "SP"));
        when(cepLookup.lookup("20040002"))
                .thenReturn(new CepAddress("20040002", "Rua da Assembleia", "Centro", "Rio de Janeiro", "RJ"));
    }

    private String draftCanBeResumedAndSubmitValidatesEverything(String client) throws Exception {
        String spId = createDraft(client, "Instalação de rede na Paulista");
        mvc.perform(auth(get("/solicitations/" + spId), client))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStep").value(2))
                .andExpect(jsonPath("$.readyToSubmit").value(false));

        // submit incompleto → 422 com campos e etapas
        mvc.perform(auth(post("/solicitations/" + spId + "/submit"), client))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SUBMISSION_INCOMPLETE"))
                .andExpect(jsonPath("$.errors[?(@.field == 'cep')].step").value(2))
                .andExpect(jsonPath("$.errors[?(@.field == 'termsAccepted')].step").value(3));

        completeAndSubmit(client, spId, "01310-100");
        return spId;
    }

    private void onlyTheOwnerAndTheRightRoleSeeTheSolicitation(String spId, String client, String otherClient)
            throws Exception {
        mvc.perform(auth(get("/solicitations/" + spId), otherClient)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/analyst/solicitations/" + spId), client)).andExpect(status().isForbidden());
    }

    private String adminCreatesAnalystCoveringSp(String admin) throws Exception {
        mvc.perform(auth(post("/admin/users"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "name", "Ana Analista", "email", "ana@sea.local", "password", "Senha@123",
                                "role", "ANALYST", "coverageUfs", List.of("sp")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coverageUfs[0]").value("SP"));
        String analyst = login("ana@sea.local", "Senha@123");

        // somente ADMIN cria analistas
        mvc.perform(auth(post("/admin/users"), analyst).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        return analyst;
    }

    private void analystOnlyReviewsUfsInCoverage(String analyst, String spId, String rjId) throws Exception {
        mvc.perform(auth(get("/analyst/solicitations/" + spId), analyst)).andExpect(status().isOk());
        mvc.perform(auth(get("/analyst/solicitations/" + rjId), analyst))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("UF_OUT_OF_COVERAGE"));
    }

    private void searchForcesTheAnalystCoverage(String analyst, String spId) throws Exception {
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                mvc.perform(auth(get("/analyst/solicitations/search"), analyst))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.totalElements").value(1))
                        .andExpect(jsonPath("$.content[0].id").value(spId)));

        // pedir RJ (fora do coverage) é ignorado: continua vendo só SP
        mvc.perform(auth(get("/analyst/solicitations/search").param("state", "RJ"), analyst))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(spId));
    }

    private void searchCombinesTextAndFiltersAndAdminSeesAllUfs(String analyst, String admin) throws Exception {
        // texto livre com erro de digitação + filtros
        mvc.perform(auth(get("/analyst/solicitations/search")
                        .param("q", "instalacao paulsta")
                        .param("status", "SUBMITTED")
                        .param("serviceType", "INSTALLATION")
                        .param("dateFrom", LocalDate.now().minusDays(1).toString()), analyst))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                mvc.perform(auth(get("/analyst/solicitations/search").param("status", "SUBMITTED"), admin))
                        .andExpect(jsonPath("$.totalElements").value(2))
                        .andExpect(jsonPath("$.content[*].status", everyItem(is("SUBMITTED")))));
    }

    private void analystStartsAndValidatesTheDecision(String analyst, String spId) throws Exception {
        mvc.perform(auth(post("/analyst/solicitations/" + spId + "/start"), analyst))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));

        mvc.perform(decide(analyst, spId, "curto"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("comment"));
    }

    private void approvedSolicitationCannotChangeAgain(String analyst, String spId) throws Exception {
        mvc.perform(decide(analyst, spId, "Documentação ok, aprovado."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(auth(post("/analyst/solicitations/" + spId + "/start"), analyst))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"));
    }

    private void adminSeesTheAuditTrailOfTheSolicitation(String admin, String analyst, String spId) throws Exception {
        mvc.perform(auth(get("/admin/audit-logs").param("targetId", spId), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("SOLICITATION_START_REVIEW")) // mais recente primeiro
                .andExpect(jsonPath("$.content[0].outcome").value("FAILURE"))
                .andExpect(jsonPath("$.content[*].action", hasItem("SOLICITATION_DECIDE")))
                .andExpect(jsonPath("$.content[?(@.action == 'SOLICITATION_SUBMIT')].outcome", hasItem("FAILURE")));

        mvc.perform(auth(get("/admin/audit-logs").param("action", "ADMIN_CREATE_USER"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].action", everyItem(is("ADMIN_CREATE_USER"))));

        mvc.perform(auth(get("/admin/audit-logs"), analyst))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    private void requestWithoutTokenGetsStandardJson401(String spId) throws Exception {
        mvc.perform(get("/solicitations/" + spId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private String createDraft(String token, String title) throws Exception {
        MvcResult result = mvc.perform(auth(post("/solicitations"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "serviceType", "INSTALLATION",
                                "title", title,
                                "description", "Descrição detalhada do serviço solicitado pelo cliente."))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private String createAndSubmit(String token, String title, String cep) throws Exception {
        String id = createDraft(token, title);
        completeAndSubmit(token, id, cep);
        return id;
    }

    private MockHttpServletRequestBuilder decide(String analyst, String id, String comment) throws Exception {
        return auth(post("/analyst/solicitations/" + id + "/decide"), analyst)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("decision", "APPROVE", "comment", comment)));
    }

    private void completeAndSubmit(String token, String id, String cep) throws Exception {
        mvc.perform(auth(put("/solicitations/" + id + "/address"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("cep", cep, "number", "12A"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStep").value(3));

        mvc.perform(auth(put("/solicitations/" + id + "/confirmation"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "priority", "HIGH",
                                "preferredDate", LocalDate.now().plusDays(7).toString(),
                                "estimatedValue", 1500.00,
                                "termsAccepted", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStep").value(4))
                .andExpect(jsonPath("$.readyToSubmit").value(true));

        mvc.perform(auth(post("/solicitations/" + id + "/submit"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    private String registerAndLogin(String name, String email) throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("name", name, "email", email, "password", "Senha@123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"));
        return login(email, "Senha@123");
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
