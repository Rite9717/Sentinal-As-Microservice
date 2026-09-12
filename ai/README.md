# Sentinal Advisory

This service writes operator-facing summaries and can perform only allowlisted
actions through the existing operator APIs. It cannot invent commands, change
targets, or bypass the remediation kill switch.

The default engine is deterministic and only knows one approved runbook:
`RESTART_SYSTEMD_SERVICE` for `SERVICE_UNHEALTHY`. An optional LLM may rewrite
the summary prose when `SENTINAL_AI_LLM_ENABLED=true` and `OPENAI_API_KEY` are
set. Recommendation fields are still produced by the deterministic engine.

## Run locally

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements-dev.txt
uvicorn app.main:app --port 8000
```

```bash
curl -s http://localhost:8000/api/ai/advisory \
  -H "Content-Type: application/json" \
  -d '{
    "eventType": "SERVICE_UNHEALTHY",
    "serviceName": "nginx",
    "status": "WAITING_APPROVAL",
    "runbookKey": "RESTART_SYSTEMD_SERVICE"
  }'
```

## Allowlisted agent

Set `SENTINAL_AI_AGENT_ACTIONS_ENABLED=true` and `SENTINAL_API_BASE_URL` to the
API gateway. The operator JWT is forwarded. Allowed actions:

- `inspect_task`, `inspect_incident`, `advise`
- `approve_existing_runbook`, `reject_existing_runbook`, `cancel_existing_runbook`

`POST /api/ai/agent/resolve` is the detection-time planner: it says whether the
agent may apply `RESTART_SYSTEMD_SERVICE` and which actions still need a human.

`POST /api/ai/agent/run` inspects the task and performs the one allowed action.
Approval still executes only the existing `RESTART_SYSTEMD_SERVICE` runbook, and
only if AWS execution is separately enabled.

```bash
curl -s http://localhost:8000/api/ai/agent/run \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"taskId": 42}'
```

The API gateway already requires a JWT for `/api/ai/**`. Do not publish this
service to the public internet.
