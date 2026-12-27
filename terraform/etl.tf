# One Fargate task runs all ETL steps. It uses a public image, and clones and builds the code itself, so a resumed run picks
# up fixes pushed in the meantime.

locals {
  bucket                = data.aws_ssm_parameter.etl_bucket.insecure_value
  bucket_arn            = "arn:aws:s3:::${local.bucket}"
  genderize_api_key_arn = "arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter/${var.name}/genderize-api-key"
  anthropic_api_key_arn = "arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter/${var.name}/anthropic-api-key"

  container_entry_point = ["bash", "-euc", <<-EOT
    trap 'exit 75' ERR
    apt-get update -qq
    apt-get install -y -qq --no-install-recommends ca-certificates git > /dev/null
    git clone --quiet --single-branch --branch "$STAPI_GIT_REF" https://github.com/cezarykluczynski/stapi.git /stapi
    git -C /stapi log -1 --format='Running commit %H'
    exec bash /stapi/docker/etl/run.sh "$@"
  EOT
    , "etl"
  ]
}

data "aws_caller_identity" "current" {}

# Existing bucket for checkpoints, reports, cached wiki pages and genderize.io answers; its name is kept only in AWS
data "aws_ssm_parameter" "etl_bucket" {
  name = "/${var.name}/etl-bucket"
}

resource "aws_ecs_cluster" "main" {
  name = var.name
}

resource "aws_cloudwatch_log_group" "etl" {
  name              = "/${var.name}/etl"
  retention_in_days = 90
}

data "aws_iam_policy_document" "ecs_tasks_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ecs-tasks.amazonaws.com"]
    }
  }
}

# Used by ECS to start the tasks, also the one in fix.tf
resource "aws_iam_role" "etl_execution" {
  name               = "${var.name}-etl-execution"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume_role.json
}

data "aws_iam_policy_document" "etl_execution" {
  statement {
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.etl.arn}:*", "${aws_cloudwatch_log_group.fix.arn}:*"]
  }

  statement {
    actions   = ["ssm:GetParameters"]
    resources = [local.genderize_api_key_arn, local.anthropic_api_key_arn]
  }
}

resource "aws_iam_role_policy" "etl_execution" {
  name   = "start-task"
  role   = aws_iam_role.etl_execution.id
  policy = data.aws_iam_policy_document.etl_execution.json
}

# Used by the ETL itself; prefixes as in application-fargate.properties. The Terraform state in the same bucket is out of reach.
resource "aws_iam_role" "etl" {
  name               = "${var.name}-etl"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume_role.json
}

data "aws_iam_policy_document" "etl" {
  statement {
    actions   = ["s3:ListBucket"]
    resources = [local.bucket_arn]
  }

  statement {
    actions = ["s3:GetObject", "s3:PutObject"]
    resources = [
      "${local.bucket_arn}/etl-runs/*",
      "${local.bucket_arn}/genderize/*",
      "${local.bucket_arn}/page-cache/*",
    ]
  }

  statement {
    actions   = ["s3:DeleteObject"]
    resources = ["${local.bucket_arn}/page-cache/*"]
  }
}

resource "aws_iam_role_policy" "etl" {
  name   = "s3"
  role   = aws_iam_role.etl.id
  policy = data.aws_iam_policy_document.etl.json
}

resource "aws_ecs_task_definition" "etl" {
  family                   = "${var.name}-etl"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = var.etl_cpu
  memory                   = var.etl_memory
  execution_role_arn       = aws_iam_role.etl_execution.arn
  task_role_arn            = aws_iam_role.etl.arn

  ephemeral_storage {
    size_in_gib = var.etl_disk
  }

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64"
  }

  container_definitions = jsonencode([{
    name       = "etl"
    image      = var.etl_image
    essential  = true
    entryPoint = local.container_entry_point

    # STAPI_ETL_RUN_ID, and optionally STAPI_ETL_MAX_STEPS and STAPI_ETL_ACCEPTED_STEP, are given when the task is started
    environment = [
      { name = "STAPI_ETL_BUCKET", value = local.bucket },
      { name = "STAPI_GIT_REF", value = var.etl_git_ref },
      { name = "STAPI_ETL_STEP_CHECK", value = tostring(var.etl_step_check) },
      { name = "STAPI_ETL_PREVIOUS_RUN_ID", value = var.etl_previous_run_id },
    ]

    secrets = [
      { name = "STAPI_GENDERIZE_API_KEY", valueFrom = local.genderize_api_key_arn },
      { name = "STAPI_ANTHROPIC_API_KEY", valueFrom = local.anthropic_api_key_arn },
    ]

    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.etl.name
        awslogs-region        = var.region
        awslogs-stream-prefix = "etl"
      }
    }
  }])
}
