from typing import Literal

from pydantic import BaseModel, Field

ALLOWED_EVENT_TYPE = "SERVICE_UNHEALTHY"
ALLOWED_RUNBOOK = "RESTART_SYSTEMD_SERVICE"
RiskLevel = Literal["LOW", "MEDIUM", "HIGH", "CATASTROPHIC"]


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


class DiagnosticMetrics(BaseModel):
    serviceStatus: str | None = None
    activeValue: float | None = None
    failedStateValue: float | None = None
    activatingStateValue: float | None = None
    cpuUsage: float | None = None
    memoryUsage: float | None = None
    diskUsage: float | None = None
    load1m: float | None = None
    load5m: float | None = None
    oomKills15m: float | None = None
    openFileDescriptors: float | None = None
    maxFileDescriptors: float | None = None
    errorMessage: str | None = None


class DiagnosticRequest(BaseModel):
    taskId: int | None = None
    instanceId: int | None = None
    ec2InstanceId: str | None = None
    incidentId: int | None = None
    serviceName: str | None = None
    eventType: str | None = None
    status: str | None = None
    runbookKey: str | None = None
    triggerReason: str | None = None
    failureReason: str | None = None
    beforeEvidence: str | None = None
    afterEvidence: str | None = None
    serviceLogs: str | None = None
    ssmStatusOutput: str | None = None
    dmesgOomOutput: str | None = None
    reverseDependencies: list[str] = Field(default_factory=list)
    forwardDependencies: list[str] = Field(default_factory=list)
    allowedServices: list[str] = Field(default_factory=list)
    metrics: DiagnosticMetrics | None = None
    logCollectionNote: str | None = None


class DiagnosticFinding(BaseModel):
    signal: str
    observation: str
    evidence: str


class DependencyImpact(BaseModel):
    upstreamDependencies: list[str] = Field(default_factory=list)
    downstreamDependents: list[str] = Field(default_factory=list)
    cascadingRiskLevel: RiskLevel
    blastRadiusSummary: str


class RecommendedAction(BaseModel):
    title: str
    suggestedCommand: str | None = None
    riskLevel: RiskLevel
    cascadingRiskWarning: str
    safeToRunDirectly: bool = False
    requiresHumanConfirmation: Literal[True] = True
    preChecks: list[str] = Field(default_factory=list)


class DiagnosticReport(BaseModel):
    advisory: Literal[True] = True
    canExecute: Literal[False] = False
    tailoredSummary: str
    probableRootCause: str
    keyFindings: list[DiagnosticFinding] = Field(default_factory=list)
    dependencyImpact: DependencyImpact
    recommendedActions: list[RecommendedAction] = Field(default_factory=list)
    safetyNotice: str
    source: Literal["deterministic-diagnostics", "llm-diagnostics"] = "deterministic-diagnostics"
