# Remediation Service

The remediation service owns recovery-task lifecycle, approval, AWS Systems Manager
execution, verification, and audit persistence. Execution is disabled unless
`REMEDIATION_EXECUTION_ENABLED=true`.

## Required environment

```bash
export REMEDIATION_DB_PASSWORD='your-mysql-password'
export INTERNAL_API_TOKEN='the-same-service-token-used-by-trusted-services'
export JWT_SECRET='shared-hs256-secret-at-least-32-characters'
```

Optional overrides include `REMEDIATION_PORT`, `REMEDIATION_DB_URL`,
`REMEDIATION_DB_USERNAME`, `INSTANCE_SERVICE_URL`, and `MONITORING_SERVICE_URL`.

## Safety defaults

- Deployment kill switch: `REMEDIATION_EXECUTION_ENABLED=false`
- Verification scheduler: `REMEDIATION_VERIFICATION_SCHEDULER_ENABLED=false`
- One runbook: `SERVICE_UNHEALTHY` → `RESTART_SYSTEMD_SERVICE`
- Risk `MEDIUM`, approval required
- One active task per instance and runbook
- Maximum execution attempts: 1
- SSM command and verification timeouts: 5 minutes
- Success requires three consecutive healthy checks after the stabilization window
- Dispatch failure escalates; it does not remain stuck in `FAILED`

## Run

```bash
./mvnw spring-boot:run
```

## Create an internal task

The planner selects the runbook. Clients must not send `runbookKey` or `risk`.

```bash
curl -i -X POST http://localhost:8085/api/remediations/internal/tasks \
  -H "Content-Type: application/json" \
  -H "X-Internal-Token: $INTERNAL_API_TOKEN" \
  -d '{
    "eventKey": "instance-1:nginx:SERVICE_UNHEALTHY:20260812T1030",
    "instanceId": 1,
    "incidentId": 24,
    "serviceName": "nginx",
    "eventType": "SERVICE_UNHEALTHY",
    "triggerReason": "nginx failed three consecutive health checks",
    "detectedAt": "2026-08-12T10:30:00",
    "beforeEvidence": "cpu=81.0 memory=72.0 disk=41.0 service=nginx status=UNHEALTHY"
  }'
```

Duplicate `eventKey` values return `409 Conflict`. A second active task for the same
instance and runbook returns `422 Unprocessable Entity`.

## Operator decisions

```bash
curl -i -X POST http://localhost:8085/api/remediations/tasks/1/approve \
  -H "Authorization: Bearer $JWT" \
  -H "Content-Type: application/json" \
  -d '{"message":"Reviewed Prometheus evidence"}'

curl -i -X POST http://localhost:8085/api/remediations/tasks/1/reject \
  -H "Authorization: Bearer $JWT" \
  -H "Content-Type: application/json" \
  -d '{"message":"Maintenance window is closed"}'
```

Approve records the operator and, when execution is enabled, dispatches the fixed
systemd restart through AWS SSM. Reject ends a waiting task as `CANCELLED`.

## Lookup

```bash
curl -i http://localhost:8085/api/remediations/internal/tasks/by-event-key \
  -H "X-Internal-Token: $INTERNAL_API_TOKEN" \
  -G --data-urlencode 'eventKey=instance-1:nginx:SERVICE_UNHEALTHY:20260812T1030'
```

Invalid lifecycle jumps return `409 Conflict`.
