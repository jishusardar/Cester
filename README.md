# Cester — AI Code Testing Platform

Cester is a microservices-based AI code mentoring, debugging, and test-assistance platform built with **5 Spring Boot microservices** (Java 21) and **1 Next.js frontend**, backed by **MySQL**, **MariaDB**, **Redis**, and **Apache Kafka**.

---

## Architecture Overview

```text
.
├── AICodeTesting      # API Gateway, OAuth2/JWT Auth, Rate Limiting, Credit Checks & Orchestration (Port 8080)
├── AiModel            # Two-Stage LLM Pipeline, JDBC Chat Memory, MariaDB Vector RAG & SSE Streaming (Port 8170)
├── Usermanagement     # User Registry, Credit Balance Accounting & Redis Cache (Port 9090)
├── audit              # Activity Auditing, Token Tracking & Chat History Aggregation (Port 8236)
├── Transactions       # Asynchronous Token-Debit Transaction Ledger via Kafka (Port 9870)
└── frontend           # Next.js UI & Server-Side BFF Proxy (Port 3000)
```

### High-Level Service & Infrastructure Topology

```mermaid
flowchart LR
    Client["Browser / Next.js Frontend (:3000)"] --> Gateway["AICodeTesting Gateway (:8080)"]

    Gateway -- "HTTP + X-Microservice-Name / X-User-Auth" --> UserMgmt["Usermanagement (:9090)"]
    Gateway -- "HTTP SSE + X-User-Auth" --> AiModel["AiModel (:8170)"]
    Gateway -- "HTTP REST" --> Audit["audit (:8236)"]

    Gateway <--> Redis[("Redis (:6379)")]
    UserMgmt <--> Redis

    Gateway <--> MySQL[("MySQL (:3306 / :3307)")]
    UserMgmt <--> MySQL
    Audit <--> MySQL
    Transactions["Transactions (:9870)"] --> MySQL

    AiModel <--> MariaDB[("MariaDB (:3308)\nChatMemory + VectorStore")]

    AiModel -- "Token-Event" --> Kafka{{"Apache Kafka (:9092 / :9094)"}}
    AiModel -- "Token-Transaction-Event" --> Kafka
    AiModel -- "User-Audit-Event" --> Kafka
    UserMgmt -- "User-Audit-Event" --> Kafka

    Kafka -- "Token-Event" --> UserMgmt
    Kafka -- "User-Audit-Event" --> Audit
    Kafka -- "Token-Transaction-Event" --> Transactions
```

### Infrastructure & Ports (from `.env` and `docker-compose.yml`)

| Component | Port | Purpose |
| :--- | :--- | :--- |
| `frontend` | `3000` | Next.js UI + `/api/*` server-side proxy to `AICodeTesting` |
| `AICodeTesting` | `8080` | External API gateway, Google OIDC + HS256 JWT auth, Redis & public rate limiting, error logging |
| `AiModel` | `8170` | Prompt refinement (Gemini) + RAG & streaming code mentor (Groq/Qwen) + Kafka event emission |
| `Usermanagement` | `9090` | User CRUD/soft-delete, credit balance management, Redis caching (`User` & `UserCredit`) |
| `audit` | `8236` | Persists and merges `UserActivity` audit records and serves activity/chat history/summaries |
| `Transactions` | `9870` | Kafka consumer persisting token debit records into MySQL (`Transactions` table) |
| `MySQL` | `3307` (host) / `3306` | Shared relational DB (`cester`) for `AICodeTesting`, `Usermanagement`, `audit`, and `Transactions` |
| `MariaDB` | `3308` (host) / `3306` | Vector store & Spring AI JDBC chat memory DB (`cesterusers`) for `AiModel` |
| `Redis` | `6379` | Atomic Lua rate-limiting counters (`AICodeTesting`) and Spring Cache store (`Usermanagement`) |
| `Apache Kafka` | `9092` (internal) / `9094` | Event bus for `Token-Event`, `Token-Transaction-Event`, and `User-Audit-Event` |

---

## Microservices Reference

### 1. `AICodeTesting` (API Gateway & Orchestrator — Port `8080`)

**Responsibilities:**
- Acts as the sole public-facing backend entrypoint (`TestingController` under `/api/testing`).
- Handles **Google OIDC login**, issues and validates **HS256 JWTs** persisted in `user_jwt_tokens` (`JwtTokenService`, `JwtAuthenticationFilter`, `CustomOidcUserService`).
- Enforces **Redis Lua fixed-window rate limiting** (`RateLimitingInterceptor` -> `RateLimitingService`) on `/api/testing/code/**` and `/api/testing/audit/**`.
- Enforces **database-backed guest quotas** (`PublicLimitingInterceptor` -> `PublicEndpointService`) on `/api/testing/public/**` using the `PUBLIC_ENDPOINT_LIMIT` table.
- Enforces **credit balance checks** (`TokenIntercepter`) on `/api/testing/code/**` before forwarding requests to `AiModel`.
- Translates all errors uniformly in `GlobalExceptionHandler` and logs errors to MySQL (`user_errors` and `error_logs`) via `ErrorLoggingService`.

#### Endpoints (`TestingController` & Spring Security)

