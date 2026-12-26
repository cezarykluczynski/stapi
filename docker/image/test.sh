#!/bin/bash
# Waits for the API to start, then checks that every search endpoint returns something, and that the legal pages are not blank:
# test.sh API_URL DATA_VERSION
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
for page in terms-of-service privacy-policy; do
  html=$(curl -sf "${api_url%/api}/$page") || html=
  # the text and its translation, put there by Gruntfile.js
  for holder in legal-holder legal-holder-translation; do
    [[ $html == *"<div class=\"$holder\">"* && $html != *"<div class=\"$holder\"></div>"* ]] ||
      { echo "/$page: $holder is blank or missing" >&2; failed=1; }
  done
done
[[ -n $endpoints && $failed == 0 ]] || exit 1
echo "All $(wc -w <<< "$endpoints") search endpoints return data, and the legal pages are not blank."
