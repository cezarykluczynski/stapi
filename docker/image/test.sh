#!/bin/bash
# Waits for the API to start, then checks that every search endpoint returns something: test.sh API_URL DATA_VERSION
set -euo pipefail

api_url=$1
data_version=$2
cd "$(dirname "$0")/../.."

# up to 20 minutes, as an emulated arm64 image starts slowly
for _ in $(seq 240); do
  curl -sf -o /dev/null "$api_url/v1/rest/common/ping" && break
  sleep 5
done

actual=$(curl -sf "$api_url/v1/rest/common/dataVersion" | jq -r .dataVersion)
[[ $actual == "$data_version" ]] || { echo "Data version is $actual instead of $data_version." >&2; exit 1; }

endpoints=$(sed -nE 's#^  (/v[0-9]+/rest/[A-Za-z]+/search):$#\1#p' client/src/main/resources/openapi/stapi.yaml)
failed=0
for endpoint in $endpoints; do
  total=$(curl -sf "$api_url$endpoint?pageSize=1" | jq -r .page.totalElements) || total=error
  [[ $total =~ ^[1-9][0-9]*$ ]] || { echo "$endpoint: $total" >&2; failed=1; }
done
[[ -n $endpoints && $failed == 0 ]] || exit 1
echo "All $(wc -w <<< "$endpoints") search endpoints return data."