| Method & Path | Auth & Interceptors | Request / Params | Response | Working |
| :--- | :--- | :--- | :--- | :--- |
| `POST /api/testing/public/codetalk` | Public (`permitAll`), `PublicLimitingInterceptor` | JSON `UserChatRequest` (`code`, `userInput`) | `text/event-stream` (`StreamingResponseBody`) | Validates payload, checks guest IP quota (`spring.public.endpoint.limit=3`), streams `AiModel /api/AiModel/guest/Codechat`. |
| `GET /api/testing/home` | Authenticated (OIDC/JWT) | — | `text/plain` (`"Welcome Home <name>"`) | Returns greeting for authenticated `OidcUser`. |
| `GET /api/testing/auth/callback` | Authenticated (OIDC/JWT) | — | `text/html` | Post-login HTML page that notifies `window.opener` (`cester-auth-success`) or redirects to `app.frontend.url`. |
| `POST /api/testing/auth/logout` | Authenticated (Spring Security) | — | Redirect / logout | Revokes user token in `user_jwt_tokens`, clears `CESTER_JWT` session attribute, deletes `JSESSIONID` & `CESTER_JWT` cookies. |
| `POST /api/testing/code/Codetalk` | Authenticated, `RateLimitingInterceptor`, `TokenIntercepter` (`0.5` credits) | JSON `UserChatRequest` (`code`, `userInput`) | `text/event-stream` (`StreamingResponseBody`) | Validates payload, verifies rate limit & `>= 0.5` credits, forwards `UserChat` + `X-User-Auth: <subject>` to `AiModel /api/AiModel/Codechat`. |
| `GET /api/testing/code/talk` | Authenticated, `RateLimitingInterceptor`, `TokenIntercepter` (`0.1` credits) | Query param `input` (non-blank) | `text/event-stream` (`StreamingResponseBody`) | Validates `input`, verifies rate limit & `>= 0.1` credits, forwards `uinput` + `X-User-Auth: <subject>` to `AiModel /api/AiModel/chat`. |
| `GET /api/testing/audit/activities` | Authenticated, `RateLimitingInterceptor` | — | `application/json` (`List<UserActivityDTO>`) | Proxies to `audit` `GET /api/audit/activities/user/{userId}`. |
| `GET /api/testing/audit/chat-history` | Authenticated, `RateLimitingInterceptor` | — | `application/json` (`List<UserChatHistoryDTO>`) | Proxies to `audit` `GET /api/audit/activities/user/{userId}/chat-history`. |
| `GET /api/testing/audit/summary` | Authenticated, `RateLimitingInterceptor` | — | `application/json` (`UserAuditSummaryDTO`) | Proxies to `audit` `GET /api/audit/activities/user/{userId}/summary`. |

---

### 2. `AiModel` (AI Code Mentor, RAG & Streaming — Port `8170`)

**Responsibilities:**
- Orchestrates a **two-stage Spring AI pipeline** (`ChatService`):
  1. **Prompt Refinement (`PromptChatClient`)**: Uses Google GenAI (`gemini-3.5-flash-lite`) with `MessageChatMemoryAdvisor` backed by MariaDB `spring_ai_chat_memory` (`MessageWindowChatMemory`, `maxMessages = 40`) to refine user queries/code into structured `CodeUserPrompt` or string prompts.
  2. **RAG Context Indexing (`CraftingUserContext`)**: Fetches the user's last 3 messages from `spring_ai_chat_memory` (`FetchUserMessgages`) and upserts deterministic UUID documents tagged with `Userid` into the MariaDB `VectorStore` (`cosine` distance, `2048` dimensions).
  3. **Streaming Inference (`CodingChatClient`)**: Uses OpenAI-compatible Groq client (`qwen/qwen3.8-27b`) with:
     - `SafeGuardAdvisor` seeded from `LLM_BLOCKED_WORDS` (`WHERE Is_deleted = FALSE`).
     - `RetrievalAugmentationAdvisor` (`TranslationQueryTransformer` -> `RewriteQueryTransformer` -> `VectorStoreDocumentRetriever` filtered by `Userid == '<id>'`, `similarityThreshold = 0.5`, `topK = 4` -> `ContextualQueryAugmenter`).
- **Billing & Audit Emission (`trackStreamAudit`)**: Buffers streamed chunks; on stream completion (`ON_COMPLETE`) or client cancellation with non-empty output (`CANCEL && !aiResponse.isEmpty()`), publishes:
  - `Token-Event` (`UserCredituseDTO`) -> consumed by `Usermanagement`.
  - `Token-Transaction-Event` (`TokenTransactionDTO`) -> consumed by `Transactions`.
  - `User-Audit-Event` (`UserAuditEventDTO`) -> consumed by `audit` (published both initially before streaming with `"0"` credits and `null` response, and finally with full `aiResponse`, `userChatHistory` JSON, and billed credits).

#### Endpoints (`ChatController` — `/api/AiModel`)

| Method & Path | Headers / Request | Response | Working |
| :--- | :--- | :--- | :--- |
| `POST /api/AiModel/Codechat` | JSON `CodeRequestDto` (`UsernameSubject`, `Code`, `UserInputs`) | `text/event-stream` (`Flux<String>`) | Runs 2-stage prompt + RAG + coding LLM stream for authenticated code analysis (`0.5` credits). |
| `GET /api/AiModel/chat` | Query `uinput`, Header `X-User-Auth` | `text/event-stream` (`Flux<String>`) | Runs 2-stage prompt + RAG + coding LLM stream for quick chat (`0.1` credits). |
| `POST /api/AiModel/guest/Codechat` | JSON `GuestUserRequest` (`code`, `userInput`) | `text/event-stream` (`Flux<String>`) | Runs prompt refinement + `SafeGuardAdvisor` + coding LLM stream without RAG/billing (`userId = "Guest"`, `0` credits). |
| `GET /api/AiModel/welcome` | — | `text/plain` | Returns static welcome string. |

---

### 3. `Usermanagement` (Users, Credits & Cache — Port `9090`)

**Responsibilities:**
- Manages `User` entities (`User Details` table in MySQL), default `10` credits on first registration, soft deletion (`isDeleted = true`), and credit additions/deductions.
- Enforces **internal service-only access** via `Filters` (requires `X-Microservice-Name: AICODETESTING` on every request) and **user existence verification** via `AuthInterceptor` (requires valid `X-User-Auth` header on `/api/users/**` except `/api/users/save`).
- Consumes `Token-Event` from Kafka (`TokenEventConsumer`) to asynchronously deduct credits (`subtractUserCredit`), clamping minimum balance at `0`.
- Publishes `User-Audit-Event` to Kafka (`AuditEventPublisher`) on `USER_REGISTERED`, `USER_LOGIN`, `USER_DELETED`, `CREDIT_DEDUCTION`, and `CREDIT_ADDED`.
- Uses **Spring Cache backed by Redis** (`RedisConfig`, `@EnableCaching`) to cache user existence and credit balances.

#### Endpoints (`UserController` — `/api/users`)

