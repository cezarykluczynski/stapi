#!/bin/bash
# Runs the ETL in the public Docker image postgres:17-trixie, with this repository cloned to /stapi; used on Fargate, see
# terraform/README.md. Installs Java, builds the application, starts an empty database, and runs the remaining ETL steps.
# Settings are in application-fargate.properties; arguments are passed to the application. Exits with the ETL's exit code,
# or with 75 when it could not be started.
# With STAPI_ETL_FIX=true, lets Claude correct the code after a check or a failed step stopped the run instead, see application-fix.properties.
set -euo pipefail
# everything until the application starts, like a failed download; tells that a new try is worthwhile and has cost nothing so far
trap 'echo "The preparation failed." >&2; exit 75' ERR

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
export POSTGRES_PASSWORD PGPASSWORD=$POSTGRES_PASSWORD
# without the keys in this environment, and with a password for local connections too: a superuser can run programs with this environment
env -i PATH="$PATH" LANG="$LANG" PGDATA="$PGDATA" POSTGRES_PASSWORD="$POSTGRES_PASSWORD" POSTGRES_DB=stapi \
  POSTGRES_INITDB_ARGS=--auth=scram-sha-256 docker-entrypoint.sh postgres -c listen_addresses=127.0.0.1 &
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

profiles=default,genderize,fargate
memory_share=60
if [[ ${STAPI_ETL_FIX:-false} == true ]]; then
  echo "Preparing the sandbox."
  # code written by Claude runs as this user, without the environment of this script, and with a database of its own
  useradd --create-home fixer
  install -d /fix
  install -d -o fixer -g fixer /fix/sandbox
  # saves downloading the libraries again
  [[ ! -d ~/.gradle ]] || cp -r ~/.gradle /home/fixer/.gradle
  chown -R fixer:fixer /home/fixer /fix/sandbox
  STAPI_FIX_PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
  export STAPI_FIX_PASSWORD
  psql -q -h 127.0.0.1 -U postgres -d stapi <<< "CREATE ROLE fixer LOGIN PASSWORD '$STAPI_FIX_PASSWORD';
    CREATE DATABASE fix OWNER fixer; REVOKE CONNECT ON DATABASE stapi FROM PUBLIC"
  profiles=default,fargate,fix
  # the rest is for Gradle and the application in the sandbox
  memory_share=25
fi

echo "Starting the ETL."
# shows in the logs how fast the disk fills up
while sleep 1800; do echo "Disk use: $(df -h / | tail -1)"; done &

exec java -XX:MaxRAMPercentage=$memory_share -jar server/build/libs/stapi.war \
  --spring.profiles.active=$profiles "$@"
