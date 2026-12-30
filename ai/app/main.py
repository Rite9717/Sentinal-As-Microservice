from typing import Any

from fastapi import FastAPI, Request
from pydantic import BaseModel

from .advisor import advise
from .agent import ALLOWED_ACTIONS, actions_enabled, perform, run
from .diagnose import diagnose
from .llm import polish_summary
from .models import AdvisoryRequest, AdvisoryResponse, DiagnosticReport, DiagnosticRequest
from .resolve import resolve

app = FastAPI(title="Sentinal Advisory", version="0.2.0")


class AgentActionRequest(BaseModel):
    action: str | None = None
    taskId: int | None = None
    incidentId: int | None = None
    message: str | None = None
    eventType: str | None = None
    serviceName: str | None = None
    status: str | None = None
    runbookKey: str | None = None
    triggerReason: str | None = None
    beforeEvidence: str | None = None
    failureReason: str | None = None
    command: str | None = None


@app.get("/health")
@app.get("/api/ai/health")
def health() -> dict[str, Any]:
    return {
        "status": "UP",
        "mode": "allowlisted-agent",
        "actionsEnabled": actions_enabled(),
        "allowedActions": sorted(ALLOWED_ACTIONS),
    }


@app.post("/api/ai/advisory", response_model=AdvisoryResponse)
def create_advisory(request: AdvisoryRequest) -> AdvisoryResponse:
    advisory = advise(request)
    return polish_summary(request, advisory)


@app.post("/api/ai/agent/act")
@app.post("/agent/act")
def act(request: AgentActionRequest, http_request: Request) -> dict[str, Any]:
    token = _bearer(http_request)
    return perform(request.action or "", request.model_dump(exclude_none=True), token)


@app.post("/api/ai/agent/run")
@app.post("/agent/run")
def run_agent(request: AgentActionRequest, http_request: Request) -> dict[str, Any]:
    token = _bearer(http_request)
    return run(request.model_dump(exclude_none=True), token)


@app.post("/api/ai/agent/resolve")
@app.post("/agent/resolve")
def resolve_abnormality(request: AdvisoryRequest) -> dict[str, Any]:
    return resolve(request)


@app.post("/api/ai/agent/diagnose", response_model=DiagnosticReport)
@app.post("/agent/diagnose", response_model=DiagnosticReport)
def diagnose_failure(request: DiagnosticRequest) -> DiagnosticReport:
    return diagnose(request)


def _bearer(http_request: Request) -> str | None:
    header = http_request.headers.get("Authorization", "")
    if header.startswith("Bearer "):
        return header[7:]
    return None
