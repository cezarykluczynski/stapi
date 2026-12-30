#!/bin/bash
# Builds the Docker image of the API for x64 and arm64 from the last checkpoint of a finished ETL run, tests it, and stores it
# in S3, without publishing it; used on CodeBuild, see terraform/README.md. Needs Docker, the AWS CLI and jq.
set -euo pipefail

cd "$(dirname "$0")/../.."
: "${STAPI_ETL_BUCKET:?}" "${STAPI_ETL_RUN_ID:?}"

# Docker Hub limits anonymous downloads per address, and addresses of CodeBuild are shared; these are copies of the same images
registry=public.ecr.aws
postgres_image=$(sed -n 's/^FROM //p' Dockerfile)
build_dir=$(mktemp -d)
trap 'docker rm -fv stapi-dump stapi-test > /dev/null 2>&1 || true; rm -rf "${build_dir:?}"' EXIT

echo "Downloading the last checkpoint."
runs_url=s3://$STAPI_ETL_BUCKET/etl-runs/$STAPI_ETL_RUN_ID/
read -r finished_on _ _ checkpoint < <(aws s3 ls "$runs_url" | grep -E ' step_[0-9]+_[A-Z_]+\.sql$' | tail -1) || true
steps=$(grep -cE '^step\..+\.order=' server/src/main/resources/application.properties)
[[ $checkpoint == step_${steps}_* ]] || { echo "The run is not finished, its last checkpoint is ${checkpoint:-missing}." >&2; exit 1; }
aws s3 cp --only-show-errors "$runs_url$checkpoint" "$build_dir/checkpoint.sql"
# a run named after a month can end in the next one
[[ $STAPI_ETL_RUN_ID =~ ^[0-9]{4}-[0-9]{2}$ ]] && data_version=$STAPI_ETL_RUN_ID || data_version=${finished_on%-*}
echo "Data version is $data_version, from $checkpoint."

echo "Downloading the legal pages."
# they are not in the repository; the frontend build reads their paths from this file, and would leave missing ones blank
mkdir "$build_dir/legal"
for page in termsOfService termsOfServiceTranslation privacyPolicy privacyPolicyTranslation; do
  aws s3 cp --only-show-errors "s3://$STAPI_ETL_BUCKET/legal/$page.html" "$build_dir/legal/$page.html" && [[ -s $build_dir/legal/$page.html ]] ||
    { echo "legal/$page.html is missing or empty in the bucket." >&2; exit 1; }
  echo "legal.$page=/legal/$page.html"
done > server/src/main/resources/application-stapi-custom.properties

echo "Preparing the database dump."
# the API does not use tables of Spring Batch
docker run -d --quiet --name stapi-dump -e POSTGRES_PASSWORD=stapi -e POSTGRES_DB=stapi "$registry/docker/library/$postgres_image" > /dev/null
for _ in $(seq 60); do
  # the image first starts a temporary server without TCP, so this waits for the final one
  docker exec stapi-dump pg_isready -q -h 127.0.0.1 -U postgres -d stapi && break
  sleep 1
done
docker exec -i stapi-dump psql -q -U postgres -d stapi -v ON_ERROR_STOP=1 < "$build_dir/checkpoint.sql" > /dev/null
mkdir -p docker/data
docker exec stapi-dump pg_dump -U postgres -d stapi --schema=stapi --exclude-table='stapi.batch_*' > docker/data/postgres.sql
docker rm -fv stapi-dump > /dev/null

echo "Building the application."
# in a container without AWS credentials, as this runs code of all dependencies
docker run --rm --quiet -v "$PWD:/stapi" -v "$build_dir/legal:/legal:ro" -w /stapi "$registry/docker/library/node:24-trixie" bash -euc '
  apt-get update -qq
  DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends openjdk-25-jdk-headless > /dev/null
  (cd server/src/main/web && npm ci --no-audit --no-fund)
  ./gradlew --no-daemon --quiet :server:bootWar'

echo "Building the image."
docker run --rm --quiet --privileged "$registry/vend/tonistiigi/binfmt" --install arm64 > /dev/null
docker buildx create --name stapi --driver docker-container --driver-opt "image=$registry/vend/moby/buildkit:buildx-stable-1" > /dev/null
build() {
  docker buildx build --builder stapi --progress plain --provenance=false --build-arg "STAPI_DATA_VERSION=$data_version" \
    --build-context "$postgres_image=docker-image://$registry/docker/library/$postgres_image" "$@" .
}
build --platform linux/amd64,linux/arm64 --output "type=oci,dest=$build_dir/image.tar"

for platform in amd64 arm64; do
  echo "Testing the image for $platform."
  # the same layers as above, from the cache
  build --platform "linux/$platform" --load --tag "stapi-test:$platform" 2> /dev/null
  docker run -d --quiet --name stapi-test --platform "linux/$platform" -p 127.0.0.1:8686:8686 "stapi-test:$platform" > /dev/null
  docker/image/test.sh http://127.0.0.1:8686/api "$data_version" || { docker logs --tail 100 stapi-test; exit 1; }
  docker rm -fv stapi-test > /dev/null
done

echo "Storing the image."
aws s3 cp --only-show-errors "$build_dir/image.tar" "s3://$STAPI_ETL_BUCKET/images/$STAPI_ETL_RUN_ID.tar"
echo "Image with data version $data_version is ready to be published."