| Method & Path | Filter / Interceptor | Request / Headers | Response | Working |
| :--- | :--- | :--- | :--- | :--- |
| `POST /api/users/save` | `Filters` only (`AuthInterceptor` excluded) | Header `X-Microservice-Name`, Body `UserRequestDTo` (`Name`, `UserEmail`, `providerSubject`) | `UserResponseDTO` (`Name`, `Message`) | Upserts user by `providerSubject`, initializes `10` credits if new/null, updates `lastOnline` & `isDeleted=false`, evicts caches, emits `USER_LOGIN` / `USER_REGISTERED` audit event. |
| `GET /api/users/{providerSubject}` | `Filters` + `AuthInterceptor` | Header `X-Microservice-Name`, `X-User-Auth`, Path `providerSubject` | `200 "User Present"` or `404 "User not present"` | Checks active user existence (cached in `"User"`). |
| `PATCH /api/users/{id}` | `Filters` + `AuthInterceptor` | Header `X-Microservice-Name`, `X-User-Auth`, Path `id` | `UserResponseDTO` | Soft-deletes user (`isDeleted = true`), evicts all `"User"` and `"UserCredit"` entries, emits `USER_DELETED` audit event. |
| `GET /api/users/credits` | `Filters` + `AuthInterceptor` | Header `X-Microservice-Name`, `X-User-Auth` | `BigDecimal` | Returns user credit balance (cached in `"UserCredit"`). |
| `PUT /api/users/credits/removed` | `Filters` + `AuthInterceptor` | Header `X-Microservice-Name`, `X-User-Auth`, Body `UserCredituseDTO` | `void` (`200 OK`) | Deducts `credit` (clamped at `0`), evicts `"UserCredit"`, emits `CREDIT_DEDUCTION` audit event. |
| `PUT /api/users/credits/add` | `Filters` + `AuthInterceptor` | Header `X-Microservice-Name`, `X-User-Auth`, Body `UserCredituseDTO` | `void` (`200 OK`) | Adds `credit`, evicts `"UserCredit"`, emits `CREDIT_ADDED` audit event. |

---

### 4. `audit` (Activity Audit & Chat History — Port `8236`)

**Responsibilities:**
- Persists `UserActivity` records in MySQL (`user_activities` table) from both REST calls and Kafka (`UserAuditEventConsumer` listening to `User-Audit-Event`).
- **Idempotent Activity Merging (`AuditService.recordOrMergeActivity`)**: Uses `activityId` as a correlation key so partial updates from `AiModel` (prompt, code snippet, AI response, serialized `userChatHistory`, `tokenUsedNow`) and `Usermanagement` (updated `tokenLeft` after credit deduction) merge into a single `UserActivity` row without overwriting specific chat `activityType`s (e.g., `CODE_CHAT`, `CHAT`) with generic `CREDIT_DEDUCTION`.

#### Endpoints (`AuditController` — `/api/audit`)

| Method & Path | Request | Response | Working |
| :--- | :--- | :--- | :--- |
| `POST /api/audit/activities` | JSON `UserAuditEventDTO` | `201 Created` (`UserActivityResponseDTO`) | Records or merges an audit activity by `activityId`. |
| `GET /api/audit/activities` | — | `200 OK` (`List<UserActivityResponseDTO>`) | Returns all activities ordered by `createdAt DESC, id DESC`. |
| `GET /api/audit/activities/user/{userId}` | Path `userId` | `200 OK` (`List<UserActivityResponseDTO>`) | Returns all activities for a user ordered by newest first. |
| `GET /api/audit/activities/user/{userId}/chat-history` | Path `userId` | `200 OK` (`List<UserChatHistoryItemDTO>`) | Filters user activities containing prompt, code, AI response, or chat history JSON. |
| `GET /api/audit/activities/user/{userId}/summary` | Path `userId` | `200 OK` (`UserAuditSummaryDTO`) | Computes `totalTokensUsed`, latest non-null `tokenLeft`, `totalActivities`, and `lastActivityAt`. |

---

### 5. `Transactions` (Token Transaction Ledger — Port `9870`)

**Responsibilities:**
- **Purely event-driven microservice** (exposes **no HTTP/REST endpoints**).
- `TokenLogsConsumer` listens to Kafka topic `Token-Transaction-Event` (consumer group `Transaction-Logs`).
- Maps `TransactionRequestDTO` (`userid`, `amount`, `localDateTime`, `status`) to `Transactions` entity and persists it to MySQL via `TransactionService.createTransaction(...)`.
- `TransactionService` also provides `DeleteTransactions(Long id)` for internal/service-layer soft-lookup deletion.

---

## Exceptions & Error Handling

### 1. `AICodeTesting` (`GlobalExceptionHandler` & `ErrorLoggingService`)

All exceptions (including interceptor and filter errors via `JwtAuthenticationFilter` -> `HandlerExceptionResolver`) are serialized as `ApiErrorResponse`:

```json
{
  "status": 429,
  "error": "RATE_LIMIT_EXCEEDED",
  "reason": "Rate limit exceeded. Try again after 24 seconds.",
  "timestamp": "2026-12-08T00:00:00Z"
}
```

Whenever `persistError = true`, `GlobalExceptionHandler` invokes `ErrorLoggingService.recordError(...)` (`Propagation.REQUIRES_NEW`) to upsert the latest user snapshot into `user_errors` and append a row to `error_logs` (using `"GUEST:<ip>"` when unauthenticated). Persistence failures are caught and logged so they never mask the API error response. If an SSE response is already committed, JSON serialization is suppressed.

