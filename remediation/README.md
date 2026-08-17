# Remediation Service

The remediation service owns recovery-task lifecycle and audit persistence. This milestone does not execute AWS actions.

## Required environment

```bash
export REMEDIATION_DB_PASSWORD='your-mysql-password'
export INTERNAL_API_TOKEN='the-same-service-token-used-by-trusted-services'
```

Optional overrides are `REMEDIATION_PORT`, `REMEDIATION_DB_URL`, and `REMEDIATION_DB_USERNAME`.

## Run

```bash
../incident/mvnw spring-boot:run
```

## Create an internal task

```bash
curl -i -X POST http://localhost:8085/api/remediations/internal/tasks \
  -H "Content-Type: application/json" \
  -H "X-Internal-Token: $INTERNAL_API_TOKEN" \
  -d '{
    "eventKey": "instance-1:nginx:SERVICE_UNHEALTHY:20260812T1030",
    "instanceId": 1,
    "incidentId": 24,
    "ownerUserId": 7,
    "serviceName": "nginx",
    "eventType": "SERVICE_UNHEALTHY",
    "runbookKey": "RESTART_SYSTEMD_SERVICE",
    "risk": "MEDIUM",
    "triggerReason": "nginx failed three consecutive health checks"
  }'
```

## Advance a task

```bash
curl -i -X POST http://localhost:8085/api/remediations/internal/tasks/1/transition \
  -H "Content-Type: application/json" \
  -H "X-Internal-Token: $INTERNAL_API_TOKEN" \
  -d '{
    "targetStatus": "PLANNED",
    "message": "Approved runbook selected",
    "actorType": "SYSTEM",
    "actorId": "deterministic-planner"
  }'
```

Invalid lifecycle jumps return `409 Conflict`, and duplicate `eventKey` values are rejected.
