#!/usr/bin/env bash
# Runs the three services and the web UI as separate local processes
# (RabbitMQ must already be running on localhost:5672, e.g. brew services start rabbitmq).
#   mvn -q package -DskipTests && bash scripts/run-local.sh      then open http://localhost:8080
set -euo pipefail
cd "$(dirname "$0")/.."
trap 'kill 0' EXIT
PORT=8081 java -jar catalog-service/target/catalog-service-1.0.0-all.jar &
PORT=8083 java -jar notification-service/target/notification-service-1.0.0-all.jar &
sleep 2
PORT=8082 java -jar subscription-service/target/subscription-service-1.0.0-all.jar &
PORT=8080 java -jar web-ui/target/web-ui-1.0.0-all.jar &
wait
