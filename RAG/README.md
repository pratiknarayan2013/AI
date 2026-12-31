# RAG — Retrieval-Augmented Generation with Spring Boot, Ollama & pgvector

A Spring Boot application that implements a Retrieval-Augmented Generation (RAG) chat
API. It uses **LangChain4j** to orchestrate a local **Ollama** LLM for chat/embeddings
and **PostgreSQL + pgvector** as the vector store for semantic search over a knowledge
base document.

---

## How it works (high level)

1. On startup, a knowledge base document (`base.txt`) is **split into chunks**,
   **embedded** into vectors, and **stored in Postgres (pgvector)** — but only once
   (a row-count check prevents re-ingesting the same content on every restart).
2. When a user sends a question to `POST /api/chat`:
   - The question is embedded using the same embedding model.
   - A **similarity search** against pgvector retrieves the most relevant chunks
     (`ContentRetriever`).
   - The retrieved chunks are injected into the prompt as context.
   - The **Ollama chat model** generates an answer grounded in that context.
   - The response includes both the generated `answer` and the `sources`
     (the retrieved text chunks) used to produce it.

```
User question
     │
     ▼
Embed question (OllamaEmbeddingModel)
     │
     ▼
Similarity search in pgvector (ContentRetriever) ──► top-K relevant chunks
     │
     ▼
Prompt = question + retrieved chunks (context)
     │
     ▼
Ollama chat model (OllamaChatModel) generates answer
     │
     ▼
ChatResponse { answer, sources }
```

---

## Components used

### 1. Spring Boot (web framework)
- **`RagApplication.java`** — application entry point. Forces the JVM default
  time zone to `UTC` at startup to avoid the PostgreSQL JDBC driver rejecting
  deprecated/unsupported JVM time zone aliases (e.g. `Asia/Calcutta`) during the
  connection handshake.
- **`ChatController.java`** — REST controller exposing `POST /api/chat`. Validates
  the request, calls the `RagAssistant`, logs the request/answer/timing, and maps
  the LangChain4j `Result<String>` (answer + retrieved sources) into the
  `ChatResponse` DTO returned to the client.
- **`ChatRequest.java` / `ChatResponse.java`** — simple Java `record` DTOs for the
  API request (`message`) and response (`answer`, `sources`).
- **`RagProperties.java`** — a `@ConfigurationProperties(prefix = "rag")` bean that
  binds all `rag.*` settings from `application.properties` (Ollama URL/model names,
  pgvector connection details, knowledge base location, bootstrap flag, etc.) into
  typed Java fields.

### 2. LangChain4j (LLM orchestration library)
LangChain4j is the glue between Spring, Ollama, and pgvector. Configured centrally
in **`RagConfiguration.java`**:

| Bean | Purpose |
|---|---|
| `ChatLanguageModel` (`OllamaChatModel`) | Talks to the local Ollama server to generate chat completions (default model: `llama3.2`, `temperature=0.0` for deterministic, factual answers). |
| `EmbeddingModel` (`OllamaEmbeddingModel`) | Converts text into vector embeddings using Ollama (default model: `nomic-embed-text`, 768 dimensions). |
| `EmbeddingStore<TextSegment>` (`PgVectorEmbeddingStore`) | Stores/searches embeddings in PostgreSQL using the `pgvector` extension. Configured with host/port/db/table/credentials/dimension/index settings from `RagProperties`. |
| `ContentRetriever` (`EmbeddingStoreContentRetriever`) | Given a user query, embeds it and performs a similarity search against the `EmbeddingStore`, returning the top `maxResults` (3) matching chunks. `minScore(0.0)` ensures results are returned even with low similarity (useful for small/test knowledge bases). |
| `RagAssistant` (via `AiServices.builder(...)`) | A **declarative AI Service** — just an interface (`RagAssistant.java`) annotated with `@SystemMessage` describing how the assistant should behave. LangChain4j generates a dynamic proxy implementation at runtime that automatically: embeds the question → retrieves context via `ContentRetriever` → builds the prompt → calls the `ChatLanguageModel` → returns a `Result<String>` containing both the answer and the `Content` (sources) used. |
| `MessageWindowChatMemory` | Keeps the last 10 messages of conversation history so the assistant has short-term memory across calls. |
| `Document` (`knowledgeBaseDocument`) | Loads the raw knowledge base text (`classpath:base.txt`, configurable via `rag.knowledge-base`) as a LangChain4j `Document`. |
| `EmbeddingStoreIngestor` | Splits the `Document` into chunks via `DocumentSplitters.recursive(500, 0)` (500-character chunks), embeds each chunk, and writes them into the `EmbeddingStore`. |
| `CommandLineRunner` (`bootstrapKnowledgeBase`) | Runs once at application startup (toggle with `rag.bootstrap=true/false`). Before ingesting, it checks (via a raw JDBC query) whether the pgvector table already has rows — if so, it **skips ingestion** to avoid creating duplicate embeddings on every restart. |

