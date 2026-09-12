from app.models import AdvisoryRequest
from app.resolve import resolve


def test_unhealthy_waiting_task_is_autonomous():
    plan = resolve(AdvisoryRequest(
        eventType="SERVICE_UNHEALTHY",
        serviceName="nginx",
        status="WAITING_APPROVAL",
        runbookKey="RESTART_SYSTEMD_SERVICE",
    ))
    assert plan["agentAction"] == "approve_existing_runbook"
    assert any("AWS execution" in item for item in plan["humanInterventions"])


def test_unknown_event_requires_human():
    plan = resolve(AdvisoryRequest(eventType="CPU_HIGH", serviceName="nginx", status="OPEN"))
    assert plan["agentAction"] is None
    assert any("no approved autonomous runbook" in item for item in plan["humanInterventions"])
