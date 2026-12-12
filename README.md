# ShowPulse: new-episode alerts (Part 2, distributed)

Follow any TV show and get an alert when a new episode airs: in the app, by email or through a
webhook, with optional quiet hours. Show data comes from the open **TVmaze API**. Three services
talk through a **REST API** and **RabbitMQ**.

```
client ──REST──▶ subscription-service ──REST (validate show)──▶ catalog-service ──HTTPS──▶ TVmaze
                    │   ▲                                         │   ▲
   subscription.created │                                           │   │ subscription.created
                    ▼   │ episode.aired                 episode.aired │   │
                ┌───────────────── RabbitMQ (topic exchange showpulse.events) ─────────────────┐
                └──────────────────────────────── notification.requested ──▶ notification-service ──▶ email / webhook / inbox
```

| Service | Port | Responsibility |
|---|---|---|
| `catalog-service` | 8081 | TVmaze lookups (adapter, caching proxy, circuit-breaker decorator); detects newly aired episodes |
| `subscription-service` | 8082 | **Our REST API**: users, delivery preferences, subscriptions; fans out alerts |
| `notification-service` | 8083 | Filters, delivers (in-app / email / webhook) and stores alerts |
| `web-ui` | 8080 | **Browser front end**: one page that calls the three REST APIs (search, follow, simulate an episode, live inbox) |
| `common` | (library) | Event contracts, RabbitMQ/in-memory broker, message-handler template, REST server builder |

Each module keeps its classes directly in `src/main/java/` (and tests in `src/test/java/`): the code
uses Java's default package, with no `package` statements.

## Run it

### Option A: Docker (everything)
```bash
docker compose up --build
# Web UI: http://localhost:8080     RabbitMQ dashboard: http://localhost:15672 (guest / guest)
scripts/demo.sh severance          # in a second terminal: walks through the whole flow
```

### Option B: local Java (Java 21 + Maven 3.9), no Docker needed
```bash
brew install rabbitmq && brew services start rabbitmq   # or: docker compose up -d rabbitmq
mvn package
bash scripts/run-local.sh          # starts the three services and the web UI
```
Then open **http://localhost:8080** for the web UI, or run `bash scripts/demo.sh severance` in a
second terminal for the same flow from the command line.

## Tests

```bash
docker compose up -d rabbitmq      # needed for the RabbitMQ acceptance run
mvn test
```

| Suite | Where | Count |
|---|---|---|
| **Acceptance**, in-memory broker | `acceptance-tests/src/test/java/ShowPulseAcceptanceTest` | 11 scenarios (AT1–AT11) |
| **Acceptance**, real RabbitMQ | `acceptance-tests/src/test/java/ShowPulseRabbitMqAcceptanceTest` | the same 11, through RabbitMQ (skipped if RabbitMQ is not running) |
| **Acceptance**, web UI | `acceptance-tests/src/test/java/WebUiAcceptanceTest` | 2 (AT12–AT13) |
| **Unit** | `*/src/test/java` in each module | 37 |

The acceptance tests start all three services in one JVM on random ports, with a **fake TVmaze**
that serves TVmaze's real JSON format and a controllable clock, so "a new episode airs" can be
tested in milliseconds and offline. They only use the services' public REST APIs.

## Documentation

| Document | Contents |
|---|---|
| [docs/01-context-and-requirements.md](docs/01-context-and-requirements.md) | Context, why distributed, functional and non-functional requirements |
| [docs/02-use-cases.md](docs/02-use-cases.md) | Use case diagram and descriptions |
| [docs/03-architecture.md](docs/03-architecture.md) | Service boundaries, data ownership, sync vs async, reliability, deployment |
| [docs/04-uml.md](docs/04-uml.md) | Class diagrams per service, sequence diagrams, circuit breaker states |
| [docs/05-api.md](docs/05-api.md) | REST API reference and event contracts |
| [docs/06-design-patterns.md](docs/06-design-patterns.md) | The nine patterns: where they are and why they fit |
| [docs/07-refactoring.md](docs/07-refactoring.md) | Before / after / benefit, with numbers |
| [docs/08-message-flow.md](docs/08-message-flow.md) | How the final code handles a request end to end |
| [docs/09-ai-prompts.md](docs/09-ai-prompts.md) | Prompts and instructions used with the AI |
