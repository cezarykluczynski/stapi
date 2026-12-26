#!/bin/bash
# Runs the ETL in the public Docker image postgres:17-trixie, with this repository cloned to /stapi; used on Fargate, see
# terraform/README.md. Installs Java, builds the application, starts an empty database, and runs the remaining ETL steps.
# Settings are in application-fargate.properties; arguments are passed to the application. Exits with the ETL's exit code.
set -euo pipefail

cd "$(dirname "$0")/../.."
: "${STAPI_ETL_BUCKET:?}" "${STAPI_ETL_RUN_ID:?}"

echo "Installing Java."
apt-get update -qq
DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends openjdk-25-jdk-headless > /dev/null

echo "Building the application."
# the frontend is not needed here
./gradlew --no-daemon --quiet :server:bootWar -x npmBuild

echo "Starting the database."
# lives as long as this container and listens only inside of it
POSTGRES_PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
export POSTGRES_PASSWORD PGPASSWORD=$POSTGRES_PASSWORD POSTGRES_DB=stapi
docker-entrypoint.sh postgres -c listen_addresses=127.0.0.1 &
for _ in $(seq 60); do
  # the image first starts a temporary server without TCP, so this waits for the final one
  pg_isready -q -h 127.0.0.1 -U postgres -d stapi && break
  sleep 1
done
psql -q -h 127.0.0.1 -U postgres -d stapi -c 'CREATE SCHEMA stapi'
# Claude reads the database as this user; a role, unlike rights to tables, does not end up in checkpoints
STAPI_READER_PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
export STAPI_READER_PASSWORD
psql -q -h 127.0.0.1 -U postgres -d stapi <<< "CREATE ROLE reader LOGIN PASSWORD '$STAPI_READER_PASSWORD' IN ROLE pg_read_all_data"

echo "Starting the ETL."
# shows in the logs how fast the disk fills up
while sleep 1800; do echo "Disk use: $(df -h / | tail -1)"; done &

exec java -XX:MaxRAMPercentage=60 -jar server/build/libs/stapi.war \
  --spring.profiles.active=default,genderize,fargate "$@"
