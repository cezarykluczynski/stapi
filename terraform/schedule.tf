# Starts the state machine every month, which names the run after the month. When another run has not ended yet, the new one stops
# at once, and an email tells so.

data "aws_iam_policy_document" "scheduler_assume_role" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["scheduler.amazonaws.com"]
    }

    condition {
      test     = "StringEquals"
      variable = "aws:SourceAccount"
      values   = [data.aws_caller_identity.current.account_id]
    }
  }
}

resource "aws_iam_role" "etl_schedule" {
  name               = "${var.name}-etl-schedule"
  assume_role_policy = data.aws_iam_policy_document.scheduler_assume_role.json
}

data "aws_iam_policy_document" "etl_schedule" {
  statement {
    actions   = ["states:StartExecution"]
    resources = [aws_sfn_state_machine.etl.arn]
  }
}

resource "aws_iam_role_policy" "etl_schedule" {
  name   = "start-etl"
  role   = aws_iam_role.etl_schedule.id
  policy = data.aws_iam_policy_document.etl_schedule.json
}

resource "aws_scheduler_schedule" "etl" {
  name        = "${var.name}-etl"
  description = "Monthly ETL run"
  state       = var.etl_schedule ? "ENABLED" : "DISABLED"
  depends_on  = [aws_iam_role_policy.etl_schedule]

  # first Friday of the month, as 1 is Sunday
  schedule_expression          = "cron(0 5 ? * 6#1 *)"
  schedule_expression_timezone = "UTC"
  # runs before this day are started by hand
  start_date = "2027-03-01T00:00:00Z"

  flexible_time_window {
    mode = "OFF"
  }

  target {
    arn      = aws_sfn_state_machine.etl.arn
    role_arn = aws_iam_role.etl_schedule.arn
    input    = "{}"

    retry_policy {
      maximum_event_age_in_seconds = 3600
      maximum_retry_attempts       = 10
    }
  }
}
