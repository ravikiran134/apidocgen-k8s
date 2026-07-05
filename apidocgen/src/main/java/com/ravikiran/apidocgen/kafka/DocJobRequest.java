package com.ravikiran.apidocgen.kafka;

import lombok.Data;

// This is what travels on the Kafka topic as a JSON string
// Fields match exactly what DocumentationService needs
@Data
public class DocJobRequest {

    private String jobId;      // unique ID for polling
    private String fileName;   // passed to Ollama as context
    private String javaCode;   // the actual code to document

    public DocJobRequest() {}

    public DocJobRequest(String jobId, String fileName, String javaCode) {
        this.jobId = jobId;
        this.fileName = fileName;
        this.javaCode = javaCode;
    }

}