| Exception / Trigger | HTTP Status | Error Code | Extra Behavior |
| :--- | :--- | :--- | :--- |
| `UnauthorizedException` | `401 Unauthorized` | `AUTH_REQUIRED` | Thrown by `JwtTokenService` / `JwtAuthenticationFilter` (invalid/expired/revoked/unrecognized JWT), `TokenIntercepter`, `TestingController`, `TestingService`. |
| `InvalidRequestException` | `400 Bad Request` | `INVALID_REQUEST` | Thrown by `ValidationSupport` (null/blank fields, missing `code` & `userInput`) or `TestingService` (negative `requiredCredits`). |
| `MissingServletRequestParameterException`, `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException` | `400 Bad Request` | `INVALID_REQUEST` | Handled by `GlobalExceptionHandler.handleBadRequestExceptions`. |
| `InsufficientCreditsException` | `402 Payment Required` | `INSUFFICIENT_CREDITS` | Thrown by `TokenIntercepter` when user credits `< 0.5` (`/code/Codetalk`) or `< 0.1` (`/code/talk`). |
| `AccessDeniedException` | `403 Forbidden` | `ACCESS_DENIED` | Handled by `GlobalExceptionHandler.handleAccessDenied`. |
| `ResourceNotFoundException` | `404 Not Found` | `RESOURCE_NOT_FOUND` | Thrown by `ExternalServiceSupport` when a downstream service returns `404`. |
| `RateLimitExceededException` | `429 Too Many Requests` | `RATE_LIMIT_EXCEEDED` | Thrown by `RateLimitingInterceptor`; adds `Retry-After` HTTP header. |
| `PublicEndpointLimitException` | `429 Too Many Requests` | `PUBLIC_LIMIT_REACHED` | Thrown by `PublicLimitingInterceptor` when guest IP exceeds `spring.public.endpoint.limit` (`3`). |
| `ExternalServiceException` | Downstream status, `502`, or `503` | `EXTERNAL_SERVICE_ERROR` | Thrown by `RateLimitingService` (`503` on Redis failure/malformed response), `AiModelService` (`502` on transport error), `ExternalServiceSupport` (downstream HTTP/`RestClientException`). |
| `AiStreamingException` | `502 Bad Gateway` | `AI_STREAM_ERROR` | Thrown by `AiModelService.streamResponse` on `IOException` while reading/flushing SSE stream. |
| `RestClientResponseException` / `RestClientException` | Downstream status / `502` | `EXTERNAL_SERVICE_ERROR` | Caught directly by `GlobalExceptionHandler` during streaming/REST calls. |
| `DataAccessException` | `503 Service Unavailable` | `DATABASE_ERROR` | Persistence error (`persistError = false` to avoid secondary DB writes). |
| `Exception` (fallback) | `500 Internal Server Error` | `INTERNAL_SERVER_ERROR` | Unhandled exceptions. |
| `OAuth2AuthenticationException` | OAuth2 login failure | `invalid_request` / `user_info_missing` / `user_registration_failed` | Thrown by `CustomOidcUserService` if OIDC payload is missing or `RegisterAndUpdateUser` fails. |

### 2. `Usermanagement` Exceptions
- `Filters`: Returns `403 Forbidden` JSON (`{"Error":"bad Request","Reason":"No Direct Calls"}`) if `X-Microservice-Name` header is missing or not `"AICODETESTING"`.
- `AuthInterceptor`: Sets `401 Unauthorized` and aborts if `X-User-Auth` is blank or user does not exist / is soft-deleted.
- `UserService`: Throws `RuntimeException("User Not Found")` / `RuntimeException("User not Found")` in `SoftDeleteUsers`, `getUserCredits`, `subtractUserCredit`, and `AddUserCredits` when no active user matches.
- `TokenEventConsumer` & `AuditEventPublisher`: Catch and log `JacksonException` on malformed Kafka JSON payloads.

### 3. `AiModel` Exceptions
- `SafeGuardAdvisor`: Blocks LLM prompts containing words from `LLM_BLOCKED_WORDS`.
- `ChatService`, `AuditEventPublisher`, `TokenEventPublisher`, `TokenLogsPublisher`: Catch and log `JacksonException` / chat memory retrieval exceptions so stream tracking and publishing do not crash unexpectedly.

### 4. `audit` Exceptions
- `AuditService.recordOrMergeActivity`: Throws `IllegalArgumentException("userId must not be blank")` if `event == null` or `userId` is blank.
- `UserAuditEventConsumer`: Catches and logs `JacksonException` and `IllegalArgumentException` when consuming `User-Audit-Event`.

### 5. `Transactions` Exceptions
- `TransactionService.DeleteTransactions`: Throws `RuntimeException("Transaction Id is Invalid")` if no active transaction matches `id`.
- `TokenLogsConsumer`: Catches and logs `JacksonException` when consuming `Token-Transaction-Event`.

---

## End-to-End Request Flows

### Flow 1: Google OIDC Login & JWT Issuance
1. Client initiates Google OAuth2 login via `AICodeTesting`.
2. `CustomOidcUserService.loadUser(...)` loads the Google OIDC user, calls `JwtTokenService.issueAndStoreToken(...)` to sign an HS256 JWT (`sub`, `iss=aicodetesting`, `jti`, `iat`, `exp`, `email`, `name`) and upserts its SHA-256 `token_hash` and `jti` into `user_jwt_tokens`.
3. `CustomOidcUserService` calls `TestingService.RegisterAndUpdateUser(...)` -> `POST Usermanagement /api/users/save` (`X-Microservice-Name: AICODETESTING`), creating/updating the user (granting `10` initial credits if new), evicting Redis caches, and emitting `USER_REGISTERED` / `USER_LOGIN` to Kafka `User-Audit-Event` -> persisted by `audit`.
4. `SecurityConfig` `oidcJwtSuccessHandler` stores the JWT in HTTP session (`CESTER_JWT`) and sets an `HttpOnly`, `SameSite=Lax` cookie `CESTER_JWT`, then redirects to `/api/testing/auth/callback`.

