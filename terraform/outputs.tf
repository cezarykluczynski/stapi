# Read by run-etl.sh, publish-image.sh and publish-fix.sh
output "region" {
  value = var.region
}

output "cluster" {
  value = aws_ecs_cluster.main.name
}

output "state_machine" {
  value = aws_sfn_state_machine.etl.arn
}

output "image_publish" {
  value = aws_codebuild_project.image_publish.name
}

output "fix_publish" {
  value = aws_codebuild_project.fix_publish.name
}
