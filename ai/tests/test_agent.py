from app.agent import choose_action, perform, run
from app.models import ALLOWED_RUNBOOK


class FakeClient:
    def __init__(self, task):
        self.task = task
        self.approved = False
        self.rejected = False

    def get_task(self, token, task_id):
        assert token == "operator-token"
        assert task_id == 42
        return self.task

    def approve_task(self, token, task_id, message):
        self.approved = True
        return {**self.task, "status": "EXECUTING"}

    def reject_task(self, token, task_id, message):
        self.rejected = True
        return {**self.task, "status": "CANCELLED"}

    def cancel_task(self, token, task_id, message):
        return {**self.task, "status": "CANCELLED"}


ALLOWED_TASK = {
    "id": 42,
    "status": "WAITING_APPROVAL",
    "runbookKey": ALLOWED_RUNBOOK,
    "eventType": "SERVICE_UNHEALTHY",
    "serviceName": "nginx",
}


def test_unknown_action_is_refused():
    result = perform("reboot_ec2", {"taskId": 42}, "operator-token", client=FakeClient(ALLOWED_TASK))
    assert result["performed"] is False
    assert "allowlist" in result["reason"]


def test_command_payload_is_refused():
    result = perform(
        "approve_existing_runbook",
        {"taskId": 42, "command": "systemctl restart sshd"},
        "operator-token",
        client=FakeClient(ALLOWED_TASK),
    )
    assert result["performed"] is False
    assert "cannot supply commands" in result["reason"]


def test_unapproved_runbook_is_refused(monkeypatch):
    monkeypatch.setenv("SENTINAL_AI_AGENT_ACTIONS_ENABLED", "true")
    task = {**ALLOWED_TASK, "runbookKey": "REBOOT_EC2"}
    result = perform("approve_existing_runbook", {"taskId": 42}, "operator-token", client=FakeClient(task))
    assert result["performed"] is False
    assert result["canInventCommands"] is False
    assert ALLOWED_RUNBOOK in result["reason"]


def test_approve_uses_existing_runbook_only(monkeypatch):
    monkeypatch.setenv("SENTINAL_AI_AGENT_ACTIONS_ENABLED", "true")
    client = FakeClient(ALLOWED_TASK)
    result = perform("approve_existing_runbook", {"taskId": 42}, "operator-token", client=client)
    assert result["performed"] is True
    assert client.approved is True
    assert result["task"]["status"] == "EXECUTING"


def test_actions_stay_disabled_by_default():
    result = perform("approve_existing_runbook", {"taskId": 42}, "operator-token", client=FakeClient(ALLOWED_TASK))
    assert result["performed"] is False
    assert "disabled" in result["reason"]


def test_run_chooses_approve_for_waiting_task(monkeypatch):
    monkeypatch.setenv("SENTINAL_AI_AGENT_ACTIONS_ENABLED", "true")
    client = FakeClient(ALLOWED_TASK)
    result = run({"taskId": 42}, "operator-token", client=client)
    assert result["chosenAction"] == "approve_existing_runbook"
    assert result["performed"] is True


def test_choose_action_does_not_start_a_second_runbook():
    assert choose_action({"status": "VERIFYING"}) == "inspect_task"
