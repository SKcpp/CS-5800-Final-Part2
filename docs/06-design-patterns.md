# 6. Design patterns

ShowPulse uses **nine** patterns from the course list (seven required). On top of those it uses
three distributed-system patterns that are not on the list: Circuit Breaker, Repository and
Database per Service. Class comments name each pattern in capitals (search for e.g. `ADAPTER pattern`).

| # | Pattern | Category | Where |
|---|---|---|---|
| 1 | Adapter | Structural (GoF) | `TvMazeShowProvider` |
| 2 | Proxy (caching) | Structural (GoF) | `CachingShowProvider` |
| 3 | Decorator | Structural (GoF) | `ResilientShowProvider` (adds a circuit breaker) |
| 4 | Observer (as publish/subscribe across services) | Behavioral (GoF) | `MessageBroker`, `RabbitMqBroker`, `InMemoryBroker`, the 3 handlers |
| 5 | Template Method | Behavioral (GoF) | `MessageHandler` and its 3 subclasses |
| 6 | Chain of Responsibility | Behavioral (GoF) | `NotificationFilter`, `DuplicateFilter`, `QuietHoursFilter` |
| 7 | Strategy | Behavioral (GoF) | `DeliveryChannel` + 3 channels |
| 8 | Factory | Creational (GoF) | `DeliveryChannelFactory` |
| 9 | Builder | Creational (GoF) | `RestServer.Builder` |
| + | Circuit Breaker; Repository; Database per Service | Distributed / architectural (not on the course list) | `CircuitBreaker`; `*Repository` classes |

---

### 1. Adapter: `TvMazeShowProvider`
- **Problem:** TVmaze's JSON does not match what we want to show or store. The network can be in
  `network` or `webChannel`, summaries contain HTML, airstamps carry offsets, missing numbers are
  `null`, and search results are wrapped in `{score, show}`. In v1 this mapping was inline inside the
  HTTP handler, mixed with routing and caching code.
- **Solution:** private records mirror TVmaze's JSON; `toShow` and `toEpisode` convert to our
  `ShowInfo` and `EpisodeInfo`; the class implements our `ShowProvider` interface.
- **Why it fits:** It is the textbook case: an incompatible external interface adapted to the one
  our code expects. Nothing outside this class knows TVmaze exists, so switching to another source
  (e.g. TMDB) means writing another adapter. Tested in `TvMazeAdapterTest` against TVmaze-shaped JSON.

### 2. Proxy: `CachingShowProvider`
- **Problem:** Every search, subscribe and scan hit TVmaze. TVmaze has rate limits, and when it was
  down v1 could not even confirm a show it had seen a minute ago.
- **Solution:** a class with the same `ShowProvider` interface stands in front of the real provider.
  Show details and episode lists are cached for 10 minutes. If the real provider fails and an older
  copy exists, the old copy is returned.
- **Why it fits:** The proxy controls access to the real object without callers knowing; it can be
  added or removed in the composition root (`CatalogService`) without touching any caller.
  Tested in `ResilienceTest` and acceptance test AT10.

### 3. Decorator: `ResilientShowProvider`
- **Problem:** When TVmaze is down, each call waits for a timeout. Under load this ties up threads
  and keeps hitting a service that is already struggling. We needed to add fail-fast behaviour to
  TVmaze calls without changing the adapter or any caller.
