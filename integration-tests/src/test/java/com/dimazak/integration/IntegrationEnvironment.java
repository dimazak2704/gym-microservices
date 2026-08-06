package com.dimazak.integration;

import io.cucumber.java.AfterAll;
import io.cucumber.java.BeforeAll;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.io.File;

public final class IntegrationEnvironment {

    private static final int GYM_PORT = 8080;
    private static final int WORKLOAD_PORT = 8081;
    private static ComposeContainer environment;
    private static boolean started;

    private IntegrationEnvironment() {
    }

    @BeforeAll
    public static void start() {
        File composeFile = new File(System.getProperty("user.dir"), "docker-compose.integration.yml");
        environment = new ComposeContainer(composeFile)
                .withExposedService(
                        "gym-crm-1",
                        GYM_PORT,
                        Wait.forLogMessage(".*Started GymCrmApp.*\\n", 1))
                .withExposedService(
                        "trainer-workload-service-1",
                        WORKLOAD_PORT,
                        Wait.forLogMessage(".*Started TrainerWorkloadApplication.*\\n", 1));
        environment.start();
        started = true;
    }

    @AfterAll
    public static void stop() {
        if (started) {
            environment.stop();
            started = false;
        }
    }

    public static String gymBaseUrl() {
        return serviceBaseUrl("gym-crm-1", GYM_PORT);
    }

    public static String workloadBaseUrl() {
        return serviceBaseUrl("trainer-workload-service-1", WORKLOAD_PORT);
    }

    private static String serviceBaseUrl(String serviceName, int port) {
        return "http://" + environment.getServiceHost(serviceName, port)
                + ":" + environment.getServicePort(serviceName, port);
    }
}
