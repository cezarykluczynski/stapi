# Read by run-etl.sh
output "region" {
  value = var.region
}

output "cluster" {
  value = aws_ecs_cluster.main.name
}

output "task_definition" {
  value = aws_ecs_task_definition.etl.family
}

output "network_configuration" {
  value = jsonencode({
    awsvpcConfiguration = {
      subnets        = aws_subnet.public[*].id
      securityGroups = [aws_security_group.etl.id]
      assignPublicIp = "ENABLED"
    }
  })
}
