# API Doc Generator — Spring Boot + Kafka + MCP

Generate Markdown API documentation for Java Spring Boot controllers using a local LLM, triggered with a single natural-language command from Claude Desktop or Claude Code. Documentation generation is fully async — jobs are queued via Kafka, processed in the background, and results are polled by the caller.

---

## What It Does

You describe a controller and Claude handles the rest:

1. The MCP server receives the request from Claude and submits a job to the Spring Boot Kafka endpoint
2. Spring Boot drops the job on the `doc-jobs` Kafka topic and returns a jobId immediately
3. A Kafka consumer picks up the job, sends the code to a local Ollama LLM (Qwen2.5-Coder)
4. The LLM generates structured Markdown documentation
5. The result is saved to disk and the MCP server polls until it is ready
6. Claude receives the finished documentation

No cloud API keys. No manual curl commands. No blocking on LLM response time. One sentence to Claude and the doc is on disk.

---

## Monorepo Structure