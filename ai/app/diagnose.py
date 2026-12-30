import json
import logging
import os
import re

import httpx

from .llm import llm_enabled
from .models import (
    DependencyImpact,
    DiagnosticFinding,
    DiagnosticMetrics,
    DiagnosticReport,
    DiagnosticRequest,
    RecommendedAction,
    RiskLevel,
)

logger = logging.getLogger("sentinal.ai.diagnose")

FOUNDATIONAL_PREFIXES = (
    "postgresql",
    "postgres",
    "mysql",
    "mariadb",
    "redis",
    "docker",
    "containerd",
    "systemd-journald",
    "network",
    "NetworkManager",
    "sshd",
    "haproxy",
    "envoy",
    "nginx",
)

RISKY_COMMAND_PATTERNS = (
    (re.compile(r"\b(rm\s+-rf|mkfs|dd\s+if=|truncate|reboot|shutdown|poweroff|halt)\b", re.I), "CATASTROPHIC"),
    (re.compile(r"\b(kill\s+-9|pkill|killall|systemctl\s+stop|systemctl\s+disable|umount|iptables\s+-F)\b", re.I), "HIGH"),
    (re.compile(r"\b(systemctl\s+restart|systemctl\s+reload|service\s+\S+\s+restart|docker\s+restart)\b", re.I), "MEDIUM"),
)

READ_ONLY_COMMAND_PREFIXES = (
    "systemctl status",
    "systemctl show",
    "systemctl list-dependencies",
    "journalctl",
    "nginx -t",
    "apachectl configtest",
    "df -h",
    "free -m",
    "ss -tulpn",
    "lsof",
    "ps ",
    "cat ",
    "tail ",
)

RISK_RANK: dict[RiskLevel, int] = {
    "LOW": 1,
    "MEDIUM": 2,
    "HIGH": 3,
    "CATASTROPHIC": 4,
}

DIAGNOSTIC_SYSTEM_PROMPT = """You are Sentinal's Senior Incident & Safety Analyst.
Analyze the failed recovery logs, Prometheus metrics, and systemd dependency graph.
Return ONLY valid JSON with these exact keys:
{
  "tailoredSummary": "2-4 sentence plain-English summary explaining where the main problem is and why the restart did not recover the service.",
  "probableRootCause": "Short category + concise root-cause statement.",
  "keyFindings": [{"signal": "...", "observation": "...", "evidence": "exact log or metric excerpt"}],
  "recommendedActions": [
    {
      "title": "...",
      "suggestedCommand": "command or null",
      "riskLevel": "LOW|MEDIUM|HIGH|CATASTROPHIC",
      "cascadingRiskWarning": "Explicit explanation of what happens to dependent or co-located services if executed.",
      "safeToRunDirectly": false,
      "preChecks": ["check 1", "check 2"]
    }
  ]
}
Safety rules:
- Never fabricate log lines or metrics not present in the input.
- Always evaluate whether any suggested command could cause a cascading failure in downstream dependents or shared host services.
- For mutating or destructive commands, safeToRunDirectly must be false and preChecks must explain how to verify safety first.
"""


def diagnose(request: DiagnosticRequest) -> DiagnosticReport:
    baseline = _deterministic_diagnose(request)
    if not llm_enabled():
        return baseline
    llm_report = _llm_diagnose(request, baseline)
    return llm_report or baseline


def _deterministic_diagnose(request: DiagnosticRequest) -> DiagnosticReport:
    service = _clean_service_name(request.serviceName)
    combined_logs = _combine_text(
        request.serviceLogs,
        request.ssmStatusOutput,
        request.dmesgOomOutput,
        request.failureReason,
        request.afterEvidence,
        request.beforeEvidence,
    )
    findings = _extract_findings(request, combined_logs)
    dependency_impact = _assess_dependency_impact(request, service, combined_logs)

    root_cause, summary_detail, actions = _classify_problem(
        request=request,
        service=service,
        combined_logs=combined_logs,
        findings=findings,
        dependency_impact=dependency_impact,
    )

    tailored_summary = _build_tailored_summary(
        request=request,
        service=service,
        summary_detail=summary_detail,
        dependency_impact=dependency_impact,
    )

    guarded_actions = [
        _guard_action(action, dependency_impact, service)
        for action in actions
    ]

    return DiagnosticReport(
        tailoredSummary=tailored_summary,
        probableRootCause=root_cause,
        keyFindings=findings,
        dependencyImpact=dependency_impact,
        recommendedActions=guarded_actions,
        safetyNotice=(
            "Diagnostic advisory only: Sentinal will not execute AI-suggested commands automatically. "
            "Review dependent services and run pre-checks before executing any mutating command."
        ),
        source="deterministic-diagnostics",
    )


def _llm_diagnose(request: DiagnosticRequest, baseline: DiagnosticReport) -> DiagnosticReport | None:
    api_key = os.environ["OPENAI_API_KEY"]
    model = os.getenv("OPENAI_MODEL", "gpt-4o-mini")
    service = _clean_service_name(request.serviceName)

    user_context = {
        "taskId": request.taskId,
        "instanceId": request.instanceId,
        "ec2InstanceId": request.ec2InstanceId,
        "serviceName": service,
        "status": request.status,
        "triggerReason": request.triggerReason,
        "failureReason": request.failureReason,
        "beforeEvidence": request.beforeEvidence,
        "afterEvidence": request.afterEvidence,
        "metrics": request.metrics.model_dump(exclude_none=True) if request.metrics else None,
        "upstreamDependencies": baseline.dependencyImpact.upstreamDependencies,
        "downstreamDependents": baseline.dependencyImpact.downstreamDependents,
        "computedCascadingRiskLevel": baseline.dependencyImpact.cascadingRiskLevel,
        "allowedServicesOnHost": request.allowedServices,
        "ssmStatusOutput": (request.ssmStatusOutput or "")[:3000],
        "serviceLogs": (request.serviceLogs or "")[:6000],
        "dmesgOomOutput": (request.dmesgOomOutput or "")[:2000],
        "logCollectionNote": request.logCollectionNote,
    }

    payload = {
        "model": model,
        "temperature": 0,
        "response_format": {"type": "json_object"},
        "messages": [
            {"role": "system", "content": DIAGNOSTIC_SYSTEM_PROMPT},
            {"role": "user", "content": json.dumps(user_context, ensure_ascii=False)},
        ],
    }

    try:
        response = httpx.post(
            "https://api.openai.com/v1/chat/completions",
            headers={"Authorization": f"Bearer {api_key}"},
            json=payload,
            timeout=15.0,
        )
        response.raise_for_status()
        content = response.json()["choices"][0]["message"]["content"]
        parsed = json.loads(content)
        findings = [
            DiagnosticFinding.model_validate(item)
            for item in (parsed.get("keyFindings") or [])
        ] or baseline.keyFindings
        raw_actions = [
            RecommendedAction.model_validate({**item, "requiresHumanConfirmation": True})
            for item in (parsed.get("recommendedActions") or [])
        ] or baseline.recommendedActions
        guarded_actions = [
            _guard_action(action, baseline.dependencyImpact, service)
            for action in raw_actions
        ]
        summary = str(parsed.get("tailoredSummary") or "").strip() or baseline.tailoredSummary
        root_cause = str(parsed.get("probableRootCause") or "").strip() or baseline.probableRootCause
        return DiagnosticReport(
            tailoredSummary=summary,
            probableRootCause=root_cause,
            keyFindings=findings,
            dependencyImpact=baseline.dependencyImpact,
            recommendedActions=guarded_actions,
            safetyNotice=baseline.safetyNotice,
            source="llm-diagnostics",
        )
    except Exception as exception:
        logger.warning("LLM diagnostics skipped, using deterministic report: %s", exception)
        return None


def _extract_findings(request: DiagnosticRequest, combined_logs: str) -> list[DiagnosticFinding]:
    findings: list[DiagnosticFinding] = []
    metrics = request.metrics or DiagnosticMetrics()

    if request.failureReason:
        findings.append(DiagnosticFinding(
            signal="Remediation outcome",
            observation="Recovery did not succeed after the restart attempt.",
            evidence=request.failureReason[:300],
        ))

    if metrics.cpuUsage is not None and metrics.cpuUsage >= 85.0:
        findings.append(DiagnosticFinding(
            signal="Prometheus CPU usage",
            observation=f"Host CPU saturation detected ({metrics.cpuUsage:.1f}%).",
            evidence=f"cpu={metrics.cpuUsage:.1f}% load1m={metrics.load1m}",
        ))

    if metrics.memoryUsage is not None and metrics.memoryUsage >= 85.0:
        findings.append(DiagnosticFinding(
            signal="Prometheus memory usage",
            observation=f"High host memory pressure ({metrics.memoryUsage:.1f}%).",
            evidence=f"memory={metrics.memoryUsage:.1f}% oomKills15m={metrics.oomKills15m}",
        ))

    if metrics.oomKills15m is not None and metrics.oomKills15m > 0:
        findings.append(DiagnosticFinding(
            signal="Kernel OOM kills",
            observation=f"Prometheus recorded {metrics.oomKills15m:.0f} OOM kill event(s) in the last 15 minutes.",
            evidence=f"node_vmstat_oom_kill increase={metrics.oomKills15m:.0f}",
        ))

    if metrics.diskUsage is not None and metrics.diskUsage >= 85.0:
        findings.append(DiagnosticFinding(
            signal="Prometheus root disk usage",
            observation=f"Root filesystem is critically full ({metrics.diskUsage:.1f}%).",
            evidence=f"disk={metrics.diskUsage:.1f}%",
        ))

    if (
        metrics.openFileDescriptors is not None
        and metrics.maxFileDescriptors
        and metrics.maxFileDescriptors > 0
        and (metrics.openFileDescriptors / metrics.maxFileDescriptors) >= 0.85
    ):
        pct = 100.0 * metrics.openFileDescriptors / metrics.maxFileDescriptors
        findings.append(DiagnosticFinding(
            signal="File descriptor pressure",
            observation=f"Open file descriptors reached {pct:.1f}% of host limit.",
            evidence=f"allocated={metrics.openFileDescriptors:.0f} max={metrics.maxFileDescriptors:.0f}",
        ))

    log_patterns = [
        ("Configuration error", re.compile(r"(syntax error|configuration file .* failed|emerg|invalid directive|parse error|nginx -t)", re.I)),
        ("Port / bind conflict", re.compile(r"(address already in use|eaddrinuse|bind\(\).*failed)", re.I)),
        ("Out-of-memory kill", re.compile(r"(out of memory|oom-kill|killed process|cannot allocate memory)", re.I)),
        ("Disk space exhaustion", re.compile(r"(no space left on device|enospc|disk full)", re.I)),
        ("Permission / missing file", re.compile(r"(permission denied|eacces|no such file or directory|failed at step exec)", re.I)),
        ("Upstream / dependency error", re.compile(r"(connection refused|could not connect|upstream timed out|dependency failed)", re.I)),
        ("File descriptor limit", re.compile(r"(too many open files|emfile|enfile)", re.I)),
    ]

    for line in combined_logs.splitlines():
        trimmed = line.strip()
        if not trimmed:
            continue
        for label, pattern in log_patterns:
            if pattern.search(trimmed):
                findings.append(DiagnosticFinding(
                    signal=label,
                    observation=f"Matched {label.lower()} indicator in collected logs/output.",
                    evidence=trimmed[:320],
                ))
                break
        if len(findings) >= 8:
            break

    if request.logCollectionNote:
        findings.append(DiagnosticFinding(
            signal="Log collection status",
            observation="Diagnostic log collection metadata.",
            evidence=request.logCollectionNote[:300],
        ))

    if not findings and request.beforeEvidence:
        findings.append(DiagnosticFinding(
            signal="Detection snapshot",
            observation="Only initial detection metrics were available.",
            evidence=request.beforeEvidence[:300],
        ))

    return findings


def _assess_dependency_impact(
    request: DiagnosticRequest,
    service: str,
    combined_logs: str,
) -> DependencyImpact:
    upstream = _dedupe_units(request.forwardDependencies, exclude=service)
    downstream = _dedupe_units(request.reverseDependencies, exclude=service)
    metrics = request.metrics or DiagnosticMetrics()

    is_foundational = any(service.lower().startswith(prefix) for prefix in FOUNDATIONAL_PREFIXES)
    shared_host_pressure = (
        (metrics.memoryUsage is not None and metrics.memoryUsage >= 90.0)
        or (metrics.diskUsage is not None and metrics.diskUsage >= 90.0)
        or (metrics.oomKills15m is not None and metrics.oomKills15m > 0)
        or bool(re.search(r"(no space left on device|out of memory|oom-kill)", combined_logs, re.I))
    )

    if len(downstream) >= 2 or (is_foundational and len(downstream) >= 1):
        level: RiskLevel = "CATASTROPHIC"
    elif len(downstream) >= 1 or is_foundational or shared_host_pressure:
        level = "HIGH"
    elif len(upstream) >= 1 or len(request.allowedServices) > 1:
        level = "MEDIUM"
    else:
        level = "LOW"

    parts: list[str] = []
    if downstream:
        parts.append(
            f"Downstream services depending on {service}: {', '.join(downstream)}. "
            "Forceful restarts, stops, or misconfigured edits to this service can cascade to those dependents."
        )
    else:
        parts.append(f"No direct systemd reverse-dependents were reported for {service}.")

    if shared_host_pressure:
        parts.append(
            "Host-wide resource exhaustion (memory/OOM or disk pressure) is active, so unmanaged commands or "
            "heavy restarts could affect co-located services on the same EC2 host."
        )
    if upstream:
        parts.append(f"Upstream dependencies for {service}: {', '.join(upstream)}.")

    return DependencyImpact(
        upstreamDependencies=upstream,
        downstreamDependents=downstream,
        cascadingRiskLevel=level,
        blastRadiusSummary=" ".join(parts),
    )


def _classify_problem(
    *,
    request: DiagnosticRequest,
    service: str,
    combined_logs: str,
    findings: list[DiagnosticFinding],
    dependency_impact: DependencyImpact,
) -> tuple[str, str, list[RecommendedAction]]:
    metrics = request.metrics or DiagnosticMetrics()
    unit = service if service.endswith(".service") else f"{service}.service"

    if re.search(r"(syntax error|configuration file .* failed|invalid directive|parse error)", combined_logs, re.I):
        return (
            "Invalid service configuration",
            f"{service} is failing startup/reload checks due to a configuration syntax or directive error, which is why restarting it repeatedly cannot succeed.",
            [
                RecommendedAction(
                    title="Validate service configuration syntax (read-only)",
                    suggestedCommand=_config_test_command(service, unit),
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only validation; does not alter running processes or dependent services.",
                    safeToRunDirectly=True,
                    preChecks=["Run on the target host or via a read-only SSM session."],
                ),
                RecommendedAction(
                    title="Inspect recent systemd unit errors before reloading",
                    suggestedCommand=f"journalctl -u {unit} -n 100 --no-pager",
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only log inspection; zero blast radius.",
                    safeToRunDirectly=True,
                    preChecks=["Confirm the exact failing file and line number before editing config."],
                ),
                RecommendedAction(
                    title="Reload service only after configuration passes validation",
                    suggestedCommand=f"systemctl reload {unit}",
                    riskLevel="MEDIUM",
                    cascadingRiskWarning="Reloading with invalid config or dropping active worker pools may briefly disrupt dependent traffic.",
                    safeToRunDirectly=False,
                    preChecks=[
                        "Verify configuration syntax passes cleanly first.",
                        "Confirm downstream dependents can tolerate a brief reload.",
                    ],
                ),
            ],
        )

    if re.search(r"(address already in use|eaddrinuse|bind\(\).*failed)", combined_logs, re.I):
        return (
            "Listening port conflict",
            f"{service} cannot bind to its configured port because another process already holds it.",
            [
                RecommendedAction(
                    title="Identify which process holds the port (read-only)",
                    suggestedCommand="ss -tulpn",
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only socket inspection; safe to run.",
                    safeToRunDirectly=True,
                    preChecks=["Compare the owning PID/process against your allowlisted services."],
                ),
                RecommendedAction(
                    title="Resolve port conflict without blindly killing processes",
                    suggestedCommand=None,
                    riskLevel="HIGH",
                    cascadingRiskWarning=(
                        "Killing the process holding the port without verifying what owns it can terminate a healthy "
                        "co-located or dependent service."
                    ),
                    safeToRunDirectly=False,
                    preChecks=[
                        "Verify the PID from `ss -tulpn` is a stale orphan and not another critical service.",
                        "Check downstream dependents before stopping any competing unit.",
                    ],
                ),
            ],
        )

    if (
        (metrics.oomKills15m is not None and metrics.oomKills15m > 0)
        or (metrics.memoryUsage is not None and metrics.memoryUsage >= 90.0)
        or re.search(r"(out of memory|oom-kill|killed process|cannot allocate memory)", combined_logs, re.I)
    ):
        return (
            "Memory exhaustion / OOM killer",
            f"The host is under severe memory pressure or experienced an OOM kill, causing {service} to crash even after restart.",
            [
                RecommendedAction(
                    title="Inspect kernel OOM and memory consumers (read-only)",
                    suggestedCommand="dmesg -T | grep -iE 'oom|killed process' | tail -n 20",
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only kernel log inspection.",
                    safeToRunDirectly=True,
                    preChecks=["Identify which process triggered the OOM killer before changing any service."],
                ),
                RecommendedAction(
                    title="Avoid restarting heavy co-located services until memory is freed",
                    suggestedCommand="free -m && ps aux --sort=-%mem | head -n 15",
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only memory audit. Blindly restarting services under OOM pressure can trigger cascading OOM kills across databases and APIs.",
                    safeToRunDirectly=True,
                    preChecks=[
                        "Confirm available RAM before starting or restarting any memory-intensive unit.",
                        "Right-size instance memory or MemoryMax/cgroup limits if OOM persists.",
                    ],
                ),
            ],
        )

    if (
        (metrics.diskUsage is not None and metrics.diskUsage >= 90.0)
        or re.search(r"(no space left on device|enospc|disk full)", combined_logs, re.I)
    ):
        return (
            "Disk space exhaustion",
            f"Root disk utilization is critical, preventing {service} from writing PID/log/temp files during startup.",
            [
                RecommendedAction(
                    title="Check filesystem and largest directories (read-only)",
                    suggestedCommand="df -h && journalctl --disk-usage",
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only disk inspection.",
                    safeToRunDirectly=True,
                    preChecks=["Locate which directory is consuming disk before deleting anything."],
                ),
                RecommendedAction(
                    title="Safely vacuum old systemd journal logs instead of deleting service data",
                    suggestedCommand="journalctl --vacuum-time=2d",
                    riskLevel="MEDIUM",
                    cascadingRiskWarning="Never run `rm -rf` on `/var/lib` or active data directories, which can corrupt databases and break dependent services.",
                    safeToRunDirectly=False,
                    preChecks=[
                        "Confirm disk exhaustion is caused by logs and not live database/application state.",
                        "Ensure required audit logs are already shipped before vacuuming.",
                    ],
                ),
            ],
        )

    if re.search(r"(connection refused|could not connect|upstream timed out|dependency failed)", combined_logs, re.I):
        upstream_note = (
            f" Check upstream dependencies ({', '.join(dependency_impact.upstreamDependencies)}) first."
            if dependency_impact.upstreamDependencies
            else ""
        )
        return (
            "Upstream dependency failure",
            f"{service} is failing because an upstream dependency or socket it relies on is unreachable.{upstream_note}",
            [
                RecommendedAction(
                    title="Inspect unit and upstream dependency states (read-only)",
                    suggestedCommand=f"systemctl list-dependencies {unit} --no-pager",
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only dependency inspection.",
                    safeToRunDirectly=True,
                    preChecks=["Verify whether an upstream database, socket, or backend is down before restarting downstream units."],
                ),
                RecommendedAction(
                    title="Stabilize upstream dependency before retrying downstream restart",
                    suggestedCommand=None,
                    riskLevel="HIGH",
                    cascadingRiskWarning="Restarting upstream services (databases, message brokers, auth) can drop connections across all dependent services.",
                    safeToRunDirectly=False,
                    preChecks=[
                        "Check all reverse dependents of the upstream service.",
                        "Schedule or drain traffic before restarting shared infrastructure.",
                    ],
                ),
            ],
        )

    if re.search(r"(InvocationDoesNotExist|TargetNotConnected|AccessDenied|SSM command)", combined_logs, re.I):
        return (
            "AWS SSM execution / connectivity failure",
            f"Sentinal could not complete the SSM restart command on the target host for {service}.",
            [
                RecommendedAction(
                    title="Verify IAM role permissions, SSM agent status, and instance connectivity",
                    suggestedCommand="systemctl status amazon-ssm-agent --no-pager",
                    riskLevel="LOW",
                    cascadingRiskWarning="Read-only check; does not disrupt workload services.",
                    safeToRunDirectly=True,
                    preChecks=["Re-run IAM and SSM verification in the Instance Console."],
                ),
            ],
        )

    detail = (
        f"{service} did not recover after the allowlisted restart attempt. "
        f"{len(findings)} diagnostic signal(s) were collected for operator review."
    )
    return (
        "Unresolved service failure after restart",
        detail,
        [
            RecommendedAction(
                title="Inspect full service logs and systemd unit status (read-only)",
                suggestedCommand=f"systemctl status {unit} --no-pager -l && journalctl -u {unit} -n 120 --no-pager",
                riskLevel="LOW",
                cascadingRiskWarning="Read-only diagnostic command; safe to run.",
                safeToRunDirectly=True,
                preChecks=["Look for the root cause before issuing another restart."],
            ),
            RecommendedAction(
                title="Avoid repeated blind restarts until root cause is confirmed",
                suggestedCommand=f"systemctl restart {unit}",
                riskLevel=dependency_impact.cascadingRiskLevel,
                cascadingRiskWarning=(
                    dependency_impact.blastRadiusSummary
                    or "Restarting an unstable service repeatedly can extend downtime for callers."
                ),
                safeToRunDirectly=False,
                preChecks=[
                    "Confirm dependent services can handle another restart.",
                    "Resolve any underlying config, resource, or dependency error first.",
                ],
            ),
        ],
    )


def _guard_action(
    action: RecommendedAction,
    dependency_impact: DependencyImpact,
    service: str,
) -> RecommendedAction:
    cmd = (action.suggestedCommand or "").strip()
    risk: RiskLevel = action.riskLevel
    is_read_only = bool(cmd) and any(cmd.startswith(prefix) for prefix in READ_ONLY_COMMAND_PREFIXES)

    for pattern, pattern_risk in RISKY_COMMAND_PATTERNS:
        if cmd and pattern.search(cmd):
            if RISK_RANK[pattern_risk] > RISK_RANK[risk]:
                risk = pattern_risk
            is_read_only = False

    if not is_read_only and RISK_RANK[dependency_impact.cascadingRiskLevel] > RISK_RANK[risk]:
        risk = dependency_impact.cascadingRiskLevel

    safe_direct = bool(action.safeToRunDirectly and is_read_only and risk == "LOW")

    warning = action.cascadingRiskWarning.strip()
    if not is_read_only and dependency_impact.downstreamDependents:
        deps = ", ".join(dependency_impact.downstreamDependents)
        if deps not in warning:
            warning = (
                f"{warning} Blast-radius warning: {service} has dependent service(s) [{deps}] "
                "that may experience outage or cascading failure if this command disrupts the service."
            ).strip()

    pre_checks = list(action.preChecks)
    if not is_read_only and not pre_checks:
        pre_checks.append(f"Inspect {service} logs and dependent services before running.")

    return RecommendedAction(
        title=action.title,
        suggestedCommand=action.suggestedCommand,
        riskLevel=risk,
        cascadingRiskWarning=warning,
        safeToRunDirectly=safe_direct,
        requiresHumanConfirmation=True,
        preChecks=pre_checks,
    )


def _build_tailored_summary(
    *,
    request: DiagnosticRequest,
    service: str,
    summary_detail: str,
    dependency_impact: DependencyImpact,
) -> str:
    parts = [summary_detail]
    if dependency_impact.downstreamDependents:
        parts.append(
            f"Dependency risk is {dependency_impact.cascadingRiskLevel}: "
            f"{', '.join(dependency_impact.downstreamDependents)} depend on {service}."
        )
    else:
        parts.append(f"Cascading failure risk is assessed as {dependency_impact.cascadingRiskLevel}.")
    if request.logCollectionNote:
        parts.append(request.logCollectionNote.rstrip(".") + ".")
    return " ".join(parts)


def _config_test_command(service: str, unit: str) -> str:
    lower = service.lower()
    if lower.startswith("nginx"):
        return "nginx -t"
    if lower.startswith("apache") or lower.startswith("httpd"):
        return "apachectl configtest"
    return f"systemd-analyze verify {unit}"


def _dedupe_units(units: list[str], exclude: str) -> list[str]:
    seen: list[str] = []
    excluded_norm = exclude.removesuffix(".service").lower()
    for raw in units:
        cleaned = (raw or "").strip()
        if not cleaned:
            continue
        if cleaned.removesuffix(".service").lower() == excluded_norm:
            continue
        if cleaned not in seen:
            seen.append(cleaned)
    return seen


def _clean_service_name(name: str | None) -> str:
    cleaned = (name or "the allowlisted service").strip()
    return cleaned or "the allowlisted service"


def _combine_text(*chunks: str | None) -> str:
    return "\n".join(chunk for chunk in chunks if chunk and chunk.strip())
