from typing import Literal

from pydantic import BaseModel, Field

ALLOWED_EVENT_TYPE = "SERVICE_UNHEALTHY"
ALLOWED_RUNBOOK = "RESTART_SYSTEMD_SERVICE"


class AdvisoryRequest(BaseModel):
    eventType: str | None = None
    serviceName: str | None = None
    status: str | None = None
    runbookKey: str | None = None
    triggerReason: str | None = None
    beforeEvidence: str | None = None
    failureReason: str | None = None
    incidentId: int | None = None
    instanceId: int | None = None


class AdvisoryResponse(BaseModel):
    advisory: Literal[True] = True
    canExecute: Literal[False] = False
    canApprove: Literal[False] = False
    canChangeTarget: Literal[False] = False
    summary: str
    recommendation: str
    runbookKey: str | None
    rationale: list[str] = Field(default_factory=list)
    cautions: list[str] = Field(default_factory=list)
    source: Literal["deterministic", "llm-summary"] = "deterministic"
