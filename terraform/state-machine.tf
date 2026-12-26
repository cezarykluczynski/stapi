# Runs the ETL task, resumes it after interruptions, builds the image, and sends an email. Started by run-etl.sh with input
# {"runId": "...", "maxSteps": "...", "acceptedStep": "..."}; without a runId, the run is named after the current day.

locals {
  # exit codes of docker/etl/run.sh (see HeadlessEtlRunner), and 124 for a timeout; after any other one the run is resumed
  outcomes = "{'0': 'finished', '2': 'stopped, a step failed', '3': 'stopped, a step did not pass validation', '4': 'paused after MAX_STEPS steps', '6': 'stopped, the check of a step found a problem', '124': 'stopped, it took too long'}"

  max_resumes  = 3
  log_group_id = replace(aws_cloudwatch_log_group.etl.name, "/", "$252F")
  logs_url     = "https://${var.region}.console.aws.amazon.com/cloudwatch/home?region=${var.region}#logsV2:log-groups/log-group/${local.log_group_id}/log-events/etl$252Fetl$252F"

  # description of the stopped task; empty when the task could not be started, as the error is not JSON then
  failed_task = "($cause := $states.errorOutput.Cause; $substring($cause, 0, 1) = '{' ? $parse($cause) : {})"
}

data "aws_iam_policy_document" "states_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["states.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "etl_state_machine" {
  name               = "${var.name}-etl-state-machine"
  assume_role_policy = data.aws_iam_policy_document.states_assume_role.json
}

data "aws_iam_policy_document" "etl_state_machine" {
  statement {
    actions   = ["ecs:RunTask"]
    resources = ["${aws_ecs_task_definition.etl.arn_without_revision}:*"]
  }

  statement {
    actions   = ["ecs:DescribeTasks", "ecs:StopTask"]
    resources = ["arn:aws:ecs:${var.region}:${data.aws_caller_identity.current.account_id}:task/${aws_ecs_cluster.main.name}/*"]
  }

  statement {
    actions   = ["iam:PassRole"]
    resources = [aws_iam_role.etl.arn, aws_iam_role.etl_execution.arn]

    condition {
      test     = "StringEquals"
      variable = "iam:PassedToService"
      values   = ["ecs-tasks.amazonaws.com"]
    }
  }

  statement {
    actions   = ["codebuild:BatchGetBuilds", "codebuild:StartBuild", "codebuild:StopBuild"]
    resources = [aws_codebuild_project.image_build.arn]
  }

  # rules managed by Step Functions, which tell it that the task or the build has stopped
  statement {
    actions = ["events:DescribeRule", "events:PutRule", "events:PutTargets"]
    resources = [
      "arn:aws:events:${var.region}:${data.aws_caller_identity.current.account_id}:rule/StepFunctionsGetEventsForECSTaskRule",
      "arn:aws:events:${var.region}:${data.aws_caller_identity.current.account_id}:rule/StepFunctionsGetEventForCodeBuildStartBuildRule",
    ]
  }

  statement {
    actions   = ["states:ListExecutions"]
    resources = ["arn:aws:states:${var.region}:${data.aws_caller_identity.current.account_id}:stateMachine:${var.name}-etl"]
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
    resources = ["${local.bucket_arn}/etl-runs/*/problem.txt"]
  }

  statement {
    actions   = ["sns:Publish"]
    resources = [aws_sns_topic.alerts.arn]
  }
}

resource "aws_iam_role_policy" "etl_state_machine" {
  name   = "run-etl"
  role   = aws_iam_role.etl_state_machine.id
  policy = data.aws_iam_policy_document.etl_state_machine.json
}

