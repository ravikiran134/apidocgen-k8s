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

```
api-doc-generator-springboot/
├── apidocgen/                          # Spring Boot service
│   ├── src/main/java/com/ravikiran/apidocgen/
│   │   ├── controller/                 # Sync endpoint (POST /api/docs/generate)
│   │   ├── kafka/                      # Async Kafka pipeline
│   │   │   ├── DocJobController.java   # POST /api/kafka/generate, GET /api/kafka/result/{jobId}
│   │   │   ├── DocJobProducer.java     # KafkaTemplate — sends jobs to topic
│   │   │   ├── DocJobConsumer.java     # @KafkaListener — processes jobs, calls Ollama
│   │   │   ├── DocJobRequest.java      # Message contract (jobId, fileName, javaCode)
│   │   │   ├── JobResultStore.java     # In-memory + disk result store
│   │   │   └── KafkaConfig.java        # Dead letter topic + retry backoff config
│   │   ├── serviceinf/                 # Service + LLM interfaces
│   │   ├── serviceimpl/                # Ollama integration, file writer
│   │   ├── dto/                        # DocumentationRequest / DocumentationResponse
│   │   └── config/                     # RestTemplate bean
│   ├── apidocs/                        # Generated documentation output (.md + .result files)
│   ├── pom.xml
│   └── src/main/resources/application.properties
├── mcp-server/
│   └── server.py                       # MCP server — bridges Claude to Kafka async pipeline
├── docker-compose.yml                  # Kafka broker (KRaft, no ZooKeeper)
└── .mcp.json                           # Claude Code MCP registration (auto-loaded every session)
```

---

## Prerequisites

- Java 17+, Maven 3.9+
- Python 3.10+
- Docker Desktop
- Ollama installed and on your PATH

---

## Setup

### 1. Pull the LLM model

```cmd
ollama pull qwen2.5-coder:3b
```

### 2. Configure the MCP server

Open `mcp-server/server.py` and update `PROJECT_ROOT` to match your local checkout:

```python
PROJECT_ROOT = "C:\\path\\to\\api-doc-generator-springboot\\apidocgen\\src\\main\\java\\com\\ravikiran\\apidocgen"
```

Also update `.mcp.json` at the repo root with your local path:

```json
{
  "mcpServers": {
    "apidocgen": {
      "command": "python",
      "args": ["C:/path/to/api-doc-generator-springboot/mcp-server/server.py"]
    }
  }
}
```

### 3. Install MCP server dependencies

```cmd
pip install "mcp[cli]" requests
```

---

## Running All Services

### Terminal 1 — Start Kafka

```cmd
cd api-doc-generator-springboot
docker-compose up -d
```

Kafka runs on `localhost:9092` in KRaft mode (no ZooKeeper required).

### Terminal 2 — Start Ollama

```cmd
ollama serve
```

### Terminal 3 — Start Spring Boot

```cmd
cd apidocgen
mvn spring-boot:run
```

The service starts on `http://localhost:8081`. The Kafka consumer connects automatically and begins polling for jobs.

The MCP server (`mcp-server/server.py`) does not need to be started manually — Claude Desktop and Claude Code launch it automatically over stdio.

---

## Connecting Claude to the MCP Server

### Claude Code

`.mcp.json` at the repo root handles registration automatically. No manual setup needed — just open the project and start a new Claude Code session.

To verify the tool loaded:
```
/mcp
```

### Claude Desktop

Add to `%APPDATA%\Claude\claude_desktop_config.json`:

```json
{
  "mcpServers": {
    "apidocgen": {
      "command": "python",
      "args": ["C:\\path\\to\\api-doc-generator-springboot\\mcp-server\\server.py"]
    }
  }
}
```

Restart Claude Desktop. The `generate_api_docs` tool appears automatically.

---

## Generating Documentation

With Kafka, Ollama, and Spring Boot running, tell Claude:

```
Generate API documentation for UserController.java and save it to the apidocs folder
```

Claude calls `generate_api_docs`, the MCP server submits the job to Kafka, the consumer processes it via Ollama, and the finished Markdown is written to `apidocgen/apidocs/UserController.md`.

---

## Async Flow

```
Claude (Desktop or Code)
        │  natural-language prompt
        ▼
  mcp-server/server.py              ← stdio transport, launched by Claude
        │  POST /api/kafka/generate
        │  receives jobId immediately (202)
        │
        │  polls GET /api/kafka/result/{jobId} every 5 seconds
        ▼
  apidocgen (Spring Boot)           ← localhost:8081
        │
        ├──► Kafka topic: doc-jobs  ← localhost:9092
        │           │
        │           ▼
        │    @KafkaListener (consumer thread)
        │           │
        │           ├──► Ollama     ← localhost:11434 (Qwen2.5-Coder:3b)
        │           │
        │           └──► apidocgen/apidocs/<Controller>.md
        │           └──► apidocgen/apidocs/<jobId>.result  (polling index)
        │
        ▼
  result returned to Claude when polling finds 200
```

---

## Kafka Reliability Features

| Feature | Implementation |
|---|---|
| Async processing | Job submitted instantly, processed in background |
| Idempotency | Duplicate jobIds skipped via disk check — Ollama called exactly once |
| Disk persistence | Results written to disk — survive app restart |
| Dead letter topic | Failed jobs parked in `doc-jobs.DLT` after 3 attempts |
| Retry backoff | 2 second wait between retries, 3 total attempts |
| Offset safety | `enable.auto.commit=false` — Spring commits only after successful processing |

---

## API Reference

### Async endpoints (Kafka backed)

| Method | URL | Description |
|---|---|---|
| POST | `/api/kafka/generate` | Submit a documentation job, returns jobId (202) |
| GET | `/api/kafka/result/{jobId}` | Poll for result — 202 if pending, 200 if done |

### Sync endpoint (original, still available)

| Method | URL | Description |
|---|---|---|
| POST | `/api/docs/generate` | Blocking — waits for Ollama, returns result directly |

---

## Configuration Reference

| Setting | File | Default |
|---|---|---|
| Spring Boot port | `application.properties` | 8081 |
| Ollama base URL | `application.properties` | http://localhost:11434 |
| Ollama model | `application.properties` | qwen2.5-coder:3b |
| Docs output folder | `application.properties` | ./apidocs |
| Kafka broker | `application.properties` | localhost:9092 |
| Consumer group | `application.properties` | doc-generator-group |
| DLT retry attempts | `KafkaConfig.java` | 3 |
| DLT retry interval | `KafkaConfig.java` | 2000ms |
| MCP poll interval | `mcp-server/server.py` | 5 seconds |
| MCP poll timeout | `mcp-server/server.py` | 120 seconds |