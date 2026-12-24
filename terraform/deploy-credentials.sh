# Source this file to use the IAM user for deployments (see README.md) in terraform and aws, whatever AWS profile is the default:
# source deploy-credentials.sh
export AWS_ACCESS_KEY_ID="${STAPI_DEPLOY_AWS_ACCESS_KEY_ID:?is not set}"
export AWS_SECRET_ACCESS_KEY="${STAPI_DEPLOY_AWS_SECRET_ACCESS_KEY:?is not set}"
unset AWS_PROFILE AWS_SESSION_TOKEN
