#!/usr/bin/env bash
# Walks through the whole ShowPulse flow against running services (docker compose up, or the three jars).
# Needs curl; uses jq for pretty output if it is installed.
set -uo pipefail
CATALOG=${CATALOG:-http://localhost:8081}
SUBS=${SUBS:-http://localhost:8082}
NOTIFY=${NOTIFY:-http://localhost:8083}
SHOW=${1:-severance}
pretty() { if command -v jq >/dev/null; then jq . 2>/dev/null || cat; else cat; echo; fi; }
step() { echo; echo "=== $* ==="; }
fail() { echo; echo "STOPPED: $*"; exit 1; }

# Check that all three services are up before starting.
for svc in "catalog-service $CATALOG" "subscription-service $SUBS" "notification-service $NOTIFY"; do
  set -- $svc
  if ! curl -sS -m 3 "$2/health" >/dev/null; then
    fail "$1 is not answering at $2. Start the services first (bash scripts/run-local.sh) and check that terminal for errors."
  fi
done
echo "All three services are up."

step "1. Search TVmaze (public API) through catalog-service"
SEARCH=$(curl -sS "$CATALOG/shows/search?q=$SHOW")
echo "$SEARCH" | pretty
SHOW_ID=$(echo "$SEARCH" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
[ -n "$SHOW_ID" ] || fail "catalog-service returned no show for '$SHOW' (see the response above; 503 means it could not reach TVmaze)."
echo "Using show id $SHOW_ID"

step "2. Create two users through our REST API (subscription-service)"
ANA=$(curl -sS -X POST "$SUBS/users" -H 'Content-Type: application/json' \
  -d '{"name":"Ana","channel":"IN_APP"}')
echo "$ANA" | pretty
ANA_ID=$(echo "$ANA" | grep -o '"id":[0-9]*' | cut -d: -f2)
BEN=$(curl -sS -X POST "$SUBS/users" -H 'Content-Type: application/json' \
  -d '{"name":"Ben","channel":"EMAIL","email":"ben@example.com"}')
echo "$BEN" | pretty
BEN_ID=$(echo "$BEN" | grep -o '"id":[0-9]*' | cut -d: -f2)

step "3. Both follow the show (sync REST check with catalog, then SubscriptionCreated event)"
curl -sS -X POST "$SUBS/users/$ANA_ID/subscriptions" -H 'Content-Type: application/json' -d "{\"showId\":$SHOW_ID}" | pretty
curl -sS -X POST "$SUBS/users/$BEN_ID/subscriptions" -H 'Content-Type: application/json' -d "{\"showId\":$SHOW_ID}" | pretty
sleep 1

step "4. catalog-service is now tracking it (it consumed SubscriptionCreated from RabbitMQ)"
curl -sS "$CATALOG/tracked" | pretty

step "5. Simulate a new episode: re-announce the latest aired one (EpisodeAired event)"
curl -sS -X POST "$CATALOG/admin/shows/$SHOW_ID/replay-latest" | pretty
sleep 2

step "6. Ana's in-app inbox (notification-service consumed NotificationRequested)"
curl -sS "$NOTIFY/users/$ANA_ID/notifications" | pretty

step "7. Ben chose email: the simulated outbox"
curl -sS "$NOTIFY/emails" | pretty
