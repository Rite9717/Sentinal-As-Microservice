import os
from typing import Any

from .advisor import advise
from .models import ALLOWED_EVENT_TYPE, ALLOWED_RUNBOOK, AdvisoryRequest
from .sentinal_client import SentinalClient, SentinalClientError

ALLOWED_ACTIONS = frozenset({
    "inspect_task",
    "inspect_incident",
    "advise",
    "approve_existing_runbook",
    "reject_existing_runbook",
    "cancel_existing_runbook",
})
MUTATING_ACTIONS = frozenset({
    "approve_existing_runbook",
    "reject_existing_runbook",
    "cancel_existing_runbook",
})
COMMAND_FIELDS = ("command", "commands", "shell", "script")
TARGET_FIELDS = ("runbookKey", "serviceName", "instanceId")


def actions_enabled() -> bool:
    return os.getenv("SENTINAL_AI_AGENT_ACTIONS_ENABLED", "false").lower() == "true"


def choose_action(task: dict[str, Any]) -> str:
    status = str(task.get("status") or "")
    if status == "WAITING_APPROVAL":
        return "approve_existing_runbook"
    if status in {"APPROVED", "EXECUTING", "VERIFYING", "REMEDIATING"}:
        return "inspect_task"
    if status in {"ESCALATED", "FAILED"}:
        return "inspect_task"
    return "advise"


def perform(action: str, payload: dict[str, Any], token: str | None, client: SentinalClient | None = None) -> dict[str, Any]:
    if action not in ALLOWED_ACTIONS:
        return _refused(action, "Action is not in the allowlist.")
    if any(payload.get(field) for field in COMMAND_FIELDS):
        return _refused(action, "Agents cannot supply commands or change the instance, service, or runbook.")
    if action in MUTATING_ACTIONS and any(payload.get(field) for field in TARGET_FIELDS):
        return _refused(action, "Agents cannot supply commands or change the instance, service, or runbook.")
    if action in MUTATING_ACTIONS and not actions_enabled():
        return _refused(action, "Agent actions are disabled. Set SENTINAL_AI_AGENT_ACTIONS_ENABLED=true.")

    client = client or SentinalClient()
    if action == "advise":
        advisory = advise(AdvisoryRequest.model_validate(payload))
        return _ok("advise", {"advisory": advisory.model_dump()})

    if action == "inspect_incident":
        incident_id = payload.get("incidentId")
        if incident_id is None:
            return _refused(action, "incidentId is required.")
        return _ok(action, {"incident": client.get_incident(token, incident_id)})

    task_id = payload.get("taskId")
    if task_id is None:
        return _refused(action, "taskId is required.")

    try:
        task = client.get_task(token, task_id)
    except SentinalClientError as exception:
        return _refused(action, str(exception))

    if action == "inspect_task":
        return _ok(action, {"task": task})

    refusal = _guard_task(task)
    if refusal:
        return _refused(action, refusal)

    try:
        if action == "approve_existing_runbook":
            if task.get("status") != "WAITING_APPROVAL":
                return _refused(action, "Only WAITING_APPROVAL tasks can be approved.")
            result = client.approve_task(token, task_id, "Agent approved the existing allowlisted runbook.")
        elif action == "reject_existing_runbook":
            result = client.reject_task(token, task_id, payload.get("message") or "Agent rejected the existing runbook.")
        else:
            result = client.cancel_task(token, task_id, payload.get("message") or "Agent cancelled the existing runbook.")
    except SentinalClientError as exception:
        return _refused(action, str(exception))
    return _ok(action, {"task": result})


def run(payload: dict[str, Any], token: str | None, client: SentinalClient | None = None) -> dict[str, Any]:
    if any(payload.get(field) for field in COMMAND_FIELDS) or any(payload.get(field) for field in TARGET_FIELDS):
        return _refused("run", "Agents cannot supply commands or change the instance, service, or runbook.")
    client = client or SentinalClient()
    task_id = payload.get("taskId")
    if task_id is None:
        return _refused("run", "taskId is required.")
    try:
        task = client.get_task(token, task_id)
    except SentinalClientError as exception:
        return _refused("run", str(exception))
    chosen = choose_action(task)
    result = perform(chosen, {"taskId": task_id}, token, client=client)
    result["chosenAction"] = chosen
    return result


def _guard_task(task: dict[str, Any]) -> str | None:
    if task.get("runbookKey") != ALLOWED_RUNBOOK:
        return f"Only {ALLOWED_RUNBOOK} may be performed."
    if task.get("eventType") != ALLOWED_EVENT_TYPE:
        return f"Only {ALLOWED_EVENT_TYPE} events have an approved action."
    return None


def _ok(action: str, data: dict[str, Any]) -> dict[str, Any]:
    return {
        "performed": True,
        "action": action,
        "canInventCommands": False,
        "canChangeTarget": False,
        **data,
    }


def _refused(action: str, reason: str) -> dict[str, Any]:
    return {
        "performed": False,
        "action": action,
        "reason": reason,
        "canInventCommands": False,
        "canChangeTarget": False,
    }
