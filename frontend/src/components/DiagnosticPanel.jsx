import { AlertOctagon, AlertTriangle, CheckCircle2, GitBranch, RefreshCw, ShieldAlert, Terminal } from 'lucide-react';
import { formatDate } from '../lib/formatters.js';

const RISK_STYLES = {
  CATASTROPHIC: 'border-rose-300 bg-rose-100 text-rose-950',
  HIGH: 'border-amber-300 bg-amber-100 text-amber-950',
  MEDIUM: 'border-sky-300 bg-sky-100 text-sky-950',
  LOW: 'border-emerald-300 bg-emerald-100 text-emerald-950',
};

function RiskBadge({ level }) {
  const tone = RISK_STYLES[level] || RISK_STYLES.MEDIUM;
  return (
    <span className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 font-mono text-[10px] font-semibold uppercase tracking-[0.12em] ${tone}`}>
      {level === 'CATASTROPHIC' || level === 'HIGH' ? <ShieldAlert size={11} /> : <AlertTriangle size={11} />}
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
      <div className="rounded-2xl border border-dashed border-slate-300 bg-slate-50/70 p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="text-sm font-semibold text-slate-900">No root-cause log diagnosis yet</p>
            <p className="mt-1 text-xs leading-5 text-slate-600">
              When a restart fails to recover a service, Sentinal collects read-only systemd logs, Prometheus metrics, and dependency risk warnings here.
            </p>
          </div>
          {canDiagnose && (
            <button
              className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-800 disabled:opacity-60"
              disabled={busy}
              onClick={onDiagnose}
              type="button"
            >
              <RefreshCw className={busy ? 'animate-spin' : ''} size={15} />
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
      <div className="rounded-2xl border border-slate-200 bg-white p-5">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <RiskBadge level={dependency.cascadingRiskLevel} />
              <span className="font-mono text-[10px] uppercase tracking-[0.14em] text-slate-400">
                {report.source === 'llm-diagnostics' ? 'AI log & metric analysis' : 'Deterministic log & metric analysis'}
              </span>
            </div>
            <h4 className="mt-3 text-base font-semibold text-slate-950">{report.probableRootCause}</h4>
            <p className="mt-2 text-sm leading-6 text-slate-700">{report.tailoredSummary}</p>
          </div>
          {canDiagnose && (
            <button
              className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 disabled:opacity-60"
              disabled={busy}
              onClick={onDiagnose}
              type="button"
            >
              <RefreshCw className={busy ? 'animate-spin' : ''} size={14} />
              {busy ? 'Refreshing…' : 'Re-run diagnosis'}
            </button>
          )}
        </div>
        {diagnosedAt && (
          <p className="mt-3 font-mono text-[10px] uppercase tracking-[0.12em] text-slate-400">
            Diagnosed {formatDate(diagnosedAt)}
          </p>
        )}
      </div>

      <div className={`rounded-2xl border p-5 ${dependency.cascadingRiskLevel === 'CATASTROPHIC' ? 'border-rose-200 bg-rose-50/70' : 'border-amber-200 bg-amber-50/60'}`}>
        <div className="flex items-start gap-3">
          <GitBranch className="mt-0.5 shrink-0 text-slate-800" size={18} />
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="text-sm font-semibold text-slate-950">Dependency &amp; blast-radius analysis</p>
              <RiskBadge level={dependency.cascadingRiskLevel} />
            </div>
            <p className="mt-2 text-sm leading-6 text-slate-800">{dependency.blastRadiusSummary}</p>
            <div className="mt-3 grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border border-slate-200/80 bg-white/80 p-3">
                <p className="text-[10px] font-semibold uppercase tracking-[0.14em] text-slate-400">Downstream dependents (affected if disrupted)</p>
                <p className="mt-1.5 font-mono text-xs text-slate-900">
                  {downstream.length ? downstream.join(', ') : 'None detected'}
                </p>
              </div>
              <div className="rounded-xl border border-slate-200/80 bg-white/80 p-3">
                <p className="text-[10px] font-semibold uppercase tracking-[0.14em] text-slate-400">Upstream dependencies</p>
                <p className="mt-1.5 font-mono text-xs text-slate-900">
                  {upstream.length ? upstream.join(', ') : 'None detected'}
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>

      {findings.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-slate-50 p-5">
          <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-500">Cited log &amp; metric findings</p>
          <div className="mt-3 space-y-3">
            {findings.map((finding, idx) => (
              <div className="rounded-xl border border-slate-200 bg-white p-3.5" key={`${finding.signal}-${idx}`}>
                <p className="text-xs font-semibold text-slate-900">{finding.signal}</p>
                <p className="mt-1 text-xs leading-5 text-slate-600">{finding.observation}</p>
                <pre className="mt-2 overflow-x-auto rounded-lg bg-slate-950 px-3 py-2 font-mono text-[11px] leading-5 text-slate-200">{finding.evidence}</pre>
              </div>
            ))}
          </div>
        </div>
      )}

      {actions.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-500">Suggested human steps &amp; cascading risk warnings</p>
          <div className="mt-3 space-y-3">
            {actions.map((action, idx) => (
              <div className="rounded-xl border border-slate-200 p-4" key={`${action.title}-${idx}`}>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="text-sm font-semibold text-slate-950">{action.title}</p>
                  <div className="flex items-center gap-2">
                    <RiskBadge level={action.riskLevel} />
                    {action.safeToRunDirectly ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-[10px] font-semibold text-emerald-800">
                        <CheckCircle2 size={11} /> Read-only
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 rounded-full bg-rose-50 px-2.5 py-0.5 text-[10px] font-semibold text-rose-800">
                        <AlertOctagon size={11} /> Human review required
                      </span>
                    )}
                  </div>
                </div>
                {action.suggestedCommand && (
                  <div className="mt-2.5 flex items-center gap-2 rounded-xl bg-slate-950 px-3.5 py-2.5 font-mono text-xs text-emerald-300">
                    <Terminal size={13} className="shrink-0" />
                    <code className="break-all">{action.suggestedCommand}</code>
                  </div>
                )}
                <p className="mt-2.5 text-xs leading-5 text-rose-900">
                  <span className="font-semibold">Risk warning: </span>
                  {action.cascadingRiskWarning}
                </p>
                {action.preChecks?.length > 0 && (
                  <ul className="mt-2 list-disc space-y-1 pl-5 text-xs leading-5 text-slate-600">
                    {action.preChecks.map((check) => <li key={check}>{check}</li>)}
                  </ul>
                )}
              </div>
            ))}
          </div>
          {report.safetyNotice && (
            <p className="mt-4 rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-xs leading-5 text-slate-600">
              {report.safetyNotice}
            </p>
          )}
        </div>
      )}
    </div>
  );
}