resource "aws_sfn_state_machine" "etl" {
  name       = "${var.name}-etl"
  role_arn   = aws_iam_role.etl_state_machine.arn
  depends_on = [aws_iam_role_policy.etl_state_machine]

  definition = jsonencode({
    QueryLanguage = "JSONata"
    StartAt       = "Prepare"

    States = {
      Prepare = {
        Type = "Pass"
        Assign = {
          runId        = "{% $exists($states.input.runId) ? $states.input.runId : $substring($states.context.Execution.StartTime, 0, 10) %}"
          maxSteps     = "{% $exists($states.input.maxSteps) ? $states.input.maxSteps : '' %}"
          acceptedStep = "{% $exists($states.input.acceptedStep) ? $states.input.acceptedStep : '' %}"
          resumes      = 0
          image        = "not built"
          problem      = ""
        }
        Next = "CountRunningExecutions"
      }

      # two tasks at once would write to the same page cache, and the wikis would get twice the requests
      CountRunningExecutions = {
        Type     = "Task"
        Resource = "arn:aws:states:::aws-sdk:sfn:listExecutions"
        Arguments = {
          StateMachineArn = "{% $states.context.StateMachine.Id %}"
          StatusFilter    = "RUNNING"
        }
        Assign = { executions = "{% $count($states.result.Executions) %}" }
        Next   = "IsAnotherRunning"
      }

      IsAnotherRunning = {
        Type    = "Choice"
        Choices = [{ Condition = "{% $executions > 1 %}", Next = "AnotherIsRunning" }]
        Default = "RunEtl"
      }

      AnotherIsRunning = {
        Type  = "Fail"
        Error = "AnotherIsRunning"
        Cause = "Not started, because another execution is running."
      }

      RunEtl = {
        Type           = "Task"
        Resource       = "arn:aws:states:::ecs:runTask.sync"
        TimeoutSeconds = 7 * 24 * 3600
        Arguments = {
          Cluster        = aws_ecs_cluster.main.arn
          TaskDefinition = aws_ecs_task_definition.etl.arn
          LaunchType     = "FARGATE"
          NetworkConfiguration = {
            AwsvpcConfiguration = {
              Subnets        = aws_subnet.public[*].id
              SecurityGroups = [aws_security_group.etl.id]
              AssignPublicIp = "ENABLED"
            }
          }
          Overrides = {
            ContainerOverrides = [{
              Name = "etl"
              Environment = [
                { Name = "STAPI_ETL_RUN_ID", Value = "{% $runId %}" },
                { Name = "STAPI_ETL_MAX_STEPS", Value = "{% $maxSteps %}" },
                { Name = "STAPI_ETL_ACCEPTED_STEP", Value = "{% $acceptedStep %}" },
              ]
            }]
          }
        }
        Assign = {
          exitCode = 0
          reason   = ""
          taskId   = "{% $split($states.result.TaskArn, '/')[-1] %}"
        }
        Catch = [
          {
            ErrorEquals = ["States.Timeout"]
            Assign      = { exitCode = 124, reason = "", taskId = "" }
            Next        = "ListCheckpoints"
          },
          {
            ErrorEquals = ["States.ALL"]
            Assign = {
              # -1 when the container did not start or was killed
              exitCode = "{% ($code := ${local.failed_task}.Containers[Name = 'etl'].ExitCode; $exists($code) ? $code : -1) %}"
              reason   = "{% ($reason := ${local.failed_task}.StoppedReason; $exists($reason) ? $reason : $states.errorOutput.Error & ': ' & $states.errorOutput.Cause) %}"
              taskId   = "{% ($arn := ${local.failed_task}.TaskArn; $exists($arn) ? $split($arn, '/')[-1] : '') %}"
            }
            Next = "ListCheckpoints"
          },
        ]
        Next = "ListCheckpoints"
      }

      ListCheckpoints = {
        Type     = "Task"
        Resource = "arn:aws:states:::aws-sdk:s3:listObjectsV2"
        Arguments = {
          Bucket = local.bucket
          Prefix = "{% 'etl-runs/' & $runId & '/' %}"
        }
        Assign = {
          lastStep = "{% ($keys := $sort($states.result.Contents.Key[$contains($, /\\.sql$/)]); $exists($keys) ? $replace($split($keys[-1], '/')[-1], '.sql', '') : 'none') %}"
        }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign      = { lastStep = "unknown" }
          Next        = "IsInterrupted"
        }]
        Next = "IsInterrupted"
      }

      IsInterrupted = {
        Type = "Choice"
        Choices = [
          {
            Condition = "{% $not($exists($lookup(${local.outcomes}, $string($exitCode)))) and $resumes < ${local.max_resumes} %}"
            Assign    = { resumes = "{% $resumes + 1 %}" }
            Next      = "WaitBeforeResume"
          },
          { Condition = "{% $exitCode = 0 %}", Next = "BuildImage" },
          { Condition = "{% $exitCode = 6 %}", Next = "ReadProblem" },
        ]
        Default = "SendEmail"
      }

      WaitBeforeResume = {
        Type    = "Wait"
        Seconds = 600
        Next    = "RunEtl"
      }

      # written by the ETL when the check of a step stops it
      ReadProblem = {
        Type     = "Task"
        Resource = "arn:aws:states:::aws-sdk:s3:getObject"
        Arguments = {
          Bucket = local.bucket
          Key    = "{% 'etl-runs/' & $runId & '/problem.txt' %}"
        }
        Assign = { problem = "{% $states.result.Body %}" }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign      = { problem = "The report could not be read, see the logs." }
          Next        = "SendEmail"
        }]
        Next = "SendEmail"
      }

      BuildImage = {
        Type           = "Task"
        Resource       = "arn:aws:states:::codebuild:startBuild.sync"
        TimeoutSeconds = 3 * 3600
        Arguments = {
          ProjectName                  = aws_codebuild_project.image_build.name
          EnvironmentVariablesOverride = [{ Name = "STAPI_ETL_RUN_ID", Value = "{% $runId %}" }]
        }
        Assign = { image = "built" }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign      = { image = "failed" }
          Next        = "SendEmail"
        }]
        Next = "SendEmail"
      }

      SendEmail = {
        Type     = "Task"
        Resource = "arn:aws:states:::sns:publish"
        Arguments = {
          TopicArn = aws_sns_topic.alerts.arn
          Subject  = "{% ($outcome := $lookup(${local.outcomes}, $string($exitCode)); 'STAPI ETL ' & ($exists($outcome) ? $outcome : 'interrupted') & ($image = 'failed' ? ', but the image build failed' : '')) %}"
          Message = join("", [
            "{% 'Run: ' & $runId",
            " & '\\nLast step with a checkpoint: ' & $lastStep",
            " & '\\nExit code: ' & $string($exitCode)",
            " & ($reason = '' ? '' : '\\nReason: ' & $reason)",
            " & '\\nAutomatic resumes: ' & $string($resumes)",
            " & ($taskId = '' ? '' : '\\nLogs: ${local.logs_url}' & $taskId)",
            " & ($image = 'failed' ? '\\nImage: failed, see the log group ${aws_cloudwatch_log_group.image.name}' : '')",
            " & ($image = 'built' ? '\\n\\nThe image is built and tested. To publish it: publish-image.sh ' & $runId : '\\n\\nTo resume: run-etl.sh ' & $runId)",
            " & ($problem = '' ? '' : '\\n\\n' & $problem) %}",
          ])
        }
        Next = "IsSuccessful"
      }

      IsSuccessful = {
        Type    = "Choice"
        Choices = [{ Condition = "{% $exitCode in [0, 4] and $image != 'failed' %}", Next = "Finished" }]
        Default = "Stopped"
      }

      Finished = {
        Type = "Succeed"
      }

      Stopped = {
        Type  = "Fail"
        Error = "EtlStopped"
        Cause = "{% 'Exit code ' & $string($exitCode) & ' after ' & $lastStep %}"
      }
    }
  })
}
