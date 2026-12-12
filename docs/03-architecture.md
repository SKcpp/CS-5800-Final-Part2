# 3. Architecture

## 3.1 Service boundaries

![architecture](uml/architecture.svg)

PlantUML source: [`docs/uml/architecture.puml`](uml/architecture.puml)

| Service | Owns (data responsibility) | Exposes | Consumes | Publishes |
|---|---|---|---|---|
| **catalog-service** | Show/episode cache; the list of tracked shows and which episodes were announced | `GET /shows/search`, `GET /shows/{id}`, `GET /shows/{id}/episodes`, `GET /tracked`, `POST /admin/scan`, `POST /admin/shows/{id}/replay-latest` | `subscription.created` | `episode.aired` |
| **subscription-service** | Users, their delivery preferences, subscriptions | **Our REST API**: `/users`, `/users/{id}/subscriptions` | `episode.aired` | `subscription.created`, `notification.requested` |
| **notification-service** | Inboxes; sent (simulated) emails | `GET /users/{id}/notifications`, `GET /emails` | `notification.requested` | none |
| **web-ui** (client, not a service) | Nothing: no data, no business rules | `GET /` (one HTML page) | none | none (its JavaScript calls the three REST APIs from the browser) |
| **common** (library, not a service) | Nothing at run time | Event records, routing keys, `MessageBroker`, `MessageHandler`, `RestServer` | none | none |

**Database per service:** no service reads another's data. When notification-service needs a
user's email, the email travels inside the `NotificationRequested` event (event-carried state
transfer). Stores are in-memory for this coursework; each sits behind a repository class, so
swapping one service's store for PostgreSQL would not affect the others.

## 3.2 Communication: when sync, when async

| Interaction | Style | Why |
|---|---|---|
| Client → any service | **Sync REST** | The user is waiting for an answer. The web UI is such a client: its page runs in the browser and calls each service directly, so `RestServer` sends CORS headers (`Access-Control-Allow-Origin: *`) and answers the browser's `OPTIONS` pre-check. |
| subscription → catalog: "does show X exist?" | **Sync REST** | The answer decides the HTTP response (201 vs 404), so we must wait. A failure becomes 503, not a hang (timeouts). |
| subscription → catalog: "start tracking X" | **Async event** `subscription.created` | No reply is needed. The catalog may be busy or down; RabbitMQ keeps the message until it is back. |
| catalog → subscription: "episode aired" | **Async event** `episode.aired` | One producer and a possibly slow fan-out; the catalog must not wait. |
| subscription → notification: "alert user U" | **Async event** `notification.requested` | Bursty, one per follower. Email or webhook may be slow. Queued work survives a notification-service restart. |
| notification → webhook / email | Outbound call | At the edge of the system; failures are recorded per notification (`FAILED`). |

RabbitMQ setup: one durable **topic exchange** `showpulse.events`; each consuming service declares
its **own durable queue** bound to the routing key it needs. Messages are persistent and acked only
after the handler succeeds. Two instances of the same service share one queue (competing
consumers), which is how a service scales out.

## 3.3 Deployment

![deployment](uml/deployment.svg)

PlantUML source: [`docs/uml/deployment.puml`](uml/deployment.puml)

Each service is its own image, built from the same multi-stage `Dockerfile` with
`--build-arg SERVICE=…`. Configuration comes from environment variables (`PORT`, `RABBITMQ_HOST`,
`CATALOG_URL`, `TVMAZE_URL`, `SCAN_INTERVAL_SECONDS`).
