# 2. Use cases

![use cases](uml/use-cases.svg)

PlantUML source: [`docs/uml/use-cases.puml`](uml/use-cases.puml)

Acceptance tests (AT1–AT11) are in
`acceptance-tests/src/test/java/ShowPulseAcceptanceTest.java`.

| UC | Actor | Main flow | Alternate flows | Service(s) | Tests |
|---|---|---|---|---|---|
| **UC1 Search shows** | Viewer | `GET /shows/search?q=` → catalog asks TVmaze → cleaned results | Empty `q` → 400. TVmaze down → 503. Known shows are still served from cache | catalog | AT1, AT10, AT11 |
| **UC2 Register** | Viewer | `POST /users` with name, channel and optional email, webhook URL and quiet hours → 201 with id | Missing name, email or webhook URL for the chosen channel, unknown channel, bad hours → 400 with reason | subscription | AT3 |
| **UC3 Follow a show** | Viewer | `POST /users/{id}/subscriptions {showId}` → subscription asks catalog `GET /shows/{id}` → stores → publishes **SubscriptionCreated** → catalog starts tracking (episodes already aired are not announced) | Unknown user or show → 404. Already following → 409. Catalog down → 503 | subscription → catalog | AT2 |
| **UC4 Unfollow** | Viewer | `DELETE /users/{id}/subscriptions/{showId}` → 204 | Not following → 404 | subscription | AT9 |
| **UC5 Detect new episodes** | Scheduler (every 15 min) or Operator (`POST /admin/scan`) | For each tracked show, fetch episodes; for each episode that has aired and was not announced, publish **EpisodeAired** | TVmaze down → that show is skipped and picked up next scan | catalog | AT4, AT8 |
| **UC6 Deliver alert** | (system) | subscription consumes EpisodeAired → one **NotificationRequested** per follower → notification runs filters → delivers via the user's channel → stores in inbox | Quiet hours → SILENT (inbox only). Same episode again → dropped. Webhook fails → FAILED (still in inbox) | subscription → notification | AT4–AT8 |
| **UC7 Read inbox** | Viewer | `GET /users/{id}/notifications` → newest first | none | notification | AT4, AT6 |

There is also a demo-only operator action: `POST /admin/shows/{id}/replay-latest` re-announces a
show's latest aired episode so the full flow can be shown live (see `scripts/demo.sh`).
