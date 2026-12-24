# ETL on AWS

Runs all ETL steps in one private Fargate task. The task starts from a public PostgreSQL image, clones and builds this
repository (`docker/etl/run.sh`), and keeps checkpoints, step reports and cached wiki pages in S3. Nothing runs between ETL
runs.

This repository is public. The name of the bucket, the AWS profile, the account ID and plan output stay out of it;
`backend.hcl` and `terraform.tfvars` are git-ignored. Terraform is applied only by the maintainer, from their own computer.

## Setup

Needs Terraform 1.11 or newer, the AWS CLI, an existing S3 bucket, and an AWS profile that may manage VPC, ECS, IAM roles,
CloudWatch Logs and SSM parameters. The Terraform state is kept in the bucket under `terraform/`.

1. Copy `backend.hcl.example` to `backend.hcl` and `terraform.tfvars.example` to `terraform.tfvars`, and fill them in.
2. Set `AWS_PROFILE` to the profile, then store the genderize.io key, which Terraform does not know:

   ```bash
   MSYS_NO_PATHCONV=1 aws ssm put-parameter --region eu-central-1 --type SecureString --name /stapi/genderize-api-key --value KEY
   ```

3. Create the resources:

   ```bash
   terraform init -backend-config=backend.hcl
   terraform apply
   ```

## Running

```bash
./run-etl.sh test-1 1      # one step
./run-etl.sh test-1        # resume the same run after its last checkpoint, all remaining steps
```

Logs are in the CloudWatch log group `/stapi/etl`; checkpoints and step reports in the bucket under `etl-runs/RUN_ID/`. The
exit code of the container is the one of the headless ETL (see `etl.headless` in `application.properties`). Do not run the ETL
locally with the same page cache while a task is running.
