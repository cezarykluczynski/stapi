#!/bin/bash
# Opens a pull request with a proven correction of an ETL run: publish-fix.sh RUN_ID STEP/NUMBER
# STEP/NUMBER is the folder under etl-runs/RUN_ID/fixes/ in the bucket, for example step_28_CREATE_MAGAZINES/1
set -euo pipefail

usage="Usage: publish-fix.sh RUN_ID STEP/NUMBER"
run_id=${1:?$usage}
fix=${2:?$usage}
[[ $run_id =~ ^[A-Za-z0-9-]+$ && $fix =~ ^step_[0-9]+_[A-Z_]+/[0-9]+$ ]] || { echo "$usage" >&2; exit 1; }

cd "$(dirname "$0")"
source ./deploy-credentials.sh
aws codebuild start-build --region "$(terraform output -raw region)" --project-name "$(terraform output -raw fix_publish)" \
  --environment-variables-override "name=STAPI_ETL_RUN_ID,value=$run_id" "name=STAPI_FIX,value=$fix" --query build.id --output text
