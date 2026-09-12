from .models import ALLOWED_EVENT_TYPE, ALLOWED_RUNBOOK, AdvisoryRequest, AdvisoryResponse

CAUTIONS = [
    "This advisory cannot approve, reject, cancel, or execute a task.",
    "This advisory cannot change the instance, service, or runbook target.",
    "Only the existing approved runbook may be used. No generated commands are valid.",
    "The operator remains the only decision maker.",
]


def advise(request: AdvisoryRequest) -> AdvisoryResponse:
    service = (request.serviceName or "the allowlisted service").strip() or "the allowlisted service"
    event_type = (request.eventType or "").strip()
    runbook_key = (request.runbookKey or "").strip()
    status = (request.status or "").strip()
    rationale = _rationale(request, service)

    if event_type and event_type != ALLOWED_EVENT_TYPE:
        return _response(
            summary=_summarize(request, service, "unapproved event"),
            recommendation=(
                f"{service} reported {event_type}, which has no approved runbook. "
                "Escalate for a human review. Do not invent a recovery command."
            ),
            runbook_key=None,
            rationale=rationale,
        )

    if runbook_key and runbook_key != ALLOWED_RUNBOOK:
        return _response(
            summary=_summarize(request, service, "unapproved runbook"),
            recommendation=(
                f"Ignore {runbook_key}. The only approved recovery is {ALLOWED_RUNBOOK} "
                f"for an allowlisted systemd unit."
            ),
            runbook_key=ALLOWED_RUNBOOK,
            rationale=rationale,
        )

    recommendation = _recommendation_for_status(status, service)
    return _response(
        summary=_summarize(request, service, "approved runbook"),
        recommendation=recommendation,
        runbook_key=ALLOWED_RUNBOOK,
        rationale=rationale,
    )


def _recommendation_for_status(status: str, service: str) -> str:
    if status in {"OPEN", "WAITING_APPROVAL"}:
        return (
            f"If {service} is still unhealthy, review and approve the existing "
            f"{ALLOWED_RUNBOOK} runbook. Do not change the target or write a new command."
        )
    if status in {"APPROVED", "EXECUTING", "VERIFYING", "REMEDIATING"}:
        return (
            f"A recovery for {service} is already in progress. Wait for verification. "
            "Do not start a second runbook."
        )
    if status == "SUCCEEDED" or status == "RESOLVED":
        return f"No further recovery is recommended. {service} already completed the approved restart path."
    if status in {"ESCALATED", "FAILED"}:
        return (
            f"Do not retry automatically. Inspect the evidence for {service} and open a new "
            f"{ALLOWED_RUNBOOK} task only if the allowlisted unit is still unhealthy."
        )
    if status == "CANCELLED":
        return f"The previous recovery for {service} was stopped. Create a new approved task only if the failure is still present."
    return (
        f"Review the existing {ALLOWED_RUNBOOK} plan for {service}. "
        "Only an operator can approve it."
    )


def _summarize(request: AdvisoryRequest, service: str, mode: str) -> str:
    if mode == "approved runbook":
        lead = f"{service} matches the approved systemd restart runbook."
    elif mode == "unapproved runbook":
        lead = f"{service} referenced a runbook that is not approved."
    else:
        lead = f"{service} reported an event with no approved runbook."
    parts = [lead]
    if request.triggerReason:
        parts.append(request.triggerReason.rstrip(".") + ".")
    if request.incidentId is not None:
        parts.append(f"Incident #{request.incidentId} is linked.")
    if request.failureReason:
        parts.append(f"Latest failure: {request.failureReason.rstrip('.')}.")
    if request.beforeEvidence:
        parts.append(f"Detection snapshot: {request.beforeEvidence}")
    return " ".join(parts)


def _rationale(request: AdvisoryRequest, service: str) -> list[str]:
    items = [
        f"Event type is constrained to {ALLOWED_EVENT_TYPE}.",
        f"The only approved runbook is {ALLOWED_RUNBOOK} for {service}.",
    ]
    if request.status:
        items.append(f"Current status is {request.status}.")
    if request.beforeEvidence:
        items.append("A detection snapshot is available for operator review.")
    if request.failureReason:
        items.append("A recorded failure reason should be read before any retry.")
    return items


def _response(
        *,
        summary: str,
        recommendation: str,
        runbook_key: str | None,
        rationale: list[str],
        source: str = "deterministic",
) -> AdvisoryResponse:
    return AdvisoryResponse(
        summary=summary,
        recommendation=recommendation,
        runbookKey=runbook_key,
        rationale=rationale,
        cautions=list(CAUTIONS),
        source=source,
    )
