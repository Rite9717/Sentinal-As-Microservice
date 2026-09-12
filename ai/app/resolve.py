from .advisor import advise
from .models import ALLOWED_EVENT_TYPE, ALLOWED_RUNBOOK, AdvisoryRequest


def resolve(request: AdvisoryRequest) -> dict:
    advisory = advise(request)
    service = (request.serviceName or "the allowlisted service").strip() or "the allowlisted service"
    status = (request.status or "").strip()
    event_type = (request.eventType or "").strip()
    runbook = (request.runbookKey or "").strip()

    if event_type and event_type != ALLOWED_EVENT_TYPE:
        return {
            "summary": advisory.summary,
            "agentAction": None,
            "humanInterventions": [
                f"{service} has no approved autonomous runbook for {event_type}.",
                "Inspect metrics and decide a human recovery. Do not invent a command.",
            ],
        }
    if runbook and runbook != ALLOWED_RUNBOOK:
        return {
            "summary": advisory.summary,
            "agentAction": None,
            "humanInterventions": [
                f"Ignore {runbook}. Only {ALLOWED_RUNBOOK} may run autonomously.",
                "Review the detection snapshot and keep the original target.",
            ],
        }
    if status == "WAITING_APPROVAL" or status == "OPEN":
        return {
            "summary": (
                f"{service} is unhealthy. The agent can apply the allowlisted "
                f"{ALLOWED_RUNBOOK} runbook and then wait for verification."
            ),
            "agentAction": "approve_existing_runbook",
            "humanInterventions": [
                "If AWS execution is disabled, enable it or execute the approved task from the console.",
                "If the service is still unhealthy after verification, escalate. Do not invent a new command.",
            ],
        }
    if status in {"APPROVED", "EXECUTING", "VERIFYING", "REMEDIATING"}:
        return {
            "summary": f"An allowlisted recovery for {service} is already in progress.",
            "agentAction": None,
            "humanInterventions": [
                "Wait for verification. Do not start a second runbook.",
            ],
        }
    if status in {"ESCALATED", "FAILED"}:
        return {
            "summary": f"Autonomous recovery for {service} did not finish successfully.",
            "agentAction": None,
            "humanInterventions": [
                "Review SSM output and after-metrics.",
                "Open a new allowlisted task only if the unit is still unhealthy.",
            ],
        }
    return {
        "summary": advisory.summary,
        "agentAction": None,
        "humanInterventions": [advisory.recommendation],
    }
