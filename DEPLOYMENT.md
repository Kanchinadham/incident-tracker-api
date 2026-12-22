# Deployment and CI/CD

This project is a portfolio prototype. The configuration is designed for local Docker, an existing Kubernetes cluster, and AWS ECS Fargate. No cloud infrastructure is provisioned by default. The incident store is in-memory. Keep a single replica; restarts and rolling updates lose incident data. Introduce durable shared persistence before scaling or using real incident records.

## Docker

```sh
docker build -t incident-tracker-api:local .
docker run --rm -p 127.0.0.1:8080:8080 incident-tracker-api:local
```

In another terminal, run `APP_URL=http://127.0.0.1:8080 python3 smoke_test.py` against a fresh container. For the incident API the test creates a disposable sample incident.

## Kubernetes

CI packages a Docker image archive after tests pass on main. Download and decompress the container-image artifact from the Actions run, then use `docker load -i container-image.tar` and import the image into your development cluster or push it to a registry. Alternatively, enable optional GHCR publishing (see below). Ensure the package is public or configure a registry pull secret in your cluster. For reproducible releases replace the manifest's main tag with the SHA tag published by CI. Use a development namespace in an already configured cluster.

```sh
kubectl apply -f k8s.yaml
kubectl rollout status deployment/incident-tracker-api
kubectl port-forward service/incident-tracker-api 8080:8080
```

The ClusterIP service is internal. Do not expose these unauthenticated prototypes to the public Internet. Clean up with `kubectl delete -f k8s.yaml`.

## GitHub Actions

- Pull requests and main pushes build the Docker image and run HTTP smoke tests.
- Successful main runs upload a gzip-compressed Docker image archive as a GitHub Actions artifact (7-day retention). To enable GHCR main and SHA-tagged publishing, ensure the repository has permission to publish packages, then set the repository Actions variable `PUBLISH_GHCR` to `true`. The first registry push was denied; it remains opt-in until package access is resolved.
- AWS deploy only runs when a maintainer manually dispatches the workflow on main with **deploy_aws** enabled. Configure the GitHub environment named **aws** with deployment reviewers if available.

## AWS ECS Fargate (manual, may incur AWS charges)

Prerequisites: an AWS account, existing private subnets with ECR and CloudWatch Logs connectivity (NAT or VPC endpoints as appropriate), an existing restrictive security group and ECR repository, and IAM roles. The task execution role needs ECR pull and CloudWatch Logs permissions. Create a GitHub OIDC deploy role with trust restricted to this repository's aws environment, and least-privilege ECR push, CloudFormation/ECS/Logs stack management, and narrowly scoped iam:PassRole to the task execution role. Configure the environment variables below in GitHub's **aws** environment (not source code):

| Variable | Meaning |
| --- | --- |
| AWS_REGION | Deployment region |
| AWS_DEPLOY_ROLE_ARN | GitHub OIDC IAM role |
| AWS_ECR_REPOSITORY | Existing ECR repository name |
| AWS_ECS_EXECUTION_ROLE_ARN | Existing ECS task execution role ARN |
| AWS_SUBNET_IDS | Comma-separated private subnet IDs |
| AWS_SECURITY_GROUP_ID | Existing security group ID |

The CloudFormation template creates a cluster, log group, task definition and private single-replica service. No inbound rules, public IP, ALB or IAM role are created. Reach it only from trusted VPC clients. The ECS deployment circuit breaker handles failed task launches; it does not replace application monitoring.

Review costs and the stack change set before dispatching. To tear down resources created by the template, an authorized operator can run:

```sh
aws cloudformation delete-stack --stack-name incident-tracker-api-demo
aws cloudformation wait stack-delete-complete --stack-name incident-tracker-api-demo
```

ECR images, any existing NAT, subnets and IAM roles are outside the stack; manage their costs separately.

## Verification status

Source application smoke tests were executed locally. The initial GitHub Actions Docker build and smoke-test job passed. Registry pushes were denied, so GHCR publishing is optional. Kubernetes rollout and AWS deployment have not been executed.
