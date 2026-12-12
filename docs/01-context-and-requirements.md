# 1. Project context and requirements

## Context

TV fans follow shows across many streaming services and channels. Release schedules are irregular
(weekly drops, mid-season breaks, surprise releases), and each streamer only announces its own
shows. **ShowPulse** lets a user follow any show and get an alert when a new episode airs. The alert
arrives in the app, by email or through a webhook (e.g. into a Slack or Discord channel). Users can
set quiet hours.

Show and episode data comes from **TVmaze**, a free, open public REST API (`https://api.tvmaze.com`,
no key required).

ShowPulse has nothing to do with Part 1 (CineShelf): CineShelf is a personal offline library, while
ShowPulse is an online alerting service for many users that reacts to an external data source.

## Functional requirements

| ID | Requirement | Use case |
|---|---|---|
| FR1 | Search shows by name using TVmaze data (name, network, genres, status, summary) | UC1 |
| FR2 | Create a user with a delivery channel (IN_APP, EMAIL, WEBHOOK) and optional quiet hours | UC2 |
| FR3 | Follow a show (validated against the catalog), list followed shows, unfollow | UC3, UC4 |
| FR4 | Detect newly aired episodes of followed shows (periodic scan plus an admin trigger) | UC5 |
| FR5 | Alert every follower of the show once per episode, through their channel | UC6 |
| FR6 | During quiet hours, keep the alert in the inbox without pushing it | UC6 |
| FR7 | Read a user's inbox of alerts | UC7 |

## Non-functional requirements

| ID | Requirement | How it is met |
|---|---|---|
| NFR1 | **Required integrations**: one open public API, one REST API we create, one message broker | TVmaze; subscription-service REST API; RabbitMQ topic exchange |
| NFR2 | **Loose coupling**: services share no database and no code except the event contracts | Database-per-service; `common` holds only contracts and infrastructure |
| NFR3 | **Resilience to TVmaze outages** | Caching proxy serves known shows; circuit breaker fails fast; scans skip and retry later |
| NFR4 | **No lost alerts** if a consumer is down | Durable queues, persistent messages, manual acks |
| NFR5 | **At-least-once delivery handled safely** | Event ids + idempotent `MessageHandler`; business duplicate filter |
| NFR6 | **Testable end to end without the internet** | Fake TVmaze; in-memory broker; same scenarios also run on real RabbitMQ |
| NFR7 | **One-command start-up** | `docker compose up --build` |
