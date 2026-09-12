# Local Deployment

The base Compose stack is intentionally safe by default. It starts the UI, gateway,
databases, and APIs, but does not mount host AWS credentials, run monitoring polls, or
dispatch remediation commands.

## Start the safe stack

```bash
cp .env.example .env
# Replace every placeholder in .env with a local-only secret.
docker compose up --build --wait
```

Open the operator console at `http://localhost:3000`. The API gateway is available at
`http://localhost:8080`. Prometheus is bound to the local machine only at
`http://127.0.0.1:9091`.

```bash
curl http://localhost:3000/health
docker compose exec api-gateway wget -qO- http://127.0.0.1:9090/actuator/health/readiness
curl http://127.0.0.1:9091/-/healthy
docker compose ps
```

Prometheus scrapes each service's dedicated management port over the private backend
network. Management ports are not published to the host. Application logs use structured
JSON in Compose and include `correlationId`, request method, path, status, and duration.
Send `X-Correlation-ID` on a request to preserve an upstream trace identifier; otherwise
Sentinal generates one and returns it in the response.

Stop the stack without deleting database data:

```bash
docker compose down
```

## Intentional AWS integration

AWS access is opt-in and must never be enabled just to test container startup. The
override mounts the selected local AWS profile read-only. Execution and schedulers still
remain disabled unless each flag is explicitly set to `true`.

```bash
AWS_PROFILE=sentinal-dev \
REMEDIATION_EXECUTION_ENABLED=true \
REMEDIATION_VERIFICATION_SCHEDULER_ENABLED=true \
MONITORING_SCHEDULER_ENABLED=true \
docker compose -f compose.yaml -f compose.aws.yaml up --build --wait
```

Before enabling execution, use a least-privilege development role, verify the target
instance remediation policy, and restrict allowed systemd services. For AWS production,
do not mount credential files; assign IAM task roles to the workload.

## Security model

- Each service has its own MySQL schema and database user.
- Java and frontend containers run as non-root users.
- Only the gateway (`8080`) and frontend (`3000`) publish host ports.
- Internal APIs require `INTERNAL_API_TOKEN`; user APIs require the shared JWT secret.
- Remediation dispatch has a deployment kill switch in addition to task approval and
  per-instance policy checks.
- Health probes and graceful shutdown are enabled for every runnable service.
- Prometheus metrics are scraped over private management ports, not public API ports.
- Correlation IDs propagate from the gateway through synchronous service calls.
- Monitoring and remediation expose low-cardinality lifecycle counters.
- Container logs are size-bounded to prevent disk exhaustion.

## Hardening overlays

```bash
docker compose -f compose.yaml -f compose.observability.yaml up --build --wait
docker compose -f compose.yaml -f compose.localstack.yaml up --build --wait
```

See [production.md](production.md) for Flyway, Secrets Manager, SQS/outbox/DLQ,
immutable audit, and the ECS hosting sketch.

## Current limits

This is a hardened local deployment baseline. Production still needs immutable ECR
images, IAM task roles, multi-AZ databases, backups, and alerting dashboards.

The advisory service is available in-stack at `http://ai-service:8000` and only through
the gateway at `/api/ai/**`. It can summarize and recommend the existing
`RESTART_SYSTEMD_SERVICE` runbook. It cannot approve work, execute AWS commands, or
change targets. Incident records are created by monitoring before a remediation task is
opened; they do not execute AWS commands.
