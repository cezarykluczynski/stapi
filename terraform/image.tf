# Builds the Docker image of the API after an ETL run, and publishes it to Docker Hub. These are two separate projects, because
# the build runs code of all dependencies, and must not have access to the Docker Hub token.

locals {
  docker_hub_token_arn = "arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter/${var.name}/docker-hub-token"
  codebuild_image      = "aws/codebuild/standard:8.0"
}

resource "aws_cloudwatch_log_group" "image" {
  name              = "/${var.name}/image"
  retention_in_days = 90
}

data "aws_iam_policy_document" "codebuild_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["codebuild.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "image_build" {
  name               = "${var.name}-image-build"
  assume_role_policy = data.aws_iam_policy_document.codebuild_assume_role.json
}

data "aws_iam_policy_document" "image_build" {
  statement {
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.image.arn}:*"]
  }

  statement {
    actions   = ["s3:ListBucket"]
    resources = [local.bucket_arn]

    condition {
      test     = "StringLike"
      variable = "s3:prefix"
      values   = ["etl-runs/*"]
    }
  }

  statement {
    actions   = ["s3:GetObject"]
    resources = ["${local.bucket_arn}/etl-runs/*", "${local.bucket_arn}/legal/*"]
  }

  statement {
    actions   = ["s3:PutObject"]
    resources = ["${local.bucket_arn}/images/*"]
  }
}

resource "aws_iam_role_policy" "image_build" {
  name   = "build-image"
  role   = aws_iam_role.image_build.id
  policy = data.aws_iam_policy_document.image_build.json
}

# Started by the state machine, which gives STAPI_ETL_RUN_ID
resource "aws_codebuild_project" "image_build" {
  name           = "${var.name}-image-build"
  service_role   = aws_iam_role.image_build.arn
  build_timeout  = 60
  queued_timeout = 60

  source {
    type = "NO_SOURCE"
    buildspec = yamlencode({
      version = "0.2"
      phases = {
        build = {
          commands = [
            "git clone --quiet --depth 1 --branch \"$STAPI_GIT_REF\" https://github.com/cezarykluczynski/stapi.git /stapi",
            "git -C /stapi log -1 --format='Building commit %H'",
            "bash /stapi/docker/image/build.sh",
          ]
        }
      }
    })
  }

  environment {
    type            = "LINUX_CONTAINER"
    compute_type    = "BUILD_GENERAL1_MEDIUM"
    image           = local.codebuild_image
    privileged_mode = true # runs Docker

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
      group_name  = aws_cloudwatch_log_group.image.name
      stream_name = "build"
    }
  }
}

resource "aws_iam_role" "image_publish" {
  name               = "${var.name}-image-publish"
  assume_role_policy = data.aws_iam_policy_document.codebuild_assume_role.json
}

data "aws_iam_policy_document" "image_publish" {
  statement {
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.image.arn}:*"]
  }

  statement {
    actions   = ["s3:GetObject"]
    resources = ["${local.bucket_arn}/images/*"]
  }

  statement {
    actions   = ["ssm:GetParameter"]
    resources = [local.docker_hub_token_arn]
  }
}

resource "aws_iam_role_policy" "image_publish" {
  name   = "publish-image"
  role   = aws_iam_role.image_publish.id
  policy = data.aws_iam_policy_document.image_publish.json
}

# Started only by publish-image.sh, which gives STAPI_ETL_RUN_ID; publishes exactly the image that was tested
resource "aws_codebuild_project" "image_publish" {
  name           = "${var.name}-image-publish"
  service_role   = aws_iam_role.image_publish.arn
  build_timeout  = 30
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
            apt-get update -qq
            apt-get install -y -qq --no-install-recommends skopeo > /dev/null
            aws s3 cp --only-show-errors "s3://$STAPI_ETL_BUCKET/images/$STAPI_ETL_RUN_ID.tar" image.tar
            version=$(skopeo inspect --config oci-archive:image.tar | jq -r '.config.Env[] | select(startswith("STAPI_DATA_VERSION=")) | split("=")[1]')
            [[ $version =~ ^[0-9]{4}-[0-9]{2}$ ]] || { echo "Unexpected data version $version." >&2; exit 1; }
            aws ssm get-parameter --name "/${var.name}/docker-hub-token" --with-decryption --query Parameter.Value --output text |
              skopeo login --username "$DOCKER_HUB_USER" --password-stdin docker.io
            for tag in "$version" latest; do
              skopeo copy --quiet --all oci-archive:image.tar "docker://docker.io/$DOCKER_HUB_USER/stapi:$tag"
              echo "Published $tag."
            done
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
      name  = "DOCKER_HUB_USER"
      value = var.docker_hub_user
    }
  }

  artifacts {
    type = "NO_ARTIFACTS"
  }

  logs_config {
    cloudwatch_logs {
      group_name  = aws_cloudwatch_log_group.image.name
      stream_name = "publish"
    }
  }
}
