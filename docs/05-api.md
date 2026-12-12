# 5. REST APIs and event contracts

All bodies are JSON. Errors always look like `{"error": "message"}`. Every service also has
`GET /health` → `{"status":"UP"}`.

## 5.1 subscription-service (the REST API we created): `http://localhost:8082`

| Method & path | Body | Success | Errors |
|---|---|---|---|
| `POST /users` | `{"name", "channel"?: IN_APP\|EMAIL\|WEBHOOK, "email"?, "webhookUrl"?, "quietHoursStart"?: 0-23, "quietHoursEnd"?: 0-23}` | **201** User | 400 (reason in `error`) |
| `GET /users` | none | **200** [User] in id order (used by the web UI's user picker) | none |
| `GET /users/{id}` | none | **200** User | 404 |
| `POST /users/{id}/subscriptions` | `{"showId": 44933}` | **201** Subscription | 400 no showId; 404 user or show; 409 already following; 503 catalog down |
| `GET /users/{id}/subscriptions` | none | **200** [Subscription] | 404 |
| `DELETE /users/{id}/subscriptions/{showId}` | none | **204** | 404 |

```json
// User
{"id":2,"name":"Ben","email":"ben@example.com","channel":"EMAIL","webhookUrl":null,"quietHoursStart":22,"quietHoursEnd":7}
// Subscription
{"userId":2,"showId":44933,"showName":"Severance"}
```

Quiet hours are UTC hours; a window may wrap past midnight (22 → 7). Equal values mean "no quiet hours".

## 5.2 catalog-service: `http://localhost:8081`

| Method & path | Success | Errors |
|---|---|---|
| `GET /shows/search?q=severance` | **200** [ShowInfo] | 400 empty q; 503 TVmaze unavailable |
| `GET /shows/{id}` | **200** ShowInfo | 404; 503 |
| `GET /shows/{id}/episodes` | **200** [EpisodeInfo] | 404; 503 |
| `GET /tracked` | **200** `[{"showId","name","announced"}]` | none |
| `POST /admin/scan` | **200** `{"published": n}` | none |
| `POST /admin/shows/{id}/replay-latest` (demo) | **200** `{"published": 0 or 1}` | 404 not tracked |

```json
// ShowInfo (adapted from TVmaze)
{"id":44933,"name":"Severance","genres":["Drama","Science-Fiction","Mystery"],"status":"Running",
 "premiered":"2022-02-18","network":"Apple TV","summary":"Plain text, HTML removed","imageUrl":"https://…"}
// EpisodeInfo
{"id":2238231,"season":1,"number":1,"name":"Good News About Hell","airdate":"2022-02-18","airstamp":"2022-02-18T12:00:00Z"}
```

## 5.3 notification-service: `http://localhost:8083`

| Method & path | Success |
|---|---|
| `GET /users/{id}/notifications` | **200** [Notification], newest first |
| `GET /emails` | **200** [Email] (simulated outbox, for demos) |

```json
// Notification
{"id":1,"userId":1,"episodeId":3000003,"showName":"Severance","episode":"S2E3",
 "message":"New episode of Severance: S2E3 \"…\"","channel":"IN_APP","status":"DELIVERED","createdAt":"2026-12-20T23:30:00Z"}
```
`status` is `DELIVERED`, `SILENT` (quiet hours: inbox only) or `FAILED` (channel error).

## 5.4 web-ui: `http://localhost:8080`

| Method & path | Success |
|---|---|
| `GET /` | **200** the ShowPulse page (`text/html`) |

The page calls the APIs above from the browser. Every service answers `OPTIONS` with 204 and sends
`Access-Control-Allow-Origin: *`, so the page (on port 8080) is allowed to call ports 8081–8083.

## 5.5 External: TVmaze (open public API)

| Call | Used for |
|---|---|
| `GET https://api.tvmaze.com/search/shows?q={query}` | search |
| `GET https://api.tvmaze.com/shows/{id}` | show details and validation |
| `GET https://api.tvmaze.com/shows/{id}/episodes` | episode list and air times |

No API key needed. TVmaze asks clients to stay at about 20 calls per 10 seconds; the cache and
the 15-minute scan interval keep ShowPulse well below that.

## 5.6 Event contracts (RabbitMQ, exchange `showpulse.events`, type `topic`)

| Routing key | Record | Producer | Consumer queue |
|---|---|---|---|
| `subscription.created` | `SubscriptionCreated` | subscription | `catalog.subscription-created` |
| `episode.aired` | `EpisodeAired` | catalog | `subscription.episode-aired` |
| `notification.requested` | `NotificationRequested` | subscription | `notification.notification-requested` |

```json
// subscription.created
{"eventId":"7b1…","occurredAt":"2026-12-01T23:30:00Z","userId":1,"showId":44933,"showName":"Severance"}
// episode.aired
{"eventId":"c41…","occurredAt":"2026-12-20T23:30:00Z","showId":44933,"showName":"Severance",
 "episodeId":3000003,"season":2,"number":3,"episodeName":"…","airstamp":"2026-12-20T02:00:00Z"}
// notification.requested (the EpisodeAired is embedded)
{"eventId":"9e0…","occurredAt":"…","userId":2,"userName":"Ben","channel":"EMAIL","email":"ben@example.com",
 "webhookUrl":null,"quietHoursStart":0,"quietHoursEnd":0,"episode":{…episode.aired…}}
```

Messages are persistent, carry `messageId = eventId`, and are acknowledged only after successful
processing.
