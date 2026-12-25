# Read by run-etl.sh and publish-image.sh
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
