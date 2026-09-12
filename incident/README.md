# Incident Service

The incident service stores first-class failure records created when monitoring
proves an allowlisted systemd service is unhealthy. It does not execute AWS commands.

## Required environment

```bash
export INCIDENT_DB_PASSWORD='your-mysql-password'
export INTERNAL_API_TOKEN='the-same-service-token-used-by-trusted-services'
export JWT_SECRET='shared-hs256-secret-at-least-32-characters'
```

## Create an internal incident

```bash
curl -i -X POST http://localhost:8084/api/incidents/internal \
  -H "Content-Type: application/json" \
  -H "X-Internal-Token: $INTERNAL_API_TOKEN" \
  -d '{
    "eventKey": "service-health:1:nginx:abc",
    "instanceId": 1,
    "ownerUserId": 7,
    "serviceName": "nginx",
    "eventType": "SERVICE_UNHEALTHY",
    "triggerReason": "nginx failed 3 consecutive Prometheus health checks",
    "detectedAt": "2026-08-12T10:30:00",
    "evidenceSnapshot": "cpu=81.0 memory=72.0 disk=41.0 service=nginx status=UNHEALTHY"
  }'
```

Duplicate `eventKey` values return the existing incident with `200 OK`.
