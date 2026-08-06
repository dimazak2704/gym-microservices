package com.dimazak.workload.component;

import com.dimazak.workload.repository.TrainerWorkloadRepository;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@CucumberContextConfiguration
@SpringBootTest(properties = {
        "spring.jms.listener.auto-startup=true",
        "spring.activemq.broker-url=vm://workload-component?broker.persistent=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class WorkloadCucumberConfiguration {

    @MockitoBean
    private TrainerWorkloadRepository repository;
}
