package com.dimazak.workload.component;

import com.dimazak.workload.document.TrainerWorkloadDocument;
import com.dimazak.workload.dto.ActionType;
import com.dimazak.workload.dto.WorkloadRequest;
import com.dimazak.workload.repository.TrainerWorkloadRepository;
import com.dimazak.workload.security.JwtProperties;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.awaitility.Awaitility;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Date;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

public class WorkloadComponentSteps {

    private static final String USERNAME = "Alice.Trainer";

    @Autowired
    private JmsTemplate jmsTemplate;

    @Autowired
    private TrainerWorkloadRepository repository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProperties jwtProperties;

    private WorkloadRequest workloadRequest;
    private TrainerWorkloadDocument savedDocument;
    private CountDownLatch repositoryRead;
    private MvcResult result;
    private String accessToken;

    @Before
    public void resetScenario() {
        reset(repository);
        workloadRequest = null;
        savedDocument = null;
        repositoryRead = new CountDownLatch(1);
        result = null;
        accessToken = null;
    }

    @Given("the trainer has no workload summary")
    public void trainerHasNoWorkloadSummary() {
        when(repository.findByUsername(USERNAME)).thenAnswer(invocation -> {
            repositoryRead.countDown();
            return Optional.empty();
        });
    }

    @Given("a valid workload access token")
    public void validWorkloadAccessToken() {
        SecretKey key = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes());
        accessToken = Jwts.builder()
                .subject("component-tester")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key)
                .compact();
    }

    @When("an ADD workload event with duration {int} is received")
    public void addWorkloadEvent(int duration) {
        workloadRequest = request(ActionType.ADD, duration);
        jmsTemplate.convertAndSend("training.queue", workloadRequest);
    }

    @When("a DELETE workload event with duration {int} is received")
    public void deleteWorkloadEvent(int duration) {
        workloadRequest = request(ActionType.DELETE, duration);
        jmsTemplate.convertAndSend("training.queue", workloadRequest);
    }

    @When("an unauthenticated client requests a workload summary")
    public void unauthenticatedClientRequestsSummary() throws Exception {
        result = mockMvc.perform(get("/api/workload/" + USERNAME))
                .andReturn();
    }

    @When("the authenticated client requests workload month {int}")
    public void authenticatedClientRequestsMonth(int month) throws Exception {
        result = mockMvc.perform(get("/api/workload/" + USERNAME)
                        .param("year", "2026")
                        .param("month", Integer.toString(month))
                        .header("Authorization", "Bearer " + accessToken))
                .andReturn();
    }

    @Then("a monthly workload summary with duration {int} is saved")
    public void monthlySummaryIsSaved(int expectedDuration) {
        ArgumentCaptor<TrainerWorkloadDocument> captor =
                ArgumentCaptor.forClass(TrainerWorkloadDocument.class);

        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> verify(repository).save(captor.capture()));

        savedDocument = captor.getValue();
        assertEquals(USERNAME, savedDocument.getUsername());
        assertEquals(2026, savedDocument.getYears().get(0).getYear());
        assertEquals(7, savedDocument.getYears().get(0).getMonths().get(0).getMonth());
        assertEquals(expectedDuration,
                savedDocument.getYears().get(0).getMonths().get(0).getTotalDuration());
    }

    @Then("no workload summary is saved")
    public void noWorkloadSummaryIsSaved() throws InterruptedException {
        assertTrue(repositoryRead.await(5, TimeUnit.SECONDS));
        verify(repository, never()).save(any());
    }

    @Then("the workload response status is {int}")
    public void workloadResponseStatusIs(int expectedStatus) {
        assertEquals(expectedStatus, result.getResponse().getStatus());
    }

    private WorkloadRequest request(ActionType actionType, int duration) {
        return new WorkloadRequest(
                USERNAME,
                "Alice",
                "Trainer",
                true,
                LocalDate.of(2026, 7, 15),
                duration,
                actionType);
    }
}
