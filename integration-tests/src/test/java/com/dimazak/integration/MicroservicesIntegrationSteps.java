package com.dimazak.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.awaitility.Awaitility;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

public class MicroservicesIntegrationSteps {

    private static final AtomicInteger SCENARIO_SEQUENCE = new AtomicInteger();
    private static final String[] NAMES = {
            "Alice", "Bella", "Clara", "Diana", "Emily", "Fiona",
            "Grace", "Helen", "Irene", "Julia", "Karen", "Laura"
    };

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private String traineeUsername;
    private String trainerUsername;
    private String accessToken;
    private HttpResponse<String> lastResponse;
    private int sequence;

    @Before
    public void resetScenario() {
        sequence = SCENARIO_SEQUENCE.getAndIncrement();
        traineeUsername = null;
        trainerUsername = null;
        accessToken = null;
        lastResponse = null;
    }

    @Given("a registered trainee and trainer")
    public void registeredTraineeAndTrainer() throws Exception {
        JsonNode trainee = post(
                IntegrationEnvironment.gymBaseUrl() + "/api/trainees",
                Map.of(
                        "firstName", name(sequence * 2),
                        "lastName", "Trainee",
                        "dateOfBirth", "1995-04-12",
                        "address", "Kyiv"),
                null,
                201);

        JsonNode trainer = post(
                IntegrationEnvironment.gymBaseUrl() + "/api/trainers",
                Map.of(
                        "firstName", name(sequence * 2 + 1),
                        "lastName", "Trainer",
                        "specializationId", 1),
                null,
                201);

        traineeUsername = trainee.get("username").asText();
        trainerUsername = trainer.get("username").asText();
        accessToken = trainee.get("token").asText();
    }

    @When("the trainee creates a {int} minute training for July 2026")
    public void createTraining(int duration) throws Exception {
        lastResponse = send(
                "POST",
                IntegrationEnvironment.gymBaseUrl() + "/api/trainings",
                Map.of(
                        "traineeUsername", traineeUsername,
                        "trainerUsername", trainerUsername,
                        "trainingName", "BDD Integration Training",
                        "trainingDate", "2026-07-18",
                        "trainingDuration", duration),
                accessToken);
    }

    @When("the same training is submitted without authentication")
    public void createTrainingWithoutAuthentication() throws Exception {
        lastResponse = send(
                "POST",
                IntegrationEnvironment.gymBaseUrl() + "/api/trainings",
                Map.of(
                        "traineeUsername", traineeUsername,
                        "trainerUsername", trainerUsername,
                        "trainingName", "Unauthorized Training",
                        "trainingDate", "2026-07-18",
                        "trainingDuration", 45),
                null);
    }

    @Then("GymCRM responds with status {int}")
    public void gymRespondsWithStatus(int status) {
        assertThat(lastResponse.statusCode()).isEqualTo(status);
    }

    @Then("the workload service eventually reports {int} minutes for July 2026")
    public void workloadEventuallyReportsDuration(int expectedDuration) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> {
                    HttpResponse<String> response = getWorkload();
                    assertThat(response.statusCode()).isEqualTo(200);
                    JsonNode body = objectMapper.readTree(response.body());
                    assertThat(body.path("years").isArray()).isTrue();
                    assertThat(body.path("years").size()).isEqualTo(1);
                    JsonNode year = body.path("years").get(0);
                    assertThat(year.path("year").asInt()).isEqualTo(2026);
                    assertThat(year.path("months").size()).isEqualTo(1);
                    JsonNode month = year.path("months").get(0);
                    assertThat(month.path("month").asInt()).isEqualTo(7);
                    assertThat(month.path("totalDuration").asInt()).isEqualTo(expectedDuration);
                });
    }

    @Then("no workload is created for the trainer")
    public void noWorkloadIsCreated() {
        Awaitility.await()
                .during(Duration.ofSeconds(2))
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(300))
                .untilAsserted(() -> {
                    HttpResponse<String> response = getWorkload();
                    assertThat(response.statusCode()).isEqualTo(200);
                    JsonNode body = objectMapper.readTree(response.body());
                    assertThat(body.path("years").isEmpty()).isTrue();
                });
    }

    private JsonNode post(String url, Map<String, Object> body, String token, int expectedStatus)
            throws Exception {
        HttpResponse<String> response = send("POST", url, body, token);
        assertThat(response.statusCode()).isEqualTo(expectedStatus);
        return objectMapper.readTree(response.body());
    }

    private HttpResponse<String> getWorkload() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(IntegrationEnvironment.workloadBaseUrl()
                        + "/api/workload/" + trainerUsername + "?year=2026&month=7"))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(
            String method,
            String url,
            Map<String, Object> body,
            String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String name(int index) {
        return NAMES[index % NAMES.length];
    }
}
