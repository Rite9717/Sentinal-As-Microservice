from fastapi.testclient import TestClient

from app.diagnose import diagnose
from app.main import app
from app.models import DiagnosticMetrics, DiagnosticRequest

client = TestClient(app)


def test_diagnose_identifies_config_error_from_logs():
    report = diagnose(DiagnosticRequest(
        taskId=10,
        instanceId=1,
        serviceName="nginx",
        status="ESCALATED",
        failureReason="Service did not become healthy before verification deadline",
        serviceLogs=(
            "nginx[412]: nginx: [emerg] unexpected end of file, expecting \";\" in /etc/nginx/nginx.conf:42\n"
            "nginx[412]: nginx: configuration file /etc/nginx/nginx.conf test failed"
        ),
        reverseDependencies=["api-gateway.service", "frontend-proxy.service"],
        forwardDependencies=["network.target"],
        metrics=DiagnosticMetrics(serviceStatus="UNHEALTHY", cpuUsage=18.0, memoryUsage=44.0, diskUsage=30.0),
    ))

    assert report.advisory is True
    assert report.canExecute is False
    assert "configuration" in report.probableRootCause.lower()
    assert report.dependencyImpact.cascadingRiskLevel == "CATASTROPHIC"
    assert "api-gateway.service" in report.dependencyImpact.downstreamDependents
    assert any(action.suggestedCommand == "nginx -t" and action.safeToRunDirectly for action in report.recommendedActions)
    reload_action = next(a for a in report.recommendedActions if a.suggestedCommand and "reload" in a.suggestedCommand)
    assert reload_action.safeToRunDirectly is False
    assert reload_action.riskLevel == "CATASTROPHIC"
    assert "api-gateway.service" in reload_action.cascadingRiskWarning


def test_diagnose_identifies_oom_kill_and_guards_restart_risk():
    report = diagnose(DiagnosticRequest(
        taskId=11,
        instanceId=2,
        serviceName="postgresql",
        status="ESCALATED",
        reverseDependencies=["auth-service.service"],
        metrics=DiagnosticMetrics(
            serviceStatus="UNHEALTHY",
            cpuUsage=72.0,
            memoryUsage=96.5,
            diskUsage=40.0,
            oomKills15m=3.0,
        ),
        dmesgOomOutput="[1234.56] Out of memory: Killed process 8921 (postgres) total-vm:4192000kB",
    ))

    assert "oom" in report.probableRootCause.lower() or "memory" in report.probableRootCause.lower()
    assert report.dependencyImpact.cascadingRiskLevel == "CATASTROPHIC"
    assert any("OOM" in finding.signal or "memory" in finding.signal.lower() for finding in report.keyFindings)
    assert all(action.requiresHumanConfirmation is True for action in report.recommendedActions)


def test_diagnose_http_endpoint_returns_structured_report():
    response = client.post("/api/ai/agent/diagnose", json={
        "taskId": 42,
        "serviceName": "redis",
        "status": "ESCALATED",
        "failureReason": "No space left on device",
        "metrics": {"diskUsage": 98.4},
        "reverseDependencies": ["session-worker.service"],
    })

    assert response.status_code == 200
    body = response.json()
    assert body["canExecute"] is False
    assert "disk" in body["probableRootCause"].lower()
    assert body["dependencyImpact"]["cascadingRiskLevel"] == "CATASTROPHIC"
    assert len(body["recommendedActions"]) >= 1
