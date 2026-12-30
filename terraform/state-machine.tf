# Runs the ETL task, resumes it after interruptions, builds the image, and sends an email at the start and at the end. When a step
# fails twice, or its check stops the ETL, Claude writes a correction (fix.tf), and the run goes on after the maintainer has merged it.
# Started by run-etl.sh with input {"runId": "...", "maxSteps": "...", "acceptedStep": "..."}; without a runId, as from schedule.tf,
# the run is named after the current month.

locals {
  # exit codes of docker/etl/run.sh (see HeadlessEtlRunner), and 124 for a timeout; after any other one the run is resumed
  outcomes = "{'0': 'finished', '2': 'stopped, a step failed', '3': 'stopped, a step did not pass validation', '4': 'paused after MAX_STEPS steps', '6': 'stopped, the check of a step found a problem', '124': 'stopped, it took too long'}"

  max_resumes = 3

  # GitHub is asked every 15 minutes, for 7 days; each time adds 9 events, and an execution can have only 25,000
  review_check_seconds = 15 * 60
  max_review_checks    = 7 * 24 * 4

  log_group_id = replace(aws_cloudwatch_log_group.etl.name, "/", "$252F")
  logs_url     = "https://${var.region}.console.aws.amazon.com/cloudwatch/home?region=${var.region}#logsV2:log-groups/log-group/${local.log_group_id}/log-events/etl$252Fetl$252F"

  fix_log_group_id = replace(aws_cloudwatch_log_group.fix.name, "/", "$252F")
  fix_logs_url     = "https://${var.region}.console.aws.amazon.com/cloudwatch/home?region=${var.region}#logsV2:log-groups/log-group/${local.fix_log_group_id}/log-events/fix$252Ffix$252F"

  network_configuration = {
    AwsvpcConfiguration = {
      Subnets        = aws_subnet.public[*].id
      SecurityGroups = [aws_security_group.etl.id]
      AssignPublicIp = "ENABLED"
    }
  }

  not_published = "{% 'made, but the pull request could not be opened, see the log group ${aws_cloudwatch_log_group.fix.name}. To try again: publish-fix.sh ' & $runId & ' ' & $fix %}"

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
    resources = ["${aws_ecs_task_definition.etl.arn_without_revision}:*", "${aws_ecs_task_definition.fix.arn_without_revision}:*"]
  }

  statement {
    actions   = ["ecs:DescribeTasks", "ecs:StopTask"]
    resources = ["arn:aws:ecs:${var.region}:${data.aws_caller_identity.current.account_id}:task/${aws_ecs_cluster.main.name}/*"]
  }

  statement {
    actions   = ["iam:PassRole"]
    resources = [aws_iam_role.etl.arn, aws_iam_role.etl_execution.arn, aws_iam_role.fix.arn]

    condition {
      test     = "StringEquals"
      variable = "iam:PassedToService"
      values   = ["ecs-tasks.amazonaws.com"]
    }
  }

  statement {
    actions   = ["codebuild:BatchGetBuilds", "codebuild:StartBuild", "codebuild:StopBuild"]
    resources = [aws_codebuild_project.image_build.arn, aws_codebuild_project.fix_publish.arn]
  }

  statement {
    actions   = ["lambda:InvokeFunction"]
    resources = [aws_lambda_function.pull_request_state.arn]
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
    actions = ["s3:GetObject"]
    resources = [
      "${local.bucket_arn}/etl-runs/*/problem.txt",
      "${local.bucket_arn}/etl-runs/*/fixes/latest.json",
      "${local.bucket_arn}/etl-runs/*/fixes/*/pull-request.json",
    ]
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
          runId        = "{% $exists($states.input.runId) ? $states.input.runId : $substring($states.context.Execution.StartTime, 0, 7) %}"
          maxSteps     = "{% $exists($states.input.maxSteps) ? $states.input.maxSteps : '' %}"
          acceptedStep = "{% $exists($states.input.acceptedStep) ? $states.input.acceptedStep : '' %}"
          resumes      = 0
          image        = "not built"
          problem      = ""
          correction   = ""
          failedAfter  = ""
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
        Default = "SendStartEmail"
      }

      # when none comes on the day of the schedule, the run has not started
      SendStartEmail = {
        Type     = "Task"
        Resource = "arn:aws:states:::sns:publish"
        Arguments = {
          TopicArn = aws_sns_topic.alerts.arn
          Subject  = "STAPI ETL started"
          Message  = "{% 'Run: ' & $runId & '\\nAnother email comes when it ends, or when a correction waits for your review.' %}"
        }
        Catch = [{ ErrorEquals = ["States.ALL"], Next = "RunEtl" }]
        Next  = "RunEtl"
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
          Cluster              = aws_ecs_cluster.main.arn
          TaskDefinition       = aws_ecs_task_definition.etl.arn
          LaunchType           = "FARGATE"
          NetworkConfiguration = local.network_configuration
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
          {
            # the first failure of a step can be a passing one, like a source that did not answer
            Condition = "{% $exitCode = 2 and $failedAfter != $lastStep %}"
            Assign    = { failedAfter = "{% $lastStep %}", resumes = "{% $resumes + 1 %}" }
            Next      = "WaitBeforeResume"
          },
          { Condition = "{% $exitCode = 0 %}", Next = "BuildImage" },
          { Condition = "{% $exitCode in [2, 6] %}", Next = "ReadProblem" },
        ]
        Default = "SendEmail"
      }

      WaitBeforeResume = {
        Type    = "Wait"
        Seconds = 600
        Next    = "RunEtl"
      }

      # written by the ETL when a step fails, or its check stops the run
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
          Next        = "IsFixWanted"
        }]
        Next = "IsFixWanted"
      }

      IsFixWanted = {
        Type    = "Choice"
        Choices = [{ Condition = "{% ${var.etl_step_check && var.etl_step_fix} %}", Assign = { fixStarts = 0 }, Next = "FixStep" }]
        Default = "SendEmail"
      }

      # Started again only when Claude was not asked anything yet: when the task did not start (-1), or run.sh failed before the application (75).
      # After other interruptions, the costs until then are not known.
      FixStep = {
        Type           = "Task"
        Resource       = "arn:aws:states:::ecs:runTask.sync"
        TimeoutSeconds = 2 * 24 * 3600
        Arguments = {
          Cluster              = aws_ecs_cluster.main.arn
          TaskDefinition       = aws_ecs_task_definition.fix.arn
          LaunchType           = "FARGATE"
          NetworkConfiguration = local.network_configuration
          Overrides = {
            ContainerOverrides = [{
              Name        = "fix"
              Environment = [{ Name = "STAPI_ETL_RUN_ID", Value = "{% $runId %}" }]
            }]
          }
        }
        Assign = { fixExitCode = 0 }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign = {
            fixExitCode = "{% ($task := ${local.failed_task}; $code := $task.Containers[Name = 'fix'].ExitCode; $exists($code) ? $code : ($exists($task.StartedAt) or $states.errorOutput.Error = 'States.Timeout' ? -2 : -1)) %}"
            correction  = "{% ($arn := ${local.failed_task}.TaskArn; 'none, because the task for it failed.' & ($exists($arn) ? ' Logs: ${local.fix_logs_url}' & $split($arn, '/')[-1] : ' ' & $states.errorOutput.Error)) %}"
          }
          Next = "HasFixEnded"
        }]
        Next = "HasFixEnded"
      }

      # exit codes of StepFixRunner; after any other one, latest.json can be from an earlier correction
      HasFixEnded = {
        Type = "Choice"
        Choices = [
          { Condition = "{% $fixExitCode in [0, 7] %}", Next = "ReadFix" },
          {
            Condition = "{% $fixExitCode in [-1, 75] and $fixStarts < ${local.max_resumes} %}"
            Assign    = { fixStarts = "{% $fixStarts + 1 %}" }
            Next      = "WaitBeforeFix"
          },
        ]
        Default = "SendEmail"
      }

      WaitBeforeFix = {
        Type    = "Wait"
        Seconds = 600
        Next    = "FixStep"
      }

      ReadFix = {
        Type     = "Task"
        Resource = "arn:aws:states:::aws-sdk:s3:getObject"
        Arguments = {
          Bucket = local.bucket
          Key    = "{% 'etl-runs/' & $runId & '/fixes/latest.json' %}"
        }
        Assign = {
          fix        = "{% $parse($states.result.Body).fix %}"
          correction = "{% ($latest := $parse($states.result.Body); $latest.successful ? $latest.title : 'none. ' & $latest.reason) %}"
        }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign      = { fixExitCode = -1, correction = "unknown, because its result could not be read" }
          Next        = "SendEmail"
        }]
        Next = "IsFixed"
      }

      IsFixed = {
        Type    = "Choice"
        Choices = [{ Condition = "{% $fixExitCode = 0 %}", Next = "PublishFix" }]
        Default = "SendEmail"
      }

      PublishFix = {
        Type           = "Task"
        Resource       = "arn:aws:states:::codebuild:startBuild.sync"
        TimeoutSeconds = 2 * 3600
        Arguments = {
          ProjectName = aws_codebuild_project.fix_publish.name
          EnvironmentVariablesOverride = [
            { Name = "STAPI_ETL_RUN_ID", Value = "{% $runId %}" },
            { Name = "STAPI_FIX", Value = "{% $fix %}" },
          ]
        }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign      = { correction = local.not_published }
          Next        = "SendEmail"
        }]
        Next = "ReadPullRequest"
      }

      ReadPullRequest = {
        Type     = "Task"
        Resource = "arn:aws:states:::aws-sdk:s3:getObject"
        Arguments = {
          Bucket = local.bucket
          Key    = "{% 'etl-runs/' & $runId & '/fixes/' & $fix & '/pull-request.json' %}"
        }
        Assign = {
          pullRequest  = "{% $parse($states.result.Body) %}"
          reviewChecks = 0
        }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign      = { correction = local.not_published }
          Next        = "SendEmail"
        }]
        Next = "SendReviewEmail"
      }

      SendReviewEmail = {
        Type     = "Task"
        Resource = "arn:aws:states:::sns:publish"
        Arguments = {
          TopicArn = aws_sns_topic.alerts.arn
          Subject  = "STAPI ETL waits for your review of a correction"
          Message = join("", [
            "{% 'A problem in a step stopped the run ' & $runId & ', and Claude wrote a correction:\\n' & $correction & '\\n' & $pullRequest.url",
            " & ($pullRequest.linesToCheck = 0 ? '' : '\\n\\nLook closely at ' & $string($pullRequest.linesToCheck) & ' added lines listed in the pull request.')",
            " & '\\n\\nWithin about 15 minutes after you merge it, the run goes on by itself. If you close it, the run stays stopped.'",
            " & '\\nLast step with a checkpoint: ' & $lastStep",
            " & '\\n\\n' & $problem %}",
          ])
        }
        Next = "WaitForReview"
      }

      WaitForReview = {
        Type    = "Wait"
        Seconds = local.review_check_seconds
        Next    = "CheckPullRequest"
      }

      CheckPullRequest = {
        Type     = "Task"
        Resource = "arn:aws:states:::lambda:invoke"
        Arguments = {
          FunctionName = aws_lambda_function.pull_request_state.arn
          Payload      = { number = "{% $pullRequest.number %}" }
        }
        Assign = {
          reviewState  = "{% $states.result.Payload.state %}"
          reviewChecks = "{% $reviewChecks + 1 %}"
        }
        Catch = [{
          ErrorEquals = ["States.ALL"]
          Assign      = { reviewState = "unknown", reviewChecks = "{% $reviewChecks + 1 %}" }
          Next        = "IsMerged"
        }]
        Next = "IsMerged"
      }

      IsMerged = {
        Type = "Choice"
        Choices = [
          {
            Condition = "{% $reviewState = 'merged' %}"
            Assign    = { resumes = 0, problem = "", correction = "" }
            Next      = "RunEtl"
          },
          {
            Condition = "{% $reviewState = 'closed' %}"
            Assign    = { correction = "{% 'not used, because the pull request was closed without a merge: ' & $pullRequest.url %}" }
            Next      = "SendEmail"
          },
          {
            Condition = "{% $reviewChecks >= ${local.max_review_checks} %}"
            Assign    = { correction = "{% 'was not merged in 7 days. After you merge it, resume the run yourself: ' & $pullRequest.url %}" }
            Next      = "SendEmail"
          },
        ]
        Default = "WaitForReview"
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
            " & ($correction = '' ? '' : '\\n\\nCorrection by Claude: ' & $correction)",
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
