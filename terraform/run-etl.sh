#!/bin/bash
# Starts the ETL on Fargate: run-etl.sh RUN_ID [MAX_STEPS] [--accept STEP]
# A new RUN_ID starts from the first step; the RUN_ID of an unfinished run resumes it after its last checkpoint.
# When the check of a step stopped the run, but the data is right, --accept with the name of the step lets the run go on.
set -euo pipefail

usage="Usage: run-etl.sh RUN_ID [MAX_STEPS] [--accept STEP]"
run_id=${1:?$usage}
shift
max_steps=
accepted_step=
if [[ ${1:-} =~ ^[0-9]+$ ]]; then
  max_steps=$1
  shift
fi
if [[ ${1:-} == --accept ]]; then
  accepted_step=${2:?$usage}
  shift 2
fi
[[ $run_id =~ ^[A-Za-z0-9-]+$ && $# == 0 ]] || { echo "$usage" >&2; exit 1; }

cd "$(dirname "$0")"
step_names=../etl/src/main/java/com/cezarykluczynski/stapi/etl/util/constant/StepName.java
[[ -z $accepted_step ]] || grep -qF "\"$accepted_step\"" "$step_names" || { echo "There is no step $accepted_step." >&2; exit 1; }
source ./deploy-credentials.sh
region=$(terraform output -raw region)
cluster=$(terraform output -raw cluster)

# two tasks at once would write to the same page cache, and the wikis would get twice the requests
running=$(aws ecs list-tasks --region "$region" --cluster "$cluster" --query 'length(taskArns)' --output text)
[[ $running == 0 ]] || { echo "An ETL task is already running." >&2; exit 1; }

aws stepfunctions start-execution --region "$region" --state-machine-arn "$(terraform output -raw state_machine)" \
  --name "$run_id-$(date +%Y%m%d-%H%M%S)" --input "{\"runId\": \"$run_id\", \"maxSteps\": \"$max_steps\", \"acceptedStep\": \"$accepted_step\"}" \
  --query executionArn --output text
