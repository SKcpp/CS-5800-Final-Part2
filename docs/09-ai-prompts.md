# 9. AI-assisted development: prompts and instructions

**Tool:** Claude (Anthropic), model Claude Opus 5.5, in the Claude app with a code workspace.
**Role of the AI:** wrote the code, tests and documents. **Role of the student:** set goals and
constraints, reviewed and ran everything, and is responsible for the result.

## 9.1 Prompts given to the AI 

> **Prompt 1:** *(uploaded the assignment brief `CS_2026_Final.docx and code`) "can you refactor my code"*

> **Prompt 2:** "can you show the code and each file"

(The AI built a browsable page of every source file.)

> **Prompt $:** "The patterns we learned in class are: Builder, Singleton, Factory, Prototype, Abstract
> Factory, Adapter, Bridge, Decorator, Facade, Flyweight, Composite, Proxy, Chain of Responsibility,
> Command, Interpreter, Iterator, Mediator, Memento, Observer, State, Strategy, Template, and Visitor"

(The AI mapped the documented patterns to this list, so only listed patterns are counted.)

> **Prompt 5:** "get rid of the package for all code"; then, asked to clarify, chose "Remove all package lines".

(Every Java file now uses the default package, directly in `src/main/java` or `src/test/java`; this was
applied to both tagged versions.)

> **Prompt 7:** "let just start with part 2 for now"

(The AI added the `web-ui` module: one page served on port 8080 that calls the three REST APIs, plus
CORS support in `RestServer`, `GET /users`, and tests AT12–AT13.)

## 9.2 Stage instructions the AI worked from

**Stage A: design**
> Design a distributed Java 21 system about TV shows, unrelated to Part 1, with: at least one call
> to an open public API (TVmaze, no key needed), one REST API we create, and RabbitMQ. Split it
> into services by responsibility and data ownership, and list which interactions are sync and
> which are async.

**Stage B: refactor
> Refactor without changing the REST contract: extract a common module (typed event records,
> routing keys, a broker interface with RabbitMQ and in-memory versions, a template-method message
> handler with idempotency, a REST server builder). Replace the remaining sync service-to-service
> commands with events. In catalog, separate the TVmaze adapter, a circuit breaker and a caching
> proxy. In notification, use a chain of filters, strategy channels and a factory. Use constructor
> injection with a composition root per service. Run the same acceptance scenarios on both
> brokers; add unit tests per pattern; add Docker Compose.

## 9.3 Decisions made along the way

| Decision | Reason |
|---|---|
| Plain Java (JDK HTTP server), no Spring | Every pattern and every network call is visible in code that can be explained on video. |
| TVmaze | Free, open, no API key, stable JSON. |
| RabbitMQ (not Kafka) | Work-queue semantics (ack per message, competing consumers) fit "deliver each alert once". There is no need for Kafka's replayable log. |
| In-memory stores | Keeps the focus on service boundaries; each store is behind a repository so a database can be added per service. |
| Fake TVmaze in tests | Tests must be repeatable offline; the fake serves TVmaze's real JSON format so the adapter is really exercised. |
| Demo endpoint `replay-latest` | Real shows rarely air during a 10-minute recording. |
