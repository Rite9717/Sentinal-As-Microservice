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
| Remediation | 8085 | Task lifecycle, approval, SSM execution, verification, audit |
| Frontend | 3000 | Operator remediation console |
| Prometheus | 9091 | Local-only service metrics and target health |

The `incident` directory is reserved for the future incident service and is not runnable
yet.

## Safety boundary

Remediation is not an unrestricted AI shell. The current execution path is deterministic:
an observed event maps to a versioned runbook, ownership and policy are checked, a user
approves the task, only an allowlisted systemd service can be restarted, AWS SSM returns a
command ID, and post-action health verification records the outcome. The deployment-wide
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

## Production roadmap

The next production milestone is resilience and distributed tracing: OpenTelemetry trace
export, bounded retry/circuit-breaker policy, and operator-visible dependency health.
Database migrations, managed secrets, immutable
ECR images, IAM task roles, and managed runtime infrastructure must follow before real
production use.
