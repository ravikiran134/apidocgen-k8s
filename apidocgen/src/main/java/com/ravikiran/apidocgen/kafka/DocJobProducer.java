package com.ravikiran.apidocgen.kafka;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class DocJobProducer {

    private static final String TOPIC = "doc-jobs";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;  // converts DocJobRequest → JSON string

    public DocJobProducer(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void sendJob(DocJobRequest request) throws Exception {
        // Serialize the whole object to a JSON string — this is what lands on the topic
        String json = objectMapper.writeValueAsString(request);

        // jobId is the message KEY — Kafka uses this to route to partitions consistently
        // messages with same key always go to same partition (ordering guarantee)
        kafkaTemplate.send(TOPIC, request.getJobId(), json);
    }
}