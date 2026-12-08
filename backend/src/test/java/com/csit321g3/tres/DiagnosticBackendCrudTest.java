package com.csit321g3.tres;

import com.jayway.jsonpath.JsonPath;
import com.csit321g3.tres.repository.QuestionChoiceRepository;
import com.csit321g3.tres.dto.DiagnosticResultRequest;
import com.csit321g3.tres.service.DiagnosticResultService;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:diagnostictest;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class DiagnosticBackendCrudTest {
    @Autowired WebApplicationContext context;
    @Autowired QuestionChoiceRepository choiceRepository;
    @Autowired DiagnosticResultService diagnosticResultService;
    MockMvc mvc;

    @BeforeEach
    void setup() { mvc = MockMvcBuilders.webAppContextSetup(context).build(); }

    private int create(String url, String json, String idKey) throws Exception {
        String body = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$." + idKey)).intValue();
    }

    @Test
    void competencyScoresCrudAndDeletionGuards() throws Exception {
        int competency = create("/api/competencies", "{\"name\":\" AI Safety \"}", "competencyId");
        int otherCompetency = create("/api/competencies", "{\"name\":\"AI Ethics\"}", "competencyId");
        int assessment = create("/api/assessments", "{\"title\":\"Competency assessment\"}", "assessmentId");
        int user = create("/api/users", "{\"email\":\"competency-test@example.com\"}", "userId");
        int attempt = create("/api/assessment-attempts", "{\"userId\":" + user + ",\"assessmentId\":" + assessment + "}", "attemptId");
        int result = diagnosticResultService.create(new DiagnosticResultRequest(attempt, new java.math.BigDecimal("85"))).getResultId();
        int score = create("/api/competency-scores", "{\"resultId\":" + result + ",\"competencyId\":" + competency + "}", "scoreId");

        mvc.perform(get("/api/competency-scores/" + score)).andExpect(status().isOk())
                .andExpect(jsonPath("$.resultId").value(result))
                .andExpect(jsonPath("$.competencyId").value(competency));
        mvc.perform(get("/api/competency-scores")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.scoreId == " + score + ")]").isNotEmpty());
        mvc.perform(delete("/api/competencies/" + competency)).andExpect(status().isConflict());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> diagnosticResultService.delete(result)).getStatusCode().value());
        mvc.perform(put("/api/competency-scores/" + score).contentType(MediaType.APPLICATION_JSON)
                .content("{\"resultId\":" + result + ",\"competencyId\":" + otherCompetency + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.competencyId").value(otherCompetency));
        mvc.perform(delete("/api/competencies/" + competency)).andExpect(status().isNoContent());

        mvc.perform(post("/api/competency-scores").contentType(MediaType.APPLICATION_JSON)
                .content("{}" )).andExpect(status().isBadRequest());
        mvc.perform(post("/api/competency-scores").contentType(MediaType.APPLICATION_JSON)
                .content("{\"resultId\":999999,\"competencyId\":" + otherCompetency + "}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/competency-scores").contentType(MediaType.APPLICATION_JSON)
                .content("{\"resultId\":" + result + ",\"competencyId\":999999}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/competency-scores/" + score)).andExpect(status().isNoContent());
        mvc.perform(get("/api/competency-scores/" + score)).andExpect(status().isNotFound());
        diagnosticResultService.delete(result);

        int question = create("/api/questions", "{\"assessmentId\":" + assessment + ",\"competencyId\":" + otherCompetency + "}", "questionId");
        mvc.perform(delete("/api/competencies/" + otherCompetency)).andExpect(status().isConflict());
        mvc.perform(delete("/api/questions/" + question)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/competencies/" + otherCompetency)).andExpect(status().isNoContent());
    }

    @Test
    void diagnosticChainAndPathwayCrud() throws Exception {
        int assessment = create("/api/assessments", "{\"title\":\"AI Literacy\"}", "assessmentId");
        int question = create("/api/questions", "{\"assessmentId\":" + assessment + ",\"competencyId\":1}", "questionId");
        int user = create("/api/users", "{\"email\":\"cayl-testing@example.com\"}", "userId");
        int attempt = create("/api/assessment-attempts", "{\"userId\":" + user + ",\"assessmentId\":" + assessment + "}", "attemptId");
        int response = create("/api/responses", "{\"attemptId\":" + attempt + ",\"questionId\":" + question + "}", "responseId");
        int result = diagnosticResultService.create(new DiagnosticResultRequest(attempt, new java.math.BigDecimal("85.5"))).getResultId();
        int pathway = create("/api/learning-pathways", "{\"userId\":" + user + ",\"resultId\":" + result + "}", "pathwayId");
        mvc.perform(get("/api/learning-pathways/" + pathway)).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.resultId").value(result));
        diagnosticResultService.update(result, new DiagnosticResultRequest(attempt, new java.math.BigDecimal("90")));
        assertEquals(90.0, diagnosticResultService.findById(result).getTotalScore().doubleValue());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> diagnosticResultService.delete(result)).getStatusCode().value());
        mvc.perform(delete("/api/learning-pathways/" + pathway)).andExpect(status().isNoContent());
        diagnosticResultService.delete(result);
        mvc.perform(delete("/api/assessment-attempts/" + attempt)).andExpect(status().isConflict());
        mvc.perform(delete("/api/responses/" + response)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/assessment-attempts/" + attempt)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/questions/" + question)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/assessments/" + assessment)).andExpect(status().isNoContent());
    }

    @Test
    void invalidRequestsReturnUsefulStatuses() throws Exception {
        mvc.perform(post("/api/assessments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/questions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"assessmentId\":999999,\"competencyId\":1}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/assessment-attempts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":999999,\"assessmentId\":999999}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/diagnostic-results").contentType(MediaType.APPLICATION_JSON)
                .content("{\"attemptId\":999999,\"totalScore\":20}"))
                .andExpect(status().isGone());
    }

    @Test
    void questionnaireLoadsChoicesAndPersistsCompleteResponsesOnce() throws Exception {
        int assessment = create("/api/assessments", "{\"title\":\"Diagnostic questionnaire\"}", "assessmentId");
        int competency = create("/api/competencies", "{\"name\":\"Classroom practice\"}", "competencyId");
        int firstQuestion = create("/api/questions", "{\"assessmentId\":" + assessment
                + ",\"competencyId\":" + competency
                + ",\"questionType\":\"SCENARIO\""
                + ",\"prompt\":\"A student used an AI tool to draft an assignment. How should you respond?\",\"choices\":[\"Discuss responsible use and revise together\",\"Accept the draft without review\"]}", "questionId");
        int firstChoice = ((Number) JsonPath.read(mvc.perform(get("/api/assessments/" + assessment + "/questions"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$[0].choices[0].choiceId")).intValue();
        int secondQuestion = create("/api/questions", "{\"assessmentId\":" + assessment
                + ",\"competencyId\":" + competency
                + ",\"prompt\":\"What is a useful next step?\",\"choices\":[\"Review learner work\",\"Skip the feedback\"],\"choicePoints\":[0,5]}", "questionId");
        int secondChoice = ((Number) JsonPath.read(mvc.perform(get("/api/assessments/" + assessment + "/questions"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$[1].choices[0].choiceId")).intValue();
        int secondAlternativeChoice = ((Number) JsonPath.read(mvc.perform(get("/api/assessments/" + assessment + "/questions"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$[1].choices[1].choiceId")).intValue();
        int user = create("/api/users", "{\"email\":\"questionnaire-test@example.com\"}", "userId");
        int attempt = create("/api/assessment-attempts", "{\"userId\":" + user + ",\"assessmentId\":" + assessment + "}", "attemptId");

        mvc.perform(get("/api/assessments/" + assessment + "/questions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].questionId").value(firstQuestion))
                .andExpect(jsonPath("$[0].questionType").value("SCENARIO"))
                .andExpect(jsonPath("$[0].prompt").value("A student used an AI tool to draft an assignment. How should you respond?"))
                .andExpect(jsonPath("$[0].choices[0].choiceId").value(firstChoice))
                .andExpect(jsonPath("$[1].questionId").value(secondQuestion))
                .andExpect(jsonPath("$[1].questionType").value("STANDARD"))
                .andExpect(jsonPath("$[1].choices[0].rubricPoints").doesNotExist());
        org.junit.jupiter.api.Assertions.assertEquals(0,
                choiceRepository.findByQuestion_QuestionIdOrderByPositionAsc(secondQuestion).get(1)
                        .getRubricPoints().compareTo(BigDecimal.valueOf(5)));

        mvc.perform(post("/api/assessment-attempts/" + attempt + "/responses").contentType(MediaType.APPLICATION_JSON)
                .content("{\"responses\":[{\"questionId\":" + firstQuestion + ",\"choiceId\":" + firstChoice + "}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/assessment-attempts/" + attempt + "/responses").contentType(MediaType.APPLICATION_JSON)
                .content("{\"responses\":[{\"questionId\":" + firstQuestion + ",\"choiceId\":" + secondChoice
                        + "},{\"questionId\":" + secondQuestion + ",\"choiceId\":" + secondChoice + "}]}"))
                .andExpect(status().isBadRequest());

        String submitted = mvc.perform(post("/api/assessment-attempts/" + attempt + "/responses").contentType(MediaType.APPLICATION_JSON)
                .content("{\"responses\":[{\"questionId\":" + firstQuestion + ",\"choiceId\":" + firstChoice
                        + "},{\"questionId\":" + secondQuestion + ",\"choiceId\":" + secondChoice + "}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].questionId").value(firstQuestion))
                .andExpect(jsonPath("$[0].choiceId").value(firstChoice))
                .andReturn().getResponse().getContentAsString();
        int responseId = ((Number) JsonPath.read(submitted, "$[0].responseId")).intValue();
        mvc.perform(get("/api/responses/" + responseId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.choice.choiceId").value(firstChoice));
        mvc.perform(post("/api/assessment-attempts/" + attempt + "/responses").contentType(MediaType.APPLICATION_JSON)
                .content("{\"responses\":[{\"questionId\":" + firstQuestion + ",\"choiceId\":" + firstChoice
                        + "},{\"questionId\":" + secondQuestion + ",\"choiceId\":" + secondChoice + "}]}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/assessment-attempts/" + attempt + "/responses").contentType(MediaType.APPLICATION_JSON)
                .content("{\"responses\":[{\"questionId\":" + firstQuestion + ",\"choiceId\":" + firstChoice
                        + "},{\"questionId\":" + secondQuestion + ",\"choiceId\":" + secondAlternativeChoice + "}]}"))
                .andExpect(status().isConflict());
    }

    @Test
    void diagnosticApiAllowsConfiguredFrontendCorsForLoadAndSubmission() throws Exception {
        mvc.perform(options("/api/assessments").header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/assessment-attempts/1/responses").header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }
}
