# 8. How the final code works: message flow

The walkthrough follows one user, Ben (email channel), from following *Severance* to receiving an
email when a new episode airs. Every class sits directly in its module's
`src/main/java/` folder (the code uses Java's default package, with no `package` statements).

## Start-up (each service is its own process)
1. `CatalogMain`, `SubscriptionMain` and `NotificationMain` read environment variables and create a
   `RabbitMqBroker` (it retries until RabbitMQ is up and declares the topic exchange `showpulse.events`).
2. Each `XxxService` constructor is a **composition root**. It builds repositories, handlers and the
   API; calls `broker.subscribe(queue, routingKey, handler)` (declaring and binding its own durable
   queue); and starts its `RestServer`.
3. catalog-service also starts a scheduler that calls `EpisodeTracker.scanAll()` every 15 minutes.

## Step 1: follow a show (REST, then event)
| # | Where | What happens |
|---|---|---|
| 1 | `SubscriptionApi` | `POST /users/2/subscriptions {"showId":44933}` matches a route in the `RestServer` table; the body becomes `SubscribeRequest`. |
| 2 | `SubscriptionManager.subscribe` | Checks that the user exists (`UserRepository`) and is not already following (`SubscriptionRepository`). |
| 3 | `HttpCatalogClient` | **Sync REST** `GET catalog:8081/shows/44933`. 404 → `ApiException` 404; any failure → 503. |
| 4 | `CatalogApi` → `CachingShowProvider` | Cache miss → `ResilientShowProvider` (circuit closed) → `TvMazeShowProvider` calls TVmaze and **adapts** the JSON to `ShowInfo`. The result is cached for 10 minutes. |
| 5 | `SubscriptionManager` | Stores `Subscription(2, 44933, "Severance")`, publishes `SubscriptionCreated` to `subscription.created`, returns **201**. |
| 6 | RabbitMQ | Routes the message to queue `catalog.subscription-created`. |
| 7 | `SubscriptionCreatedHandler` | `MessageHandler.handle` (**template**): parse → validate → not seen before → `process` → `EpisodeTracker.track(44933)`. Fetches episodes and marks those already aired as announced. RabbitMQ gets an **ack**. |

## Step 2: a new episode airs (three hops through RabbitMQ)
| # | Where | What happens |
|---|---|---|
| 8 | `EpisodeTracker.scanAll` | For each tracked show: episodes via the provider chain; any episode with `airstamp ≤ now` not yet announced → `markAnnounced` and publish `EpisodeAired` to `episode.aired`. |
| 9 | `EpisodeAiredHandler` | Template steps, then `process`: for each follower of show 44933, look up the user and publish a `NotificationRequested` carrying the user's channel, email and quiet hours **and** the episode (event-carried state). |
| 10 | `NotificationRequestedHandler` | Template steps (its `validate` also checks that an episode and channel are present), then `process`. |
| 11 | `DuplicateFilter`, `QuietHoursFilter` (**Chain of Responsibility**) | `DuplicateFilter`: already notified about this episode? → DROP. `QuietHoursFilter`: inside 22–7? → INBOX_ONLY. Otherwise → DELIVER. |
| 12 | `DeliveryChannelFactory` → `EmailChannel` (**Factory**, **Strategy**) | `forType(EMAIL)` returns the email strategy; `deliver` sends via `EmailGateway` (simulated: logged and kept for `GET /emails`). |
| 13 | `InboxRepository` | Saves `Notification(…, status = DELIVERED / SILENT / FAILED)`. Ack. |
| 14 | Client | `GET notification:8083/users/2/notifications` → the alert; `GET /emails` → the email. |

## When things go wrong
| Failure | What the code does |
|---|---|
| TVmaze down during step 4 | Proxy returns a cached copy if it has one; otherwise the breaker counts the failure and the API returns 503 "TV data provider unavailable". After 3 failures, calls fail fast for 30 s. |
| TVmaze down during step 8 | `scanAll` logs and skips that show; the next scan picks the episode up (unit-tested). |
| notification-service down during step 9 | `notification.requested` messages wait in its durable queue and are processed when it starts. |
| Handler throws | The id is forgotten (so a retry can succeed) and the broker **nacks** the message. |
| RabbitMQ redelivers a message | `MessageHandler` sees a known `eventId` and skips it. |
| Webhook endpoint returns an error | Status `FAILED`, still in the inbox. |
