# 7. Refactoring summary


```bash
git diff v1-initial v2-refactored --stat
git checkout v1-initial    # the old version still builds and its acceptance tests pass
```

**Safety net:** the ten acceptance scenarios (AT1–AT10) were written against v1 and pass on both
versions. In v2 the scenario file changed only to (a) let a subclass choose the broker, so the same
scenarios also run on RabbitMQ, and (b) add AT11 for the new circuit breaker. The REST paths, JSON
shapes and status codes the scenarios check are unchanged.

## v1 structure (before)

![v1 structure](uml/v1-structure.svg)

PlantUML source: [`docs/uml/v1-structure.puml`](uml/v1-structure.puml)

## Before / after / benefit

| # | Before (v1) | After (v2) | Benefit |
|---|---|---|---|
| 1 | **Tight runtime coupling.** subscription-service called notification-service with one blocking HTTP POST per follower. If notification was down, alerts were **lost**; a slow webhook slowed the whole fan-out. | It publishes `notification.requested`; notification-service consumes it from its own durable queue. | Better separation: neither service needs the other to be up. Alerts wait in RabbitMQ instead of being lost. Notification can scale with competing consumers. |
| 2 | **Sync command between services.** subscription told the catalog to track a show with `POST /shows/{id}/track`, ignoring failures. | `subscription.created` event, consumed by `SubscriptionCreatedHandler`. | A missed track request can no longer silently drop a show's alerts; the event is retried until processed. One fewer private endpoint. |
| 3 | **Duplicated, untyped contracts.** Each service built and read messages with `ObjectNode.put("showId", …)` and `get("showId").asInt()`. A typo in a field name was found only at run time. | A `common` module with typed records (`EpisodeAired`, …) and routing-key constants in `Topics`. | The compiler checks producer and consumer against the same type. One place documents every contract. |
| 4 | **Messaging boilerplate in every service.** Connection setup, declare, bind, consume, ack and nack were written inline; there were no duplicate checks. | `MessageBroker` interface (RabbitMQ and in-memory) plus `MessageHandler` **Template Method** with idempotency built in. | Consumers are about 10 lines of business logic. Redeliveries are always safe. Tests can run without RabbitMQ. |
| 5 | **Hand-rolled routing.** Each service had one 76–98-line `handle()` with `split("/")` and `if/else`, and repeated JSON and error writing. | `RestServer` **Builder**: a route table per service (`CatalogApi`, `SubscriptionApi`, `NotificationApi`) and `ApiException` → JSON error. | A service's API is readable at a glance; 404/405/400/500 behaviour is consistent across services. |
| 6 | **TVmaze code mixed into the HTTP handler.** Raw `JsonNode` mapping, an unbounded cache map without expiry, every failure caught as 503. | **Adapter** (`TvMazeShowProvider`) → **Circuit Breaker** (`ResilientShowProvider`) → caching **Proxy** (`CachingShowProvider`), all behind `ShowProvider`. | Each concern is one class you can test alone. The cache expires. Failing fast protects both TVmaze and us (AT11). |
| 7 | **Notification rules as inline ifs** (duplicate loop, quiet-hours arithmetic) and a channel `if/else` chain. | **Chain of Responsibility** filters, **Strategy** channels, **Factory** to pick the channel. | New rules and channels are new classes; the handler never changes. |
| 8 | **State as JSON nodes.** Users and subscriptions were stored as `ObjectNode`s in lists. | Domain records (`User`, `Subscription`, `TrackedShow`, `Notification`) behind **repositories**. | Type-safe, self-documenting data; each service's data ownership is explicit. |
| 9 | **Everything built inside the service class.** No way to substitute the broker or the clock from outside. | Constructor injection; each `XxxService` is a composition root that receives `MessageBroker` and `Clock`. | The same scenarios run on in-memory and on RabbitMQ; time can be controlled in tests. |

## Final code and message flow

See [08-message-flow.md](08-message-flow.md) for a step-by-step walkthrough of the final code.
