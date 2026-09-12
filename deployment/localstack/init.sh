#!/bin/sh
set -eu
awslocal sqs create-queue --queue-name sentinal-remediation-dispatch-dlq
awslocal sqs create-queue --queue-name sentinal-remediation-dispatch \
  --attributes '{"RedrivePolicy":"{\"deadLetterTargetArn\":\"arn:aws:sqs:us-east-1:000000000000:sentinal-remediation-dispatch-dlq\",\"maxReceiveCount\":\"5\"}"}'
awslocal secretsmanager create-secret --name sentinal/runtime \
  --secret-string '{"JWT_SECRET":"localstack-jwt-secret-that-is-at-least-32-chars","INTERNAL_API_TOKEN":"localstack-internal-token"}'
echo "LocalStack Sentinal queues and secret are ready"
