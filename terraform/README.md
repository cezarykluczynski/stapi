# ETL on AWS

Runs all ETL steps in one private Fargate task. The task starts from a public PostgreSQL image, clones and builds this
repository (`docker/etl/run.sh`), and keeps checkpoints, step reports and cached wiki pages in S3. When the check of a step stops
the run, Claude writes a correction, which becomes a pull request. A run starts by itself every month. Nothing runs between ETL runs.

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
   | `/stapi/anthropic-api-key` | SecureString | Claude API key, for the checks after each step and for corrections |
   | `/stapi/alert-email` | String | email address that is told how each run ended |
   | `/stapi/docker-hub-token` | SecureString | Docker Hub personal access token with read and write access |
   | `/stapi/github-app-client-id` | String | client ID of the GitHub App, see "GitHub App" |
   | `/stapi/github-app-key` | SecureString | private key of the GitHub App, the whole content of the `.pem` file |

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

## GitHub App

Corrections that Claude writes after a failed check become pull requests of a GitHub App. The App can push branches, so rulesets
have to keep it away from `master` and from tags, which start the release of the client. Create the rulesets first.

1. On GitHub, in the settings of this repository, go to Rules, Rulesets, New ruleset, New branch ruleset:
   - Ruleset Name: `Only the maintainer`; Enforcement status: Active
   - Bypass list: Repository admin, Always allow
   - Target branches: Include all branches, and Exclude by pattern `etl-fix/*`
   - Rules: Restrict creations, Restrict updates, Restrict deletions, Block force pushes

2. Then New tag ruleset, with the name `Only the maintainer, tags`, the same status, bypass list and rules, and as target
   Include all tags.

3. In the settings of your account, go to Developer settings, GitHub Apps, New GitHub App:
   - GitHub App name: any free name, for example `STAPI ETL fixes`; Homepage URL: `https://stapi.co`
   - Webhook: deselect Active
   - Repository permissions: Contents: Read and write, Pull requests: Read and write; nothing else. Metadata: Read-only is added
     by GitHub. In particular not Workflows.
   - Where can this GitHub App be installed: Only on this account

4. On the page of the new App, copy the Client ID to the parameter `/stapi/github-app-client-id`. Under Private keys, click Generate a
   private key, copy the whole content of the downloaded file to the parameter `/stapi/github-app-key`, and delete the file.

5. In the menu of the App, click Install App, and install it for Only select repositories: `stapi`.

## Running

```bash
./run-etl.sh 2027-01 1      # one step
./run-etl.sh 2027-01        # resume the same run after its last checkpoint, all remaining steps
./run-etl.sh 2027-01 --accept CREATE_MAGAZINES  # the same, after the check of this step stopped the run, but its data is right
```

From March 2027, a run starts by itself on the first Friday of every month at 05:00 UTC (`schedule.tf`); the variable `etl_schedule`
turns this off. Runs are named after the month, which also becomes the data version. The same name in `run-etl.sh` resumes such a run,
and a run of the month that is started by hand should have it, too.

The script starts the state machine in `state-machine.tf`, which runs the task and sends an email when the run starts, and
another one when it ends. If none comes on the first Friday of a month, the schedule could not start the run. When the
task is interrupted, for example because it was killed or could not start, it is started again after 10 minutes and continues
after the last checkpoint, up to 3 times. A step that fails is also tried again, once, in case the cause was a passing one, like a source
that did not answer.

After each step, Claude checks the data against stapi.co (see "Step checks" in `etl/CLAUDE.md`), which costs money; the variable
`etl_step_check` turns this off. When it finds something that a change in the code would correct, or when a step fails for the
second time, the run stops before the checkpoint of that step, and Claude writes a correction in a second task (`fix.tf`; see
"Corrections" in `etl/CLAUDE.md`):

1. Once the correction is proven, it becomes a pull request, and an email has the link and the report. At the top, the pull request lists
   added lines that use the network, files, settings, keys or other programs. Read the whole change before you merge it: the merged
   code runs with the keys of the ETL. Do not run it on your own computer before that either, as it could read your keys there.
2. After the merge, the run goes on by itself within about 15 minutes, with the corrected step.
3. When you close the pull request without a merge, or do not merge it in 7 days, the run stops, and an email tells so. Until then the
   execution of the state machine is still running, and no other run can start.

When the second task cannot start, for example because a download failed, it is tried again up to 3 times, like the ETL itself.
Without a proven correction, the email has the reason. Push a fix and resume the run: the step runs again. One correction costs at
most about 10 USD, and all of a run about 50 USD (`etl.step-fix.*`); the variable `etl_step_fix` turns them off, and so does `etl_step_check`.

If the data is right as it is, close the pull request if there is one, wait for the email, and resume the run with `--accept` and
the name of the step: its check then stops the run only for something that was not in the report.

The checks also need the reports of the run whose data stapi.co serves. They take the data version of stapi.co as its name, so publish an
image and update stapi.co before the next run. When that run has another name, set the variable `etl_previous_run_id`.

After the last step, the state machine builds the Docker image of the API for x64 and arm64 on CodeBuild
(`docker/image/build.sh`): it takes the data from the last checkpoint, checks that every search endpoint of both images returns
something and that the legal pages are not blank, and stores the image in the bucket under `images/`. Nothing is published until
the maintainer runs:

```bash
./publish-image.sh 2027-01  # pushes the tested image to Docker Hub, tagged with the data version (yyyy-MM) and latest
```

If only the image build failed, `./run-etl.sh RUN_ID` repeats it, as there are no ETL steps left to run.

If only opening the pull request failed, this tries it again (`docker/fix/publish.sh`), or finds the one that already exists. The
correction is in the bucket under `etl-runs/RUN_ID/fixes/`. After the merge, resume the run yourself:

```bash
./publish-fix.sh 2027-01 step_28_CREATE_MAGAZINES/1
```

Logs are in the CloudWatch log groups `/stapi/etl`, `/stapi/image` and `/stapi/fix`; checkpoints and step reports in the bucket under
`etl-runs/RUN_ID/`. The exit code of the container is the one of the headless ETL (see `etl.headless` in
`application.properties`). Do not run the ETL locally with the same page cache while a task is running.