- **Solution:** `ResilientShowProvider` implements `ShowProvider`, wraps another `ShowProvider`, and
  adds one responsibility: every call goes through a `CircuitBreaker`. After 3 consecutive failures the
  breaker opens and rejects calls at once for 30 seconds; then one trial call is allowed. The state
  machine is in [04-uml.md §4.7](04-uml.md#47-circuit-breaker-states).
- **Why it fits:** It is the Decorator structure: same interface, wraps a component, adds behaviour
  before and after delegating, and can be stacked. `CatalogService` stacks it:
  `new CachingShowProvider(new ResilientShowProvider(new TvMazeShowProvider(url), breaker), ttl, clock)`.
  Tested in `ResilienceTest` and AT11 (which counts that TVmaze is **not** called while the breaker is open).
- **Proxy or Decorator?** The two look alike. `CachingShowProvider` is a Proxy because it **controls
  access** to the real object: it often answers without calling it at all. `ResilientShowProvider`
  is a Decorator because it **adds behaviour** around every call.

### 4. Observer (publish/subscribe across services): `MessageBroker` over RabbitMQ
- **Problem:** Services must react to each other's events without knowing about each other.
  In v1 subscription-service called notification-service over HTTP, once per follower, so it had to
  know its URL and lost alerts when it was down.
- **Solution:** a topic exchange; publishers send to a routing key; each consumer service has its
  own durable queue. `MessageBroker` hides RabbitMQ behind two methods; `InMemoryBroker` implements
  the same interface for tests.
- **Why it fits:** It is the Observer pattern stretched across processes. Publishers are the
  subjects, and the `MessageHandler` subclasses are the observers, registered with `subscribe`. RabbitMQ
  keeps the subscriber list and does the notifying, so subjects never know their observers. Adding an "analytics-service" that listens to `episode.aired` would
  need no change to the catalog.

### 5. Template Method: `MessageHandler<T>`
- **Problem:** Every consumer needs the same steps: parse JSON, validate, skip duplicates (RabbitMQ
  delivers at least once), process, and on failure make sure a retry is possible. v1 wrote this by
  hand in each inline callback, and only partly.
- **Solution:** `handle(byte[])` is `final` and fixes the steps; subclasses implement `process()`
  and may override `validate()`. Three subclasses: `SubscriptionCreatedHandler`,
  `EpisodeAiredHandler`, `NotificationRequestedHandler`.
- **Why it fits:** The algorithm is fixed and the variation is one step, which is exactly what
  Template Method expresses. Idempotency cannot be forgotten in a new consumer. Tested in `MessagingTest`.

### 6. Chain of Responsibility: `NotificationFilter`
- **Problem:** Before sending an alert, several independent rules apply (already notified about
  this episode? inside quiet hours?), and more are likely (rate limits, muted shows). In v1 they
  were inline `if` blocks in an 86-line HTTP handler.
- **Solution:** each rule is a filter that either decides (`DROP`, `INBOX_ONLY`) or passes to the
  next. `NotificationFilter.chain(new DuplicateFilter(inbox), new QuietHoursFilter(clock))` builds it.
  No objection means `DELIVER`.
- **Why it fits:** The handler only knows "ask the chain". Rules are ordered, independent and
  individually testable. A new rule is a new class plus one argument in the composition root.

### 7. Strategy: `DeliveryChannel`
- **Problem:** "Deliver the alert" differs completely per channel (nothing extra for in-app, an
  email, an HTTP POST). v1 used `if (channel.equals("EMAIL")) … else if ("WEBHOOK") …`.
- **Solution:** `DeliveryChannel` interface with `InAppChannel`, `EmailChannel` and `WebhookChannel`.
- **Why it fits:** The algorithms are interchangeable at run time, chosen per user. Each is
  testable alone; the webhook one is tested against a real local HTTP endpoint.

### 8. Factory: `DeliveryChannelFactory`
- **Problem:** Someone has to map `ChannelType` → strategy object, and creating the channels
  (e.g. `EmailChannel` needs an `EmailGateway`) should not be the handler's job.
- **Solution:** the factory is built once with the available channels and returns the right one in
  `forType(type)`. `standard(emailGateway)` creates the default set.
- **Why it fits:** It centralises creation and selection. Adding SMS is one class plus one list
  entry; the handler and filters stay unchanged.

### 9. Builder: `RestServer.Builder`
- **Problem:** Each v1 service had one 76–98-line `handle()` method that matched paths with
  `split("/")` and `if/else`, then repeated JSON writing and error handling.
- **Solution:** `RestServer.builder(port).get("/shows/{id}", handler).post(…).start()`. The builder
  collects routes step by step; `start()` creates the immutable, running server. It also adds
  `/health`, path variables, 404/405 handling, and the `ApiException` → JSON error mapping.
- **Why it fits:** A server is built from a variable number of parts (routes), and the object
  should be complete before it is used, which is the Builder's purpose. Each service's API is now
  a short, readable route table (`CatalogApi`, `SubscriptionApi`, `NotificationApi`).

### Also used (not on the course list)

**Circuit Breaker** (`CircuitBreaker`): the resilience logic the Decorator adds
(pattern 3). It is a standard pattern for distributed systems but not a GoF pattern.

**Repository and Database per Service**
`TrackedShowRepository`, `UserRepository`, `SubscriptionRepository` and `InboxRepository` give
each service sole ownership of its data behind a small interface. No service queries another's
data; what it needs arrives as a REST response or inside an event.

## How the patterns were chosen

We rejected patterns that would add complexity without
solving a real problem here:
- **API Gateway:** useful with many clients and cross-cutting auth; with three services and no
  auth it would be one more process to explain and run.
- **Saga:** no multi-service transaction needs compensation. Following a show succeeds or fails in
  one service, and tracking is idempotent.
- **Transactional Outbox:** the right fix for "store then publish" atomicity with a real database.
  With in-memory stores it would be ceremony; it is listed as future work.
