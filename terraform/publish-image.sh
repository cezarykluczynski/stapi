#!/bin/bash
# Publishes the tested image of a finished ETL run to Docker Hub: publish-image.sh RUN_ID
set -euo pipefail

run_id=${1:?Usage: publish-image.sh RUN_ID}
[[ $run_id =~ ^[A-Za-z0-9-]+$ ]] || { echo "Invalid RUN_ID." >&2; exit 1; }

cd "$(dirname "$0")"
source ./deploy-credentials.sh
aws codebuild start-build --region "$(terraform output -raw region)" --project-name "$(terraform output -raw image_publish)" \
  --environment-variables-override "name=STAPI_ETL_RUN_ID,value=$run_id" --query build.id --output text
