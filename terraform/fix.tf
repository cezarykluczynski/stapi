# After a check or a failed step stopped the ETL, three separate parts, started by the state machine:
# - a Fargate task in which Claude corrects the code; it runs code written by Claude, so it has no access to the key of the GitHub App,
# - a CodeBuild project that opens a pull request with the correction, and does not run anything from it,
# - a function that tells whether the pull request was merged.

locals {
  parameters_arn = "arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter/${var.name}"
}

resource "aws_cloudwatch_log_group" "fix" {
  name              = "/${var.name}/fix"
  retention_in_days = 90
}

# Used by the task that makes corrections. Unlike the ETL, it cannot change checkpoints and cached pages.
resource "aws_iam_role" "fix" {
  name               = "${var.name}-fix"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume_role.json
}

data "aws_iam_policy_document" "fix" {
  statement {
    actions   = ["s3:ListBucket"]
    resources = [local.bucket_arn]
  }

  statement {
    actions = ["s3:GetObject"]
    resources = [
      "${local.bucket_arn}/etl-runs/*",
      "${local.bucket_arn}/genderize/*",
      "${local.bucket_arn}/page-cache/*",
    ]
  }

  statement {
    actions   = ["s3:PutObject"]
    resources = ["${local.bucket_arn}/etl-runs/*/fixes/*"]
  }
}

resource "aws_iam_role_policy" "fix" {
  name   = "s3"
  role   = aws_iam_role.fix.id
  policy = data.aws_iam_policy_document.fix.json
}

resource "aws_ecs_task_definition" "fix" {
  family                   = "${var.name}-fix"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.etl_cpu
  memory                   = var.etl_memory
  execution_role_arn       = aws_iam_role.etl_execution.arn
  task_role_arn            = aws_iam_role.fix.arn

  ephemeral_storage {
    size_in_gib = var.etl_disk
  }

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([{
    name       = "fix"
    image      = var.etl_image
    essential  = true
    entryPoint = local.container_entry_point

    # STAPI_ETL_RUN_ID is given when the task is started
    environment = [
      { name = "STAPI_ETL_FIX", value = "true" },
      { name = "STAPI_ETL_BUCKET", value = local.bucket },
      { name = "STAPI_GIT_REF", value = var.etl_git_ref },
      { name = "STAPI_ETL_PREVIOUS_RUN_ID", value = var.etl_previous_run_id },
    ]

    secrets = [{ name = "STAPI_ANTHROPIC_API_KEY", valueFrom = local.anthropic_api_key_arn }]

    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.fix.name
        awslogs-region        = var.region
        awslogs-stream-prefix = "fix"
      }
    }
  }])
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

# Started by the state machine or publish-fix.sh, which give STAPI_ETL_RUN_ID and STAPI_FIX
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

data "aws_iam_policy_document" "lambda_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["lambda.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "pull_request_state" {
  name               = "${var.name}-pull-request-state"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume_role.json
}

data "aws_iam_policy_document" "pull_request_state" {
  statement {
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.fix.arn}:*"]
  }
}

resource "aws_iam_role_policy" "pull_request_state" {
  name   = "logs"
  role   = aws_iam_role.pull_request_state.id
  policy = data.aws_iam_policy_document.pull_request_state.json
}

data "archive_file" "pull_request_state" {
  type             = "zip"
  source_file      = "${path.module}/lambda/pull_request_state.py"
  output_path      = "${path.module}/.terraform/pull_request_state.zip"
  output_file_mode = "0644"
}

resource "aws_lambda_function" "pull_request_state" {
  function_name    = "${var.name}-pull-request-state"
  role             = aws_iam_role.pull_request_state.arn
  runtime          = "python3.13"
  architectures    = ["arm64"]
  handler          = "pull_request_state.handler"
  timeout          = 30
  filename         = data.archive_file.pull_request_state.output_path
  source_code_hash = data.archive_file.pull_request_state.output_base64sha256
  depends_on       = [aws_iam_role_policy.pull_request_state]

  logging_config {
    log_format = "Text"
    log_group  = aws_cloudwatch_log_group.fix.name
  }
}
