package com.dimazak.gym.component;

import com.dimazak.gym.dto.LoginRequest;
import com.dimazak.gym.dto.RegistrationResponse;
import com.dimazak.gym.dto.TraineeRegistrationRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

public class GymCrmComponentSteps {

    private static final String TRAINEE_ENDPOINT = "/api/trainees";
    private static final String LOGIN_ENDPOINT = "/api/users/login";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private TraineeRegistrationRequest registrationRequest;
    private RegistrationResponse registrationResponse;
    private MvcResult result;
    private String accessToken;

    @Before
    public void resetScenario() {
        registrationRequest = null;
        registrationResponse = null;
        result = null;
        accessToken = null;
    }

    @Given("a valid trainee registration request")
    public void validTraineeRegistrationRequest() {
        registrationRequest = new TraineeRegistrationRequest(
                "Alice", "Walker", LocalDate.of(1998, 5, 14), "Kyiv");
    }

    @Given("a trainee registration request with a blank first name")
    public void invalidTraineeRegistrationRequest() {
        registrationRequest = new TraineeRegistrationRequest(
                "", "Walker", LocalDate.of(1998, 5, 14), "Kyiv");
    }

    @When("the client registers the trainee")
    public void registerTrainee() throws Exception {
        result = mockMvc.perform(post(TRAINEE_ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registrationRequest)))
                .andReturn();

        if (result.getResponse().getStatus() == 201) {
            registrationResponse = objectMapper.readValue(
                    result.getResponse().getContentAsByteArray(),
                    RegistrationResponse.class);
            accessToken = registrationResponse.token();
        }
    }

    @When("the registered trainee logs in with the issued credentials")
    public void loginWithIssuedCredentials() throws Exception {
        LoginRequest loginRequest = new LoginRequest(
                registrationResponse.username(), registrationResponse.password());

        result = mockMvc.perform(post(LOGIN_ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andReturn();
    }

    @When("an unauthenticated client requests a protected trainee profile")
    public void requestProtectedProfileWithoutToken() throws Exception {
        result = mockMvc.perform(get("/api/trainees/Alice.Walker"))
                .andReturn();
    }

    @When("the trainee requests a trainer-only profile")
    public void requestTrainerProfileAsTrainee() throws Exception {
        result = mockMvc.perform(get("/api/trainers/Unknown.Trainer")
                        .header("Authorization", "Bearer " + accessToken))
                .andReturn();
    }

    @Then("the response status is {int}")
    public void responseStatusIs(int expectedStatus) {
        assertEquals(expectedStatus, result.getResponse().getStatus());
    }

    @Then("registration credentials and a token are returned")
    public void registrationCredentialsAreReturned() {
        assertNotNull(registrationResponse);
        assertFalse(registrationResponse.username().isBlank());
        assertFalse(registrationResponse.password().isBlank());
        assertFalse(registrationResponse.token().isBlank());
    }

    @Then("login returns a JWT token")
    public void loginReturnsJwtToken() throws Exception {
        String token = objectMapper.readTree(result.getResponse().getContentAsByteArray())
                .path("token")
                .asText();
        assertFalse(token.isBlank());
    }
}
