# Production hardening

Sentinal's operator loop stays deterministic. These controls make that loop operable
in AWS without relaxing approval, allowlists, or the execution kill switch.

## Database migrations

Each MySQL service applies Flyway on startup and then validates the Hibernate mapping
(`JPA_DDL_AUTO=validate`). Do not re-enable `update`. Existing local volumes are
baselined (`baseline-on-migrate=true`) so `V1` can use `CREATE TABLE IF NOT EXISTS`.

## Secrets Manager

Do not bake JWT, database, or internal tokens into images.

1. Store one JSON secret, default id `sentinal/runtime`, with keys that match the
   process environment (`JWT_SECRET`, `INTERNAL_API_TOKEN`, `*_DB_PASSWORD`).
2. Prefer ECS/EKS secret injection so the process only sees environment variables.
3. Optional in-process load: set `AWS_SECRETS_ENABLED=true` and
   `AWS_SECRETS_SECRET_ID=sentinal/runtime`. The service copies JSON keys onto the
   Spring environment before the datasource starts.

## Tracing

Set `OTEL_TRACES_ENABLED=true` and
`OTEL_EXPORTER_OTLP_ENDPOINT=http://otel-collector:4318/v1/traces`.
Use `compose.observability.yaml` locally. Correlation IDs remain on HTTP logs and
should be forwarded as `X-Correlation-ID`.

## Dispatch queue

Safe default is still HTTP: `SENTINAL_DISPATCH_MODE=http`.

To use the durable path:

```bash
docker compose -f compose.yaml -f compose.localstack.yaml up --build --wait
```

That starts LocalStack SQS with a dispatch queue and DLQ (`maxReceiveCount=5`).
Monitoring writes `dispatch_outbox`, publishes to SQS, and marks exhausted rows
`DEAD`. Remediation long-polls the queue, creates the deterministic task, then
links the incident. Failed receives land on the DLQ. Approval and AWS execution
are unchanged.

## SSM / LocalStack

`sentinal.aws.ssm-endpoint` / `AWS_SSM_ENDPOINT` points the SSM client at LocalStack
or a VPC endpoint. Production should keep using AWS SSM with the existing
assume-role path. CloudTrail correlation uses the stored `aws_execution_id`
(SSM command id).

## Immutable audit

`remediation_step` is append-only. MySQL triggers reject `UPDATE` and `DELETE`.
Operators see the same audit timeline in the recovery console.

## Per-owner concurrency

`REMEDIATION_MAX_ACTIVE_PER_OWNER` defaults to `0` (disabled). Set a positive
integer in multi-tenant production to cap concurrent active tasks per owner.
The one-active-task-per-instance-and-runbook rule still applies.

## Hosting sketch

Publish immutable images to ECR. Run each Java service as an ECS task or
Kubernetes deployment with:

- IAM task roles instead of mounted AWS keys
- Secrets Manager injection for runtime secrets
- private subnets for MySQL, SQS, and management ports
- public ingress only on the API gateway and frontend
- the remediation kill switch off until a change window

See [task-definition.example.json](aws/task-definition.example.json).