### 3. Ollama (local LLM runtime)
Runs locally at `http://localhost:11434` (configurable via `rag.ollama-base-url`)
and serves two models used by this app:
- **`llama3.2`** — the chat/completion model that generates answers.
- **`nomic-embed-text`** — the embedding model (768-dim vectors) used both to
  ingest the knowledge base and to embed user queries for retrieval.

Install models with:
```powershell
ollama pull llama3.2
ollama pull nomic-embed-text
```

### 4. PostgreSQL + pgvector (vector database)
A PostgreSQL database with the `pgvector` extension enabled, used as the vector
store. The `langchain4j-pgvector` dependency provides `PgVectorEmbeddingStore`,
which automatically creates the embeddings table (`rag_embeddings` by default)
with a vector column and (optionally) an IVFFlat index for faster approximate
nearest-neighbor search (`rag.pgvector-use-index` / `rag.pgvector-index-list-size`).

### 5. Maven dependencies (`pom.xml`)
| Dependency | Role |
|---|---|
| `spring-boot-starter` | Core Spring Boot runtime. |
| `spring-boot-starter-web` | Embedded Tomcat + Spring MVC for the REST API. |
| `langchain4j` | Core LangChain4j library (AI Services, RAG abstractions, chat memory, document/text splitters). |
| `langchain4j-ollama` | Ollama integration — `OllamaChatModel`, `OllamaEmbeddingModel`. |
| `langchain4j-pgvector` | pgvector integration — `PgVectorEmbeddingStore`. |
| `postgresql` (runtime) | JDBC driver used both by `PgVectorEmbeddingStore` and the custom duplicate-ingestion check. |
| `spring-boot-starter-test` (test) | JUnit 5, Mockito, Spring `MockMvc` for integration tests. |

### 6. Tests (`RagApplicationTests.java`)
A Spring Boot `@SpringBootTest` + `@AutoConfigureMockMvc` test that:
- Disables bootstrap ingestion (`rag.bootstrap=false`) so no real Ollama/Postgres
  calls happen during tests.
- Mocks `RagAssistant` and `EmbeddingStore` with `@MockitoBean` so no real network
  calls are made.
- Stubs `ragAssistant.chat(...)` to return a LangChain4j `Result<String>` built
  with a fake `Content`/`TextSegment`, mirroring exactly what the real AI Service
  would return.
- Asserts that `POST /api/chat` returns `200 OK` with the expected `answer` and
  `sources` JSON payload.

---

## Configuration

`src/main/resources/application.properties` contains the defaults:

- `rag.ollama-base-url=http://localhost:11434`
- `rag.chat-model-name=llama3.2`
- `rag.embedding-model-name=nomic-embed-text`
- `rag.knowledge-base=classpath:base.txt`
- `rag.bootstrap=true` — ingest knowledge base on startup (skips if already ingested)
- `rag.pgvector-host=localhost`
- `rag.pgvector-port=5432`
- `rag.pgvector-database=rag`
- `rag.pgvector-table=rag_embeddings`
- `rag.pgvector-user=rag`
- `rag.pgvector-password=rag`
- `rag.pgvector-dimension=768` — must match the embedding model's output size

## Local PostgreSQL + pgvector setup

### Option 1: Docker (simplest)

Start PostgreSQL with pgvector:

```powershell
docker run --name rag-postgres -e POSTGRES_DB=rag -e POSTGRES_USER=rag -e POSTGRES_PASSWORD=rag -p 5432:5432 -d pgvector/pgvector:pg17
```

Enable the extension once:

```powershell
docker exec -it rag-postgres psql -U rag -d rag -c "CREATE EXTENSION IF NOT EXISTS vector;"
```

### Option 2: Native PostgreSQL install

1. Install PostgreSQL locally.
2. Install the `pgvector` extension for your PostgreSQL version.
3. Create a database and user matching the defaults above, or change the `rag.pgvector-*` settings.
4. Run:

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

## Run

Start PostgreSQL + pgvector and Ollama locally first (pull `llama3.2` and
`nomic-embed-text` with `ollama pull`), then run:

```powershell
./mvnw spring-boot:run
```

## Call the API

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/chat -ContentType 'application/json' -Body '{"message":"What does the policy document say?"}'
```

## Test

```powershell
./mvnw test
```

## Project structure

```
src/main/java/com/example/RAG/
├── RagApplication.java       # Spring Boot entry point (+ UTC timezone fix)
├── RagConfiguration.java     # All LangChain4j / pgvector / Ollama bean wiring
├── RagProperties.java        # Typed binding of rag.* configuration
├── RagAssistant.java         # Declarative AI Service interface (LangChain4j)
├── ChatController.java       # REST endpoint: POST /api/chat
├── ChatRequest.java          # Request DTO
└── ChatResponse.java         # Response DTO (answer + sources)

src/main/resources/
├── application.properties    # rag.* configuration
└── base.txt                  # Knowledge base document (ingested into pgvector)

src/test/java/com/example/RAG/
└── RagApplicationTests.java  # MockMvc integration test (mocks LLM + vector store)
```
