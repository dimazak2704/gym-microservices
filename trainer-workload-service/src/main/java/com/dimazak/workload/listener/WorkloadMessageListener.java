package com.dimazak.workload.listener;

import com.dimazak.workload.dto.WorkloadRequest;
import com.dimazak.workload.service.WorkloadService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.util.UUID;

@Slf4j
@Component
@Validated
@RequiredArgsConstructor
@ConditionalOnProperty(name = "integration.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class WorkloadMessageListener {

    public static final String TRAINING_QUEUE = "training.queue";
    private static final String TX_HEADER = "transactionId";

    private final WorkloadService workloadService;

    @JmsListener(destination = TRAINING_QUEUE, concurrency = "3-10")
    public void receive(@Valid @Payload WorkloadRequest request,
                        @Header(name = TX_HEADER, required = false) String transactionId) {
        String effectiveTransactionId = transactionId == null || transactionId.isBlank()
                ? UUID.randomUUID().toString()
                : transactionId;
        MDC.put(TX_HEADER, effectiveTransactionId);
        try {
            log.info("Received workload message: trainer='{}', action={}, txId={}",
                    request.trainerUsername(), request.actionType(), effectiveTransactionId);

            workloadService.processWorkload(request);

            log.info("Workload message processed for trainer '{}'", request.trainerUsername());
        } finally {
            MDC.remove(TX_HEADER);
        }
    }
}
