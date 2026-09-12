from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_health_is_public():
    response = client.get("/api/ai/health")
    assert response.status_code == 200
    assert response.json()["mode"] == "allowlisted-agent"
    assert "approve_existing_runbook" in response.json()["allowedActions"]


def test_advisory_endpoint_never_grants_execution():
    response = client.post("/api/ai/advisory", json={
        "eventType": "SERVICE_UNHEALTHY",
        "serviceName": "nginx",
        "status": "WAITING_APPROVAL",
        "runbookKey": "RESTART_SYSTEMD_SERVICE",
    })

    assert response.status_code == 200
    body = response.json()
    assert body["canApprove"] is False
    assert body["canExecute"] is False
    assert body["canChangeTarget"] is False
    assert body["advisory"] is True