### Flow 2: Authenticated Code Analysis / Chat (`/api/testing/code/Codetalk` & `/code/talk`)

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant GW as AICodeTesting (:8080)
    participant Redis as Redis (:6379)
    participant UM as Usermanagement (:9090)
    participant AI as AiModel (:8170)
    participant Kafka as Kafka
    participant Audit as audit (:8236)
    participant Tx as Transactions (:9870)

    User->>GW: POST /api/testing/code/Codetalk (CESTER_JWT cookie/Bearer)
    GW->>GW: JwtAuthenticationFilter verifies HS256 sig & user_jwt_tokens
    GW->>Redis: RateLimitingInterceptor runs atomic Lua script (8 req / 30s)
    Redis-->>GW: "current:ttl" (allowed <= 8)
    GW->>UM: TokenIntercepter -> GET /api/users/credits (X-User-Auth)
    UM->>Redis: Check "User" & "UserCredit" caches (fallback MySQL)
    UM-->>GW: Credit balance (>= 0.5 for Codetalk / >= 0.1 for talk)
    GW->>AI: POST /api/AiModel/Codechat (X-User-Auth, SSE)
    AI->>AI: PromptChatClient (Gemini) + JdbcChatMemory + VectorStore RAG
    AI->>Kafka: Publish initial User-Audit-Event (activityId, status pending)
    AI-->>GW: Stream tokens via CodingChatClient (Groq/Qwen + SafeGuardAdvisor)
    GW-->>User: Forward SSE stream
    AI->>Kafka: On complete: publish Token-Event, Token-Transaction-Event, User-Audit-Event
    Kafka-->>UM: Token-Event -> subtractUserCredit() -> evict "UserCredit" -> emit CREDIT_DEDUCTION to User-Audit-Event
    Kafka-->>Tx: Token-Transaction-Event -> persist Transactions row
    Kafka-->>Audit: User-Audit-Event -> merge AiModel & Usermanagement events by activityId
