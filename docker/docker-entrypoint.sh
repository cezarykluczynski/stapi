#!/bin/sh
touch /tmp/postgres.log
/usr/local/bin/docker-entrypoint-pg.sh postgres > /tmp/postgres.log &
# on the first start, the image initializes the database on a temporary server without TCP, so this waits for the final one
until pg_isready -q -h 127.0.0.1 -U postgres -d stapi; do
  echo "Waiting for the DB to start..."
  sleep 1
done
echo "DB started."
java -Dspring.profiles.active=default,docker,stapi-custom \
  -Dstapi.datasource.main.password=$POSTGRES_PASSWORD \
  -jar /app.war
