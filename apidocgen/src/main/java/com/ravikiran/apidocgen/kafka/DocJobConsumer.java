package com.ravikiran.apidocgen.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravikiran.apidocgen.dto.DocumentationRequest;
import com.ravikiran.apidocgen.dto.DocumentationResponse;
import com.ravikiran.apidocgen.serviceinf.DocumentationServiceInf;

@Service
public class DocJobConsumer {

    private final ObjectMapper objectMapper;
    private final JobResultStore resultStore;
    private final DocumentationServiceInf documentationService;

    public DocJobConsumer(ObjectMapper objectMapper,
                          JobResultStore resultStore,
                          DocumentationServiceInf documentationService) {
        this.objectMapper = objectMapper;
        this.resultStore = resultStore;
        this.documentationService = documentationService;
    }

    @KafkaListener(topics = "doc-jobs", groupId = "doc-generator-group")
    public void consume(String message) {
        DocJobRequest job = null;

        try {
            job = objectMapper.readValue(message, DocJobRequest.class);
            System.out.println("Processing job: " + job.getJobId());

            // IDEMPOTENCY CHECK
            // resultStore.get() checks memory first, then disk
            // If result exists on disk — job was processed before app crashed
            // Return cleanly → Spring commits offset → broker never redelivers
            if (resultStore.get(job.getJobId()) != null) {
                System.out.println("Job already processed, skipping: " + job.getJobId());
                return;
            }

            // Crash Simulator
            // if (job.getFileName().contains("crash")) {
            //     throw new RuntimeException("Simulated crash!");
            // }

            // Build request for existing service — no new code
            DocumentationRequest request = new DocumentationRequest();
            request.setFileName(job.getFileName());
            request.setJavaCode(job.getJavaCode());

            // Call existing pipeline — Ollama → file saved → response returned
            DocumentationResponse response = documentationService.generateDocumentation(request);

            if (response.isSuccess()) {
                // store() writes to disk first, then memory
                // This ordering matters — disk write before offset commit
                resultStore.store(job.getJobId(), response.getDocumentation());
                System.out.println("Job complete: " + job.getJobId());
            } else {
                // Business failure — store error so caller knows what happened
                // Not rethrowing — this is not an infrastructure failure
                resultStore.store(job.getJobId(), "ERROR: " + response.getErrorMessage());
                System.out.println("Job failed: " + job.getJobId());
            }

        } catch (Exception e) {
            System.err.println("Failed to process job: " + e.getMessage());
            // Rethrow — infrastructure failure (JSON parse, Ollama down)
            // Spring will NOT commit offset → broker redelivers
            // DLT config (Part 3) handles what happens after max retries
            throw new RuntimeException("Consumer failed, offset not committed", e);
        }
    }

    // Receives messages that failed all retries
    // Spring Kafka automatically routes to doc-jobs.DLT after retries exhausted
    @KafkaListener(topics = "doc-jobs.DLT", groupId = "doc-generator-group-dlt")
    public void consumeDeadLetter(String message) {
        System.err.println("DEAD LETTER received — inspect and replay manually: " + message);
        // Production: alert team, save to database, trigger PagerDuty
    }

    
}