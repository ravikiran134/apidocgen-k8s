from mcp.server.fastmcp import FastMCP
import requests
import os
import time

mcp = FastMCP("api-doc-generator")

# Kafka async endpoints
SPRING_BOOT_GENERATE_URL = "http://localhost:8081/api/kafka/generate"
SPRING_BOOT_RESULT_URL   = "http://localhost:8081/api/kafka/result"

PROJECT_ROOT = "F:\\api-doc-generator-springboot\\apidocgen\\src\\main\\java\\com\\ravikiran\\apidocgen"
DTO_PATH = os.path.join(PROJECT_ROOT, "dto")

def load_dtos() -> str:
    """Read all DTO files and return their contents combined."""
    dto_code = ""
    if os.path.exists(DTO_PATH):
        for file in os.listdir(DTO_PATH):
            if file.endswith(".java"):
                with open(os.path.join(DTO_PATH, file), "r") as f:
                    dto_code += f"\n// {file}\n" + f.read()
    return dto_code

def poll_for_result(job_id: str, max_wait_seconds: int = 120, interval_seconds: int = 5) -> str:
    """
    Poll GET /api/kafka/result/{jobId} every 5 seconds.
    Returns result when ready or timeout message if exceeded.
    """
    elapsed = 0

    while elapsed < max_wait_seconds:
        try:
            response = requests.get(
                f"{SPRING_BOOT_RESULT_URL}/{job_id}",
                timeout=10
            )

            if response.status_code == 200:
                # Job complete — return the documentation
                return response.text

            # 202 means still processing — wait and retry
            time.sleep(interval_seconds)
            elapsed += interval_seconds

        except Exception as e:
            return f"Error while polling for result: {str(e)}"

    return f"Timed out after {max_wait_seconds} seconds. Job {job_id} may still be processing. Check apidocs folder manually."

@mcp.tool()
def generate_api_docs(java_code: str, file_name: str) -> str:
    """Generate Markdown API documentation for a Java Spring Boot controller asynchronously via Kafka."""
    try:
        # Normalize filename
        file_name = file_name.replace(".java", "").replace(".md", "") + ".java"

        # Include DTOs so Ollama sees actual field names
        dto_code = load_dtos()
        full_code = java_code
        if dto_code:
            full_code += "\n\n// --- DTOs ---\n" + dto_code

        # Step 1 — Drop job on Kafka, get jobId back immediately
        response = requests.post(
            SPRING_BOOT_GENERATE_URL,
            json={
                "javaCode": full_code,
                "fileName": file_name
            },
            timeout=10  # just the HTTP call, not Ollama — should be instant
        )

        if response.status_code != 202:
            return f"Failed to submit job: {response.status_code} {response.text}"

        job_id = response.text.strip()
        print(f"Job submitted: {job_id} — polling for result...")

        # Step 2 — Poll until result is ready
        result = poll_for_result(job_id)

        if result.startswith("ERROR:"):
            return f"Documentation generation failed: {result}"

        return f"Documentation generated and saved for {file_name}.\n\n{result}"

    except requests.exceptions.ConnectionError:
        return "Cannot connect to Spring Boot app. Is it running on port 8081?"
    except Exception as e:
        return f"Error: {str(e)}"

if __name__ == "__main__":
    mcp.run()