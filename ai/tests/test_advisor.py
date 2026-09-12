from app.advisor import advise
from app.models import ALLOWED_RUNBOOK, AdvisoryRequest


def test_waiting_approval_recommends_existing_runbook_only():
    advisory = advise(AdvisoryRequest(
        eventType="SERVICE_UNHEALTHY",
        serviceName="nginx",
        status="WAITING_APPROVAL",
        runbookKey=ALLOWED_RUNBOOK,
        triggerReason="nginx failed 3 consecutive Prometheus health checks",
        beforeEvidence="cpu=81.0 service=nginx status=UNHEALTHY",
        incidentId=11,
    ))

    assert advisory.advisory is True
    assert advisory.canApprove is False
    assert advisory.canExecute is False
    assert advisory.canChangeTarget is False
    assert advisory.runbookKey == ALLOWED_RUNBOOK
    assert advisory.source == "deterministic"
    assert "RESTART_SYSTEMD_SERVICE" in advisory.recommendation
    assert "systemctl" not in advisory.recommendation
    assert all("cannot approve" in caution.lower() or "cannot change" in caution.lower()
               or "no generated commands" in caution.lower()
               or "operator remains" in caution.lower()
               for caution in advisory.cautions)


def test_unknown_event_does_not_invent_a_runbook():
    advisory = advise(AdvisoryRequest(eventType="CPU_HIGH", serviceName="nginx"))

    assert advisory.runbookKey is None
    assert "Do not invent" in advisory.recommendation
    assert advisory.canExecute is False


def test_unapproved_runbook_is_ignored():
    advisory = advise(AdvisoryRequest(
        eventType="SERVICE_UNHEALTHY",
        serviceName="nginx",
        runbookKey="REBOOT_EC2",
    ))

    assert advisory.runbookKey == ALLOWED_RUNBOOK
    assert "REBOOT_EC2" in advisory.recommendation
    assert "Ignore" in advisory.recommendation


def test_in_progress_status_warns_against_a_second_runbook():
    advisory = advise(AdvisoryRequest(
        eventType="SERVICE_UNHEALTHY",
        serviceName="sshd",
        status="VERIFYING",
        runbookKey=ALLOWED_RUNBOOK,
    ))

    assert "Do not start a second runbook" in advisory.recommendation
