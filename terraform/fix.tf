# Opens a pull request on GitHub with a correction that Claude wrote after a check stopped the ETL. This is a separate project,
# because the task that makes corrections runs code written by Claude, and must not have access to the key of the GitHub App.

locals {
  parameters_arn = "arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter/${var.name}"
}

resource "aws_cloudwatch_log_group" "fix" {
  name              = "/${var.name}/fix"
  retention_in_days = 90
}

resource "aws_iam_role" "fix_publish" {
  name               = "${var.name}-fix-publish"
  assume_role_policy = data.aws_iam_policy_document.codebuild_assume_role.json
}

data "aws_iam_policy_document" "fix_publish" {
  statement {
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.fix.arn}:*"]
  }

  statement {
    actions   = ["s3:GetObject"]
    resources = ["${local.bucket_arn}/etl-runs/*/fixes/*"]
  }

  statement {
    actions   = ["s3:PutObject"]
    resources = ["${local.bucket_arn}/etl-runs/*/fixes/*/pull-request.json"]
  }

  statement {
    actions   = ["ssm:GetParameter"]
    resources = ["${local.parameters_arn}/github-app-client-id", "${local.parameters_arn}/github-app-key"]
  }
}

resource "aws_iam_role_policy" "fix_publish" {
  name   = "publish-fix"
  role   = aws_iam_role.fix_publish.id
  policy = data.aws_iam_policy_document.fix_publish.json
}

# Started by publish-fix.sh, which gives STAPI_ETL_RUN_ID and STAPI_FIX
resource "aws_codebuild_project" "fix_publish" {
  name           = "${var.name}-fix-publish"
  service_role   = aws_iam_role.fix_publish.arn
  build_timeout  = 15
  queued_timeout = 60

  source {
    type = "NO_SOURCE"
    buildspec = yamlencode({
      version = "0.2"
      env     = { shell = "bash" }
      phases = {
        build = {
          commands = [<<-EOT
            set -euo pipefail
            [[ $STAPI_ETL_RUN_ID =~ ^[A-Za-z0-9-]+$ && $STAPI_FIX =~ ^step_[0-9]+_[A-Z_]+/[0-9]+$ ]] || { echo "Invalid correction." >&2; exit 1; }
            fix_url="s3://$STAPI_ETL_BUCKET/etl-runs/$STAPI_ETL_RUN_ID/fixes/$STAPI_FIX"
            mkdir /fix
            aws s3 cp --only-show-errors "$fix_url/fix.json" /fix/fix.json
            aws s3 cp --only-show-errors "$fix_url/fix.patch" /fix/fix.patch
            git clone --quiet --depth 1 --branch "$STAPI_GIT_REF" https://github.com/cezarykluczynski/stapi.git /stapi
            STAPI_GITHUB_APP_CLIENT_ID=$(aws ssm get-parameter --name "/${var.name}/github-app-client-id" --query Parameter.Value --output text)
            STAPI_GITHUB_APP_KEY=$(aws ssm get-parameter --name "/${var.name}/github-app-key" --with-decryption --query Parameter.Value --output text)
            STAPI_PRIVATE_TEXTS=$(echo "$STAPI_ETL_BUCKET"; echo "$CODEBUILD_BUILD_ARN" | cut -d : -f 5)
            export STAPI_GITHUB_APP_CLIENT_ID STAPI_GITHUB_APP_KEY STAPI_PRIVATE_TEXTS
            bash /stapi/docker/fix/publish.sh "$STAPI_ETL_RUN_ID" "$(basename "$STAPI_FIX")" /fix
            aws s3 cp --only-show-errors /fix/pull-request.json "$fix_url/pull-request.json"
          EOT
          ]
        }
      }
    })
  }

  environment {
    type         = "LINUX_CONTAINER"
    compute_type = "BUILD_GENERAL1_SMALL"
    image        = local.codebuild_image

    environment_variable {
      name  = "STAPI_ETL_BUCKET"
      value = local.bucket
    }

    environment_variable {
      name  = "STAPI_GIT_REF"
      value = var.etl_git_ref
    }
  }

  artifacts {
    type = "NO_ARTIFACTS"
  }

  logs_config {
    cloudwatch_logs {
      group_name  = aws_cloudwatch_log_group.fix.name
      stream_name = "publish"
    }
  }
}
