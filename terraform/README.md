# ETL on AWS

Runs all ETL steps in one private Fargate task. The task starts from a public PostgreSQL image, clones and builds this
repository (`docker/etl/run.sh`), and keeps checkpoints, step reports and cached wiki pages in S3. Nothing runs between ETL
runs.

This repository is public. The name of the bucket, the account ID and plan output stay out of it. Settings that are not public
are kept in the SSM Parameter Store of the AWS account, not in local files. Terraform is applied only by the maintainer, from
their own computer.

## Setup

Needs Terraform 1.11 or newer, the AWS CLI and an existing S3 bucket. The Terraform state is kept in the bucket under
`terraform/`.

1. In the AWS console, create an IAM policy from `deploy-policy.json`, with `BUCKET` replaced by the name of the bucket, and an
   IAM user without console access that has only this policy. Create an access key for the user, and set it in the environment
   variables `STAPI_DEPLOY_AWS_ACCESS_KEY_ID` and `STAPI_DEPLOY_AWS_SECRET_ACCESS_KEY`.

2. In the AWS console, region eu-central-1, create these parameters in Systems Manager, Parameter Store:

   | Name | Type | Value |
   |---|---|---|
   | `/stapi/etl-bucket` | String | name of the bucket |
   | `/stapi/genderize-api-key` | SecureString | genderize.io API key |
   | `/stapi/anthropic-api-key` | SecureString | Claude API key, for the checks after each step |
   | `/stapi/alert-email` | String | email address that is told how each run ended |
   | `/stapi/docker-hub-token` | SecureString | Docker Hub personal access token with read and write access |

3. Create the resources. The name of the bucket is needed only for `init`:

   ```bash
   source deploy-credentials.sh
   terraform init -backend-config="bucket=NAME"
   terraform apply
   ```

4. Upload the legal pages of stapi.co to the bucket, as `legal/termsOfService.html`, `legal/termsOfServiceTranslation.html`,
   `legal/privacyPolicy.html` and `legal/privacyPolicyTranslation.html`. They become part of the published image; without them, it
   is not built.

5. Click the link in the email from AWS that asks to confirm the subscription. No other emails are sent until then.

## Running

```bash
./run-etl.sh test-1 1      # one step
./run-etl.sh test-1        # resume the same run after its last checkpoint, all remaining steps
./run-etl.sh test-1 --accept CREATE_MAGAZINES  # the same, after the check of this step stopped the run, but its data is right
```

The script starts the state machine in `state-machine.tf`, which runs the task and sends an email when the run ends. When the
task is interrupted, for example because it was killed or could not start, it is started again after 10 minutes and continues
after the last checkpoint, up to 3 times. When a step fails, the run stops, as it would most likely fail again; push a fix, then
resume the run with the same `RUN_ID`.

After each step, Claude checks the data against stapi.co (see "Step checks" in `etl/CLAUDE.md`), which costs money; the variable
`etl_step_check` turns this off. When it finds something that a change in the code would correct, the run stops before the
checkpoint of that step, and the report is in the email. Push a fix and resume the run: the step runs again. If the data is right as
it is, resume the run with `--accept` and the name of the step: its check then stops the run only for something that was not in the
report. The variable `etl_previous_run_id` names the run whose data stapi.co serves.

After the last step, the state machine builds the Docker image of the API for x64 and arm64 on CodeBuild
(`docker/image/build.sh`): it takes the data from the last checkpoint, checks that every search endpoint of both images returns
something and that the legal pages are not blank, and stores the image in the bucket under `images/`. Nothing is published until
the maintainer runs:

```bash
./publish-image.sh test-1  # pushes the tested image to Docker Hub, tagged with the data version (yyyy-MM) and latest
```

If only the image build failed, `./run-etl.sh RUN_ID` repeats it, as there are no ETL steps left to run.

Logs are in the CloudWatch log groups `/stapi/etl` and `/stapi/image`; checkpoints and step reports in the bucket under
`etl-runs/RUN_ID/`. The exit code of the container is the one of the headless ETL (see `etl.headless` in
`application.properties`). Do not run the ETL locally with the same page cache while a task is running.
