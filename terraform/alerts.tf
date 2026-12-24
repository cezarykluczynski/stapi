# Emails about ETL runs

# The address is kept only in AWS
data "aws_ssm_parameter" "alert_email" {
  name = "/${var.name}/alert-email"
}

resource "aws_sns_topic" "alerts" {
  name         = "${var.name}-alerts"
  display_name = "STAPI"
}

resource "aws_sns_topic_subscription" "alerts" {
  topic_arn = aws_sns_topic.alerts.arn
  protocol  = "email"
  endpoint  = data.aws_ssm_parameter.alert_email.value
}

# The state machine sends its own email, unless it is the state machine that failed
resource "aws_cloudwatch_event_rule" "etl_state_machine_failed" {
  name = "${var.name}-etl-state-machine-failed"

  event_pattern = jsonencode({
    source      = ["aws.states"]
    detail-type = ["Step Functions Execution Status Change"]
    detail = {
      stateMachineArn = [aws_sfn_state_machine.etl.arn]
      status          = ["FAILED"]
      error           = [{ anything-but = ["EtlStopped"] }]
    }
  })
}

resource "aws_cloudwatch_event_target" "etl_state_machine_failed" {
  rule = aws_cloudwatch_event_rule.etl_state_machine_failed.name
  arn  = aws_sns_topic.alerts.arn
}

data "aws_iam_policy_document" "alerts" {
  statement {
    actions   = ["sns:Publish"]
    resources = [aws_sns_topic.alerts.arn]

    principals {
      type        = "Service"
      identifiers = ["events.amazonaws.com"]
    }

    condition {
      test     = "ArnEquals"
      variable = "aws:SourceArn"
      values   = [aws_cloudwatch_event_rule.etl_state_machine_failed.arn]
    }
  }
}

resource "aws_sns_topic_policy" "alerts" {
  arn    = aws_sns_topic.alerts.arn
  policy = data.aws_iam_policy_document.alerts.json
}
