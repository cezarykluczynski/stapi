#!/bin/bash
# Starts the ETL on Fargate: run-etl.sh RUN_ID [MAX_STEPS]
# A new RUN_ID starts from the first step; the RUN_ID of an unfinished run resumes it after its last checkpoint.
set -euo pipefail

run_id=${1:?Usage: run-etl.sh RUN_ID [MAX_STEPS]}
max_steps=${2:-}
[[ $run_id =~ ^[A-Za-z0-9-]+$ && $max_steps =~ ^[0-9]*$ ]] || { echo "Invalid RUN_ID or MAX_STEPS." >&2; exit 1; }

cd "$(dirname "$0")"
source ./deploy-credentials.sh
region=$(terraform output -raw region)
cluster=$(terraform output -raw cluster)

# two tasks at once would write to the same page cache, and the wikis would get twice the requests
running=$(aws ecs list-tasks --region "$region" --cluster "$cluster" --query 'length(taskArns)' --output text)
[[ $running == 0 ]] || { echo "An ETL task is already running." >&2; exit 1; }

aws ecs run-task --region "$region" --cluster "$cluster" --launch-type FARGATE \
  --task-definition "$(terraform output -raw task_definition)" \
  --network-configuration "$(terraform output -raw network_configuration)" \
  --overrides "{\"containerOverrides\": [{\"name\": \"etl\", \"environment\": [
    {\"name\": \"STAPI_ETL_RUN_ID\", \"value\": \"$run_id\"},
    {\"name\": \"STAPI_ETL_MAX_STEPS\", \"value\": \"$max_steps\"}]}]}" \
  --query '{task: tasks[0].taskArn, failures: failures}'