```

### Flow 3: Guest Preview Flow (`/api/testing/public/codetalk`)
1. `SecurityConfig` permits `/api/testing/public/**` without authentication.
2. `PublicLimitingInterceptor` calls `PublicEndpointService.check(ipAddress, endpoint)` against MySQL table `PUBLIC_ENDPOINT_LIMIT`:
   - Increments `HEADCOUNT`; once `HEADCOUNT > 3` (`spring.public.endpoint.limit=3`), sets `STATUS = RESTRICTED` and throws `PublicEndpointLimitException` (`429 PUBLIC_LIMIT_REACHED`).
3. `TestingController` forwards `UserChatRequest` to `AiModel /api/AiModel/guest/Codechat`.
4. `AiModel` runs `PromptChatClient` + `SafeGuardAdvisor` + `CodingChatClient` (no RAG, no credit deduction) and publishes audit snapshots under `userId = "Guest"`.

---

## Caching in `Usermanagement`

`Usermanagement` uses Spring's declarative caching (`@EnableCaching` on `UsermanagementApplication` and `RedisConfig`) backed by **Redis** (an in-memory data store) via `RedisCacheManager` (`SPRING_CACHE_TYPE=redis` in `.env`, configurable via `SPRING_CACHE_TYPE`).

### Cache Configuration (`RedisConfig.java`)
- **Default Cache TTL**: `10 minutes` (`RedisCacheConfiguration.defaultCacheConfig().entryTtl(Duration.ofMinutes(10))`).
- **Custom Cache `"User"` TTL**: `2 minutes` (`Duration.ofMinutes(2)`).
- **Cache `"UserCredit"` TTL**: Uses default `10 minutes`.

### Cache Annotations & Lifecycle (`UserService.java`)

| Cache Name | Key | Populated By (`@Cacheable`) | Evicted By (`@CacheEvict` / `@Caching`) | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `"User"` | `#Subject` (provider subject) | `findUserBySubject(String Subject)` -> caches `boolean` | `RegisterAndUpdateUser` (key `#subject`), `SoftDeleteUsers` (`allEntries = true`) | Speeds up `AuthInterceptor` on every internal request and `GET /api/users/{providerSubject}` without hitting MySQL on each call. |
| `"UserCredit"` | `#Userid` (provider subject) | `getUserCredits(String Userid)` -> caches `BigDecimal` | `RegisterAndUpdateUser` (key `#subject`), `SoftDeleteUsers` (`allEntries = true`), `subtractUserCredit` (key `#userCredituseDTO.userid`), `AddUserCredits` (key `#userCredituseDTO.userid`) | Speeds up `TokenIntercepter` credit checks (`GET /api/users/credits`) while ensuring immediate invalidation whenever credits change or users are modified/deleted. |

---

## Lua Script Rate Limiting in `AICodeTesting`

`AICodeTesting` enforces a **distributed, atomic fixed-window rate limit** using Redis and a Lua script inside `RateLimitingService.java` (invoked by `RateLimitingInterceptor` for `/api/testing/code/**` and `/api/testing/audit/**`).

### The Lua Script

```lua
local current = redis.call('INCR', KEYS[1]);
if current == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]); end;
local ttl = redis.call('TTL', KEYS[1]);
return tostring(current) .. ':' .. tostring(ttl);
```

### How It Works
1. **Key Format (`KEYS[1]`)**:
   ```text
   AiCodeTesting:rate:<endpoint>:<clientIp_with_colons_replaced_by_underscores>
   ```
   (Replacing `:` with `_` prevents IPv6 colons from conflicting with Redis key delimiters.)
2. **Window & Limit**:
   - `ARGV[1]`: `"30"` (`WINDOW_SECONDS = 30`).
   - Configured limit: `endpoints.redis.rate.limit=8` (**8 requests per 30-second window** per endpoint + client IP).
3. **Why Lua**:
   - Redis executes the entire Lua script **atomically** in a single command (`EVAL`/`EVALSHA`), preventing race conditions where `INCR` returns `1` and a crash or concurrent request prevents `EXPIRE` from being set (which would leave a permanent key), and guaranteeing a consistent `TTL` read in the same step.
4. **Result Parsing & Enforcement**:
   - The script returns `"<current>:<ttl>"`.
   - `RateLimitingService` splits on `:`, computes `ttl = Math.max(Long.parseLong(values[1]), 1)`, and builds `RateLimitingResult(current <= limit, limit, Math.max(limit - current, 0), ttl)`.
   - If `!allowed` (`current > 8`), `RateLimitingInterceptor` throws `RateLimitExceededException(retryAfterSeconds)`, which `GlobalExceptionHandler` converts into `429 Too Many Requests` with a `Retry-After` header.
   - If Redis is unreachable or returns a malformed value, `RateLimitingService` throws `ExternalServiceException` (`503 Service Unavailable`).

---

## Local Installation & Running the Application

### Option 1: Full Stack via Docker Compose (Recommended)

**Prerequisites:**
- Docker Engine & Docker Compose (`docker compose`)

**Steps:**
1. Clone the repository and navigate to the project root:
   ```bash
   git clone <your-repo-url>
   cd AiCodeTesting
   ```
2. Create or verify the root `.env` file with all required environment variables (see [Environment Variables Reference](#environment-variables-reference)).
3. Build and start all infrastructure containers (`mysql`, `mariadb`, `redis`, `kafka`), the 5 Spring Boot microservices, and the Next.js frontend:
   ```bash
   docker compose up -d --build
   ```
   > Startup order is enforced via `depends_on` healthchecks: databases, Redis, and Kafka must pass their healthchecks before the Spring Boot microservices boot, and `frontend` starts after `aicodetesting`.
4. Access the application:
   - Frontend UI: `http://localhost:3000`
   - Gateway API (`AICodeTesting`): `http://localhost:8080`
5. Check logs or stop the stack:
   ```bash
   docker compose logs -f
   docker compose down        # stops containers while preserving named DB/cache/Kafka volumes
   ```

---

### Option 2: Docker Compose Development Mode (Live Reload)

Use `docker-compose.dev.yml` layered on top of `docker-compose.yml` to enable live rebuilds/restarts when editing backend or frontend code on your host machine:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
```

- **Backend services (`aimodel`, `audit`, `transactions`, `usermanagement`, `aicodetesting`)** target the `dev` stage of `Dockerfile.backend` (`maven:3.9.9-eclipse-temurin-21`) and run a watch loop that polls `/app/src` and `/app/pom.xml` every 2 seconds, rebuilds (`mvn -B -DskipTests package`), and restarts `/tmp/app.jar` automatically.
- **Frontend (`frontend`)** targets the `dev` stage of `frontend/Dockerfile` (`node:22-alpine`) and runs `npm run dev` with polling enabled (`WATCHPACK_POLLING=true`, `CHOKIDAR_USEPOLLING=true`).

---

### Option 3: Running Services Locally on Host (Infra in Docker)

**Prerequisites:**
- **Java 21** (JDK 21)
- **Maven** (or each service's Maven Wrapper: `./mvnw` / `mvnw.cmd`)
- **Node.js 22+** & **npm**
- **Docker** (to run MySQL, MariaDB, Redis, and Kafka)

**Steps:**
1. **Start infrastructure containers only:**
   ```bash
   docker compose up -d mysql mariadb redis kafka
   ```
2. **Load or export the environment variables** from `.env` into your shell, paying attention to host-exposed ports when running outside the Docker network:
   - **MySQL** is exposed on host port **`3307`** (`3307:3306` in `docker-compose.yml`), whereas `application.properties` defaults to `localhost:3306`. Set:
     ```bash
     SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3307/cester?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false
     ```
     (for `AICodeTesting`, `Usermanagement`, `audit`, and `Transactions`).
   - **MariaDB** is exposed on host port **`3308`** (`3308:3306`), matching `AiModel`'s `application.properties` default (`jdbc:mariadb://localhost:3308/${MARIADB_DATABASE}`).
   - **Kafka** exposes its external listener on host port **`9094`** (`EXTERNAL://localhost:9094`), whereas `application.properties` defaults to `localhost:9092`. Set:
     ```bash
     SPRING_KAFKA_BOOTSTRAP_SERVERS=localhost:9094
     ```
   - **Redis** is exposed on `${REDIS_PORT}` (`6379`) on `localhost`.
3. **Build and run the 5 Spring Boot microservices** (each in its own terminal using Maven or `./mvnw` / `mvnw.cmd`):
   ```bash
   # Optional: build all modules from the project root
   mvn -B -DskipTests package

   # Run each microservice in a separate terminal:
   cd Usermanagement && ./mvnw spring-boot:run
   cd audit && ./mvnw spring-boot:run
   cd Transactions && ./mvnw spring-boot:run
   cd AiModel && ./mvnw spring-boot:run
   cd AICodeTesting && ./mvnw spring-boot:run
   ```
4. **Configure and run the Next.js frontend:**
   Ensure `frontend/.env.local` contains:
   ```env
   BACKEND_URL=http://localhost:8080
   NEXT_PUBLIC_BACKEND_URL=http://localhost:8080
   ```
   Then install dependencies and start the dev server:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

---

### Option 4: Building & Running the Docker Images Directly (`docker build` / `docker run`)

The repository provides two multi-stage Dockerfiles:
- [`Dockerfile.backend`](Dockerfile.backend): Builds any of the 5 Spring Boot microservices (`eclipse-temurin:21-jre-jammy` runtime, running `java -jar /app/app.jar` as non-root `appuser`) using `--build-arg SERVICE_DIR=<dir>`.
- [`frontend/Dockerfile`](frontend/Dockerfile): Builds the Next.js frontend (`node:22-alpine` runtime, running `npm run start` on port `3000` as non-root `nextjs`) using `--build-arg NEXT_PUBLIC_BACKEND_URL=...`.

#### 1. Start Infrastructure Containers on the Shared Network
```bash
docker compose up -d mysql mariadb redis kafka
```
*(This creates the `aicodetesting_app-network` bridge network with containers named `aicodetesting-mysql`, `aicodetesting-mariadb`, `aicodetesting-redis`, and `aicodetesting-kafka` — or their Compose service aliases `mysql`, `mariadb`, `redis`, `kafka`.)*

#### 2. Build the Application Docker Images
```bash
# Backend microservice images (run from project root)
docker build -f Dockerfile.backend --build-arg SERVICE_DIR=AiModel        -t cester-aimodel:latest .
docker build -f Dockerfile.backend --build-arg SERVICE_DIR=audit          -t cester-audit:latest .
docker build -f Dockerfile.backend --build-arg SERVICE_DIR=Transactions   -t cester-transactions:latest .
docker build -f Dockerfile.backend --build-arg SERVICE_DIR=Usermanagement -t cester-usermanagement:latest .
docker build -f Dockerfile.backend --build-arg SERVICE_DIR=AICodeTesting  -t cester-aicodetesting:latest .

# Frontend image
docker build -f frontend/Dockerfile --build-arg NEXT_PUBLIC_BACKEND_URL=http://localhost:8080 -t cester-frontend:latest ./frontend
```

#### 3. Run the Built Images
Attach every container to the same Docker network (`aicodetesting_app-network`) and pass `.env` plus container-to-container service URLs:

```bash
# AiModel (:8170)
docker run -d --name aicodetesting-aimodel --network aicodetesting_app-network --env-file .env \
  -p 8170:8170 \
  -e SERVER_PORT=8170 \
  -e SPRING_DATASOURCE_URL="jdbc:mariadb://mariadb:3306/cesterusers?createDatabaseIfNotExist=true" \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD=<your-mariadb-password> \
  -e SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  -e SPRING_AI_GOOGLE_GENAI_CHAT_MODEL=gemini-3.5-flash-lite \
  -e SPRING_AI_OPENAI_EMBEDDING_MODEL=nvidia/nemotron-3.5-embed-1b:free \
  cester-aimodel:latest

# audit (:8236)
docker run -d --name aicodetesting-audit --network aicodetesting_app-network --env-file .env \
  -p 8236:8236 \
  -e SERVER_PORT=8236 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://mysql:3306/cester?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false" \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD=<your-mysql-password> \
  -e SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  cester-audit:latest

# Transactions (:9870)
docker run -d --name aicodetesting-transactions --network aicodetesting_app-network --env-file .env \
  -p 9870:9870 \
  -e SERVER_PORT=9870 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://mysql:3306/cester?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false" \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD=<your-mysql-password> \
  -e SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  cester-transactions:latest

# Usermanagement (:9090)
docker run -d --name aicodetesting-usermanagement --network aicodetesting_app-network --env-file .env \
  -p 9090:9090 \
  -e SERVER_PORT=9090 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://mysql:3306/cester?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false" \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD=<your-mysql-password> \
  -e SPRING_DATA_REDIS_HOST=redis \
  -e SPRING_DATA_REDIS_PORT=6379 \
  -e SPRING_KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  cester-usermanagement:latest

# AICodeTesting Gateway (:8080)
docker run -d --name aicodetesting-gateway --network aicodetesting_app-network --env-file .env \
  -p 8080:8080 \
  -e SERVER_PORT=8080 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://mysql:3306/cester?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false" \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD=<your-mysql-password> \
  -e SPRING_DATA_REDIS_HOST=redis \
  -e SPRING_DATA_REDIS_PORT=6379 \
  -e SERVICES_AIMODEL_URL=http://aicodetesting-aimodel:8170 \
  -e SERVICES_AUDIT_URL=http://aicodetesting-audit:8236 \
  -e SERVICES_USERMANAGEMENT_URL=http://aicodetesting-usermanagement:9090 \
  -e APP_FRONTEND_URL=http://localhost:3000 \
  cester-aicodetesting:latest

# Frontend (:3000)
docker run -d --name aicodetesting-frontend --network aicodetesting_app-network \
  -p 3000:3000 \
  -e BACKEND_URL=http://aicodetesting-gateway:8080 \
  -e NEXT_PUBLIC_BACKEND_URL=http://localhost:8080 \
  cester-frontend:latest
```

> Tip: To rebuild and restart a single service image via Compose instead of running `docker run` manually, use `docker compose up -d --build <service>` (e.g., `docker compose up -d --build aicodetesting`).

---

## Environment Variables Reference

### Root `.env` Variables (Used by `docker-compose.yml` & Spring Boot Services)

| Variable | Example / Default | Used By | Description |
| :--- | :--- | :--- | :--- |
| `AICODETESTING_PORT` | `8080` | `AICodeTesting`, `frontend` | HTTP port for the API Gateway (`AICodeTesting`). |
| `AI_MODEL_PORT` | `8170` | `AiModel`, `AICodeTesting` | HTTP port for `AiModel`. |
| `AUDIT_SERVICE_PORT` | `8236` | `audit`, `AICodeTesting` | HTTP port for `audit`. |
| `TRANSACTION_SERVICE_PORT` | `9870` | `Transactions` | HTTP port for `Transactions`. |
| `USER_MANAGEMENT_SERVICE` | `9090` | `Usermanagement`, `AICodeTesting` | HTTP port for `Usermanagement`. |
| `MYSQL_ROOT_USER` | `root` | `mysql`, `AICodeTesting`, `Usermanagement`, `audit`, `Transactions` | MySQL username (`spring.datasource.username`). |
| `MYSQL_ROOT_PASSWORD` | `<your-mysql-password>` | `mysql`, `AICodeTesting`, `Usermanagement`, `audit`, `Transactions` | MySQL root password (`spring.datasource.password`). |
| `MYSQL_DATABASE` | `cester` | `mysql`, `AICodeTesting`, `Usermanagement`, `audit`, `Transactions` | Shared MySQL database name. |
| `MARIADB_ROOT_USER` | `root` | `mariadb`, `AiModel` | MariaDB username. |
| `MARIADB_ROOT_PASSWORD` | `<your-mariadb-password>` | `mariadb`, `AiModel` | MariaDB root password. |
| `MARIADB_DATABASE` | `cesterusers` | `mariadb`, `AiModel` | MariaDB database name for `AiModel` chat memory, blocked words, and vector store. |
| `REDIS_HOST` | `localhost` (or `redis` in Docker) | `AICodeTesting`, `Usermanagement` | Redis hostname for local runs (`docker-compose.yml` sets `SPRING_DATA_REDIS_HOST=redis`). |
| `REDIS_PORT` | `6379` | `redis`, `AICodeTesting`, `Usermanagement` | Redis host port mapping and client port. |
| `SPRING_CACHE_TYPE` | `redis` | `Usermanagement`, `AICodeTesting` | Spring Cache provider (`redis` uses `RedisCacheManager`). |
| `GOOGLE_CLIENT_ID` | `<your-google-oauth-client-id>` | `AICodeTesting` | Google OAuth2/OIDC client ID. |
| `GOOGLE_CLIENT_SECRET` | `<your-google-oauth-client-secret>` | `AICodeTesting` | Google OAuth2/OIDC client secret. |
| `JWT_SHARED_SECRET` | `<min-32-byte-secret-string>` | `AICodeTesting` | HS256 signing key for `JwtTokenService` (must be **at least 32 bytes** in UTF-8). |
| `CHAT_MODEL` | `gemini-3.5-flash-lite` | `AiModel` | Google GenAI chat model used by `PromptChatClient`. |
| `EMBEDDING_MODEL` | `nvidia/nemotron-3.5-embed-1b:free` | `AiModel` | Embedding model used for MariaDB `VectorStore` (`2048` dimensions, `cosine` distance). |
| `GEMINI_API_KEY` | `<your-gemini-api-key>` | `AiModel` | API key for Google GenAI (`spring.ai.google.genai.api-key`). |
| `GROQ_CLOUD_API` | `<your-groq-api-key>` | `AiModel` | API key for Groq OpenAI-compatible endpoint (`https://api.groq.com/openai/v1`). |
| `OPEN_ROUTER_API` | `<your-openrouter-api-key>` | `AiModel` | API key for OpenRouter embeddings (`https://openrouter.ai/api/v1`). |
| `FRONTEND_URL` | `http://localhost:3000` | `AICodeTesting` | Post-login redirect target (`APP_FRONTEND_URL` / `app.frontend.url`). |
| `NEXT_PUBLIC_BACKEND_URL` | `http://localhost:8080` | `frontend` | Browser-accessible URL for `AICodeTesting`. |

### Additional Service & Frontend Variables

- **`frontend/.env.local`**:
  - `BACKEND_URL` (e.g., `http://localhost:8080` locally, overridden in Docker to `http://aicodetesting:${AICODETESTING_PORT}`): Used by Next.js server-side proxy routes (`frontend/lib/server-proxy.js`).
  - `NEXT_PUBLIC_BACKEND_URL` (e.g., `http://localhost:8080`): Build-time/public backend URL.
- **Docker-Injected Spring Overrides (`docker-compose.yml`)**:
  - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
  - `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT`
  - `SPRING_KAFKA_BOOTSTRAP_SERVERS` (`kafka:9092` inside Docker; use `localhost:9094` from host)
  - `SERVICES_AIMODEL_URL`, `SERVICES_AUDIT_URL`, `SERVICES_USERMANAGEMENT_URL` (internal service URLs injected into `AICodeTesting`)
  - `APP_FRONTEND_URL` (maps to `FRONTEND_URL`)

---

## Docker Bind Mounts & Database Persistence

### 1. Database & Infrastructure Persistence (`docker-compose.yml`)

All stateful infrastructure services persist their data across container restarts and rebuilds using **Docker named volumes** (backed by the `local` driver) on the internal `app-network` bridge network:

| Service | Container Name | Named Volume -> Container Path | Data Persisted |
| :--- | :--- | :--- | :--- |
| `mysql` (`mysql:8.4`) | `aicodetesting-mysql` | `mysql_data:/var/lib/mysql` | Relational tables for `AICodeTesting` (`PUBLIC_ENDPOINT_LIMIT`, `user_jwt_tokens`, `user_errors`, `error_logs`, Flyway history), `Usermanagement` (`User Details`, `AuditLogs`), `audit` (`user_activities`), and `Transactions` (`Transactions`). |
| `mariadb` (`mariadb:11.8`) | `aicodetesting-mariadb` | `mariadb_data:/var/lib/mysql` | `AiModel` database (`cesterusers`) storing `LLM_BLOCKED_WORDS` (Flyway), Spring AI `spring_ai_chat_memory`, and MariaDB `VectorStore` embeddings. |
| `redis` (`redis:7-alpine`) | `aicodetesting-redis` | `redis_data:/data` | Redis AOF persistence (`redis-server --appendonly yes`) for rate-limiting counters and `Usermanagement` cache entries. |
| `kafka` (`apache/kafka:3.9.0`) | `aicodetesting-kafka` | `kafka_data:/var/lib/kafka/data` | Kafka KRaft broker metadata, topic partitions (`Token-Event`, `Token-Transaction-Event`, `User-Audit-Event`), and event logs. |

> Note: Running `docker compose down` preserves these named volumes. Only `docker compose down -v` will delete persisted database, Redis, and Kafka data.

### 2. Development Bind Mounts (`docker-compose.dev.yml`)

When running in development mode (`docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build`), source files are bind-mounted from the host into containers for reload without rebuilding full Docker images:

| Service | Host Bind Mount -> Container Path | Additional Volume / Polling Settings | Purpose |
| :--- | :--- | :--- | :--- |
| `aimodel` | `./AiModel/src:/app/src`<br>`./AiModel/pom.xml:/app/pom.xml` | `maven_repo:/root/.m2` | Live source & POM reload; shared Maven dependency cache (`maven_repo`) prevents re-downloading JARs on rebuilds. |
| `audit` | `./audit/src:/app/src`<br>`./audit/pom.xml:/app/pom.xml` | `maven_repo:/root/.m2` | Same Maven watch-and-restart loop (`x-java-dev`). |
| `transactions` | `./Transactions/src:/app/src`<br>`./Transactions/pom.xml:/app/pom.xml` | `maven_repo:/root/.m2` | Same Maven watch-and-restart loop (`x-java-dev`). |
| `usermanagement` | `./Usermanagement/src:/app/src`<br>`./Usermanagement/pom.xml:/app/pom.xml` | `maven_repo:/root/.m2` | Same Maven watch-and-restart loop (`x-java-dev`). |
| `aicodetesting` | `./AICodeTesting/src:/app/src`<br>`./AICodeTesting/pom.xml:/app/pom.xml` | `maven_repo:/root/.m2` | Same Maven watch-and-restart loop (`x-java-dev`). |
| `frontend` | `./frontend:/app` | Anonymous volumes `/app/node_modules` and `/app/.next`<br>`WATCHPACK_POLLING=true`<br>`CHOKIDAR_USEPOLLING=true` | Mounts host Next.js code while isolating container-installed `node_modules` and `.next` build artifacts from host OS conflicts; polling ensures reliable file watching on Windows/macOS Docker mounts. |
