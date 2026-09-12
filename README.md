# Sentinal

Sentinal is a safety-first AWS monitoring and deterministic auto-remediation platform.
It registers operator-owned EC2 instances, verifies least-privilege AWS access, monitors
allowlisted systemd services, creates auditable remediation tasks, requires policy and
operator approval, executes bounded runbooks through AWS Systems Manager, and verifies
recovery.

## Services

| Service | Port | Responsibility |
| --- | ---: | --- |
| API Gateway | 8080 | JWT validation, user-context forwarding, service routing |
| Auth | 8081 | Registration, login, JWT issuance |
| Instance | 8082 | Instance ownership, onboarding, IAM/SSM and remediation policy |
| Monitoring | 8083 | Prometheus collection, health evaluation, failure dispatch |
| Incident | 8084 | First-class failure records, detection snapshots, remediation linkage |
| Remediation | 8085 | Task lifecycle, approval, SSM execution, verification, audit |
| Advisory | 8000 | Operator summaries against the approved runbook only |
| Frontend | 3000 | Operator remediation console |
| Prometheus | 9091 | Local-only service metrics and target health |

## Safety boundary

Remediation is not an unrestricted AI shell. The current execution path is deterministic:
an observed event maps to a versioned runbook, ownership and policy are checked, a user
approves the task, only an allowlisted systemd service can be restarted, AWS SSM returns a
command ID, and post-action health verification records the outcome. After an allowlisted service fails three health checks, Sentinal records metrics and
opens an incident plus a remediation task. When `SENTINAL_AI_AUTONOMY_ENABLED=true`,
an agent tries the existing `RESTART_SYSTEMD_SERVICE` runbook and writes a summary.
Anything outside that allowlist, or a blocked AWS execution, is listed as a human
intervention. Agents cannot generate commands or change targets. The deployment-wide
kill switch is off by default.

## Run locally

See [deployment/README.md](deployment/README.md) for the safe Docker Compose workflow and
the separate opt-in AWS integration workflow.

Run module tests with each module's Maven wrapper, for example:

```bash
cd remediation
./mvnw test
```

Run frontend checks with:

```bash
cd frontend
npm ci
npm test
npm run build
```

## Production hardening

Flyway migrations, optional OpenTelemetry export, Secrets Manager loading, and an
outbox/SQS/DLQ dispatch path are in the repo. Safe Compose still uses direct HTTP
dispatch, keeps schedulers and AWS execution off, and does not require a collector
or LocalStack. See [deployment/production.md](deployment/production.md).
