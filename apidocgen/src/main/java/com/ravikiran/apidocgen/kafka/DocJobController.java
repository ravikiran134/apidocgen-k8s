package com.ravikiran.apidocgen.kafka;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/kafka")
public class DocJobController {

    private final DocJobProducer producer;
    private final JobResultStore resultStore;

    public DocJobController(DocJobProducer producer, JobResultStore resultStore) {
        this.producer = producer;
        this.resultStore = resultStore;
    }

    @PostMapping("/generate")
    public ResponseEntity<String> generate(@RequestBody DocJobRequest request) throws Exception {
        // Generate jobId if not provided
        if (request.getJobId() == null || request.getJobId().isBlank()) {
            request.setJobId(UUID.randomUUID().toString());
        }

        // Basic validation — fail fast before hitting Kafka
        if (request.getJavaCode() == null || request.getJavaCode().isBlank()) {
            return ResponseEntity.badRequest().body("javaCode is required");
        }
        if (request.getFileName() == null || request.getFileName().isBlank()) {
            return ResponseEntity.badRequest().body("fileName is required");
        }

        producer.sendJob(request);

        // Return jobId immediately — caller uses this to poll
        return ResponseEntity.accepted().body(request.getJobId());
    }

    @GetMapping("/result/{jobId}")
    public ResponseEntity<String> getResult(@PathVariable String jobId) {
        String result = resultStore.get(jobId);

        if (result == null) {
            return ResponseEntity.status(HttpStatus.ACCEPTED).body("Job still processing...");
        }

        // If consumer stored an error, still return 200 — job is done, just failed
        // Caller checks if result starts with "ERROR:" to detect failure
        return ResponseEntity.ok(result);
    }
}