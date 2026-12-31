import { AlertOctagon, AlertTriangle, CheckCircle2, GitBranch, RefreshCw, ShieldAlert, Terminal } from 'lucide-react';
import { formatDate } from '../lib/formatters.js';

const RISK_STYLES = {
  CATASTROPHIC: 'bg-[#ffadad] text-[#111111]',
  HIGH: 'bg-[#ffd89c] text-[#111111]',
  MEDIUM: 'bg-[#e7f48c] text-[#111111]',
  LOW: 'bg-[#b9f5c9] text-[#111111]',
};

function RiskBadge({ level }) {
  const tone = RISK_STYLES[level] || RISK_STYLES.MEDIUM;
  return (
    <span className={`nb-chip px-2.5 py-1 text-[10px] font-bold uppercase tracking-[0.11em] ${tone}`}>
      {level === 'CATASTROPHIC' || level === 'HIGH' ? <ShieldAlert size={11} strokeWidth={2.4} /> : <AlertTriangle size={11} strokeWidth={2.4} />}
      {level || 'UNKNOWN'} RISK
    </span>
  );
}

export default function DiagnosticPanel({
  report,
  diagnosedAt,
  taskStatus,
  busy,
  onDiagnose,
}) {
  const canDiagnose = ['ESCALATED', 'FAILED', 'WAITING_APPROVAL', 'VERIFYING'].includes(taskStatus);

  if (!report) {
    return (
      <div className="rounded-2xl border-2 border-dashed border-[#111111] bg-[#f2ede2] p-5">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="max-w-xl">
            <p className="font-display text-sm font-bold text-[#111111]">No root-cause log diagnosis yet</p>
            <p className="mt-1 text-xs leading-5 text-[#3f3e3b]">
              When a restart fails to recover a service, Sentinal collects read-only systemd logs, Prometheus metrics, and dependency risk warnings here.
            </p>
          </div>
          {canDiagnose && (
            <button
              className="nb-btn bg-[#e7f48c] px-4 py-2.5 text-sm text-[#111111]"
              disabled={busy}
              onClick={onDiagnose}
              type="button"
            >
              <RefreshCw className={busy ? 'animate-spin' : ''} size={15} strokeWidth={2.3} />
              {busy ? 'Analyzing logs & metrics…' : 'Analyze logs & dependency risks'}
            </button>
          )}
        </div>
      </div>
    );
  }

  const dependency = report.dependencyImpact || {};
  const downstream = dependency.downstreamDependents || [];
  const upstream = dependency.upstreamDependencies || [];
  const findings = report.keyFindings || [];
  const actions = report.recommendedActions || [];

  return (
    <div className="space-y-4">
      <div className="nb-card overflow-hidden bg-white">
        <div className="nb-band flex flex-wrap items-center justify-between gap-3 bg-[#defae5] px-5 py-3">
          <div className="flex flex-wrap items-center gap-2.5">
            <RiskBadge level={dependency.cascadingRiskLevel} />
            <span className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#3f3e3b]">
              {report.source === 'llm-diagnostics' ? 'AI log & metric analysis' : 'Deterministic log & metric analysis'}
            </span>
          </div>
          {canDiagnose && (
            <button
              className="nb-btn bg-white px-3 py-1.5 text-xs text-[#111111]"
              disabled={busy}
              onClick={onDiagnose}
              type="button"
            >
              <RefreshCw className={busy ? 'animate-spin' : ''} size={13} strokeWidth={2.3} />
              {busy ? 'Refreshing…' : 'Re-run diagnosis'}
            </button>
          )}
        </div>

        <div className="p-5">
          <h4 className="font-display text-lg font-bold text-[#111111]">{report.probableRootCause}</h4>
          <p className="mt-2 text-sm leading-6 text-[#3f3e3b]">{report.tailoredSummary}</p>
          {diagnosedAt && (
            <p className="mt-3 font-mono text-[10px] font-bold uppercase tracking-[0.12em] text-[#615f59]">
              Diagnosed {formatDate(diagnosedAt)}
            </p>
          )}
        </div>
      </div>

      <div
        className={`nb-card p-5 ${
          dependency.cascadingRiskLevel === 'CATASTROPHIC' ? 'bg-[#ffe3e3]' : 'bg-[#f3f9c6]'
        }`}
      >
        <div className="flex items-start gap-3">
          <span className="nb-icon-square h-9 w-9 shrink-0 bg-white text-[#111111]">
            <GitBranch size={17} strokeWidth={2.3} />
          </span>
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="font-display text-sm font-bold text-[#111111]">Dependency &amp; blast-radius analysis</p>
              <RiskBadge level={dependency.cascadingRiskLevel} />
            </div>
            <p className="mt-2 text-sm leading-6 text-[#111111]">{dependency.blastRadiusSummary}</p>
            <div className="mt-3 grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border-2 border-[#111111] bg-white p-3">
                <p className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#615f59]">
                  Downstream dependents (affected if disrupted)
                </p>
                <p className="mt-1.5 font-mono text-xs font-bold text-[#111111]">
                  {downstream.length ? downstream.join(', ') : 'None detected'}
                </p>
              </div>
              <div className="rounded-xl border-2 border-[#111111] bg-white p-3">
                <p className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#615f59]">
                  Upstream dependencies
                </p>
                <p className="mt-1.5 font-mono text-xs font-bold text-[#111111]">
                  {upstream.length ? upstream.join(', ') : 'None detected'}
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>

      {findings.length > 0 && (
        <div className="nb-card bg-[#f2ede2] p-5">
          <p className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#3f3e3b]">
            Cited log &amp; metric findings
          </p>
          <div className="mt-3 space-y-3">
            {findings.map((finding, idx) => (
              <div className="rounded-xl border-2 border-[#111111] bg-white p-3.5 shadow-[2px_2px_0_#111111]" key={`${finding.signal}-${idx}`}>
                <p className="font-display text-xs font-bold text-[#111111]">{finding.signal}</p>
                <p className="mt-1 text-xs leading-5 text-[#3f3e3b]">{finding.observation}</p>
                <pre className="mt-2 overflow-x-auto rounded-lg border-2 border-[#111111] bg-[#111111] px-3 py-2 font-mono text-[11px] leading-5 text-[#b9f5c9]">
                  {finding.evidence}
                </pre>
              </div>
            ))}
          </div>
        </div>
      )}

      {actions.length > 0 && (
        <div className="nb-card bg-white p-5">
          <p className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#3f3e3b]">
            Suggested human steps &amp; cascading risk warnings
          </p>
          <div className="mt-3 space-y-3">
            {actions.map((action, idx) => (
              <div className="rounded-xl border-2 border-[#111111] bg-[#faf7f0] p-4 shadow-[3px_3px_0_#111111]" key={`${action.title}-${idx}`}>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="font-display text-sm font-bold text-[#111111]">{action.title}</p>
                  <div className="flex flex-wrap items-center gap-2">
                    <RiskBadge level={action.riskLevel} />
                    {action.safeToRunDirectly ? (
                      <span className="nb-chip bg-[#b9f5c9] px-2.5 py-0.5 text-[10px] font-bold text-[#111111]">
                        <CheckCircle2 size={11} strokeWidth={2.4} /> Read-only
                      </span>
                    ) : (
                      <span className="nb-chip bg-[#ffe3e3] px-2.5 py-0.5 text-[10px] font-bold text-[#111111]">
                        <AlertOctagon size={11} strokeWidth={2.4} /> Human review
                      </span>
                    )}
                  </div>
                </div>
                {action.suggestedCommand && (
                  <div className="mt-2.5 flex items-center gap-2 rounded-xl border-2 border-[#111111] bg-[#111111] px-3.5 py-2.5 font-mono text-xs text-[#e7f48c]">
                    <Terminal className="shrink-0" size={13} />
                    <code className="break-all">{action.suggestedCommand}</code>
                  </div>
                )}
                <p className="mt-2.5 text-xs leading-5 text-[#111111]">
                  <span className="font-bold">Risk warning: </span>
                  {action.cascadingRiskWarning}
                </p>
                {action.preChecks?.length > 0 && (
                  <ul className="mt-2 list-disc space-y-1 pl-5 text-xs leading-5 text-[#3f3e3b]">
                    {action.preChecks.map((check) => <li key={check}>{check}</li>)}
                  </ul>
                )}
              </div>
            ))}
          </div>
          {report.safetyNotice && (
            <p className="mt-4 rounded-xl border-2 border-[#111111] bg-[#f2ede2] px-3.5 py-2.5 text-xs font-medium leading-5 text-[#3f3e3b]">
              {report.safetyNotice}
            </p>
          )}
        </div>
      )}
    </div>
  );
}
