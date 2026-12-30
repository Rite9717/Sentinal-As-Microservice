import {
  Activity,
  Ban,
  CheckCircle2,
  Circle,
  CloudCog,
  FileClock,
  Play,
  ShieldCheck,
  Sparkles,
  TerminalSquare,
  XCircle,
} from 'lucide-react';
import { formatDate, humanize, metricLabel, parseEvidence } from '../lib/formatters.js';
import AdvisoryPanel from './AdvisoryPanel.jsx';
import DiagnosticPanel from './DiagnosticPanel.jsx';
import StatusBadge from './StatusBadge.jsx';

function DataPoint({ label, value, mono = false }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white px-4 py-3.5">
      <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-400">{label}</p>
      <p className={`mt-1.5 break-words text-sm font-medium text-slate-900 ${mono ? 'font-mono text-xs' : ''}`}>{value || 'Not available'}</p>
    </div>
  );
}

function SectionTitle({ icon: Icon, title, description }) {
  return (
    <div className="mb-4 flex items-start gap-3">
      <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-slate-900 text-white">
        <Icon size={17} />
      </span>
      <div>
        <h3 className="font-semibold text-slate-950">{title}</h3>
        {description && <p className="mt-0.5 text-xs text-slate-500">{description}</p>}
      </div>
    </div>
  );
}

function MetricCompare({ beforeEvidence, afterEvidence }) {
  const before = parseEvidence(beforeEvidence);
  const after = parseEvidence(afterEvidence);
  const keys = ['cpu', 'memory', 'disk', 'status', 'service'];
  const rows = keys.filter((key) => before.metrics[key] || after.metrics[key]);

  if (rows.length === 0) {
    return null;
  }

  return (
    <div className="overflow-hidden rounded-2xl border border-slate-200">
      <table className="w-full text-left text-sm">
        <thead className="bg-slate-50 text-[10px] uppercase tracking-[0.14em] text-slate-400">
          <tr>
            <th className="px-4 py-2.5 font-semibold">Signal</th>
            <th className="px-4 py-2.5 font-semibold">Before</th>
            <th className="px-4 py-2.5 font-semibold">After</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((key) => (
            <tr className="border-t border-slate-100" key={key}>
              <td className="px-4 py-2.5 text-slate-500">{metricLabel(key)}</td>
              <td className="px-4 py-2.5 font-mono text-xs text-slate-900">{before.metrics[key] || '—'}</td>
              <td className="px-4 py-2.5 font-mono text-xs text-slate-900">{after.metrics[key] || '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function VerificationPanel({ verification, loading }) {
  if (loading) {
    return <div className="h-36 animate-pulse rounded-2xl bg-slate-100" />;
  }
  if (!verification) {
    return <p className="rounded-2xl border border-dashed border-slate-300 p-5 text-sm leading-6 text-slate-500">Verification evidence appears after AWS Systems Manager finishes the command.</p>;
  }

  const passed = verification.passed === true;
  const failed = verification.passed === false;

  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <DataPoint label="Outcome" value={passed ? 'Passed' : failed ? 'Failed' : 'In progress'} />
        <DataPoint label="SSM command" value={humanize(verification.commandStatus)} />
        <DataPoint label="Expected" value={verification.expectedServiceStatus} />
        <DataPoint label="Observed" value={verification.observedServiceStatus} />
      </div>
      <div className="grid gap-3 sm:grid-cols-3">
        <DataPoint label="Stabilization window" value={verification.stabilizationWindowSeconds != null ? `${verification.stabilizationWindowSeconds}s` : null} />
        <DataPoint label="Healthy checks" value={`${verification.consecutiveHealthyChecks ?? 0} consecutive`} />
        <DataPoint label="Command exit" value={verification.commandResponseCode == null ? null : String(verification.commandResponseCode)} mono />
      </div>
      <MetricCompare afterEvidence={verification.afterEvidence} beforeEvidence={verification.beforeEvidence} />
      <div className="rounded-2xl border border-slate-200 bg-slate-50 p-4">
        <p className="text-[10px] uppercase tracking-[0.16em] text-slate-400">Before evidence</p>
        <p className="mt-2 whitespace-pre-wrap break-words font-mono text-xs leading-6 text-slate-700">{verification.beforeEvidence || 'No pre-remediation snapshot was stored.'}</p>
      </div>
      <div className="rounded-2xl border border-slate-200 bg-slate-950 p-4 font-mono text-xs leading-6 text-slate-200">
        <p className="text-[10px] uppercase tracking-[0.16em] text-slate-500">SSM output and after evidence</p>
        <p className="mt-2 whitespace-pre-wrap break-words">{verification.afterEvidence || 'No post-execution evidence captured yet.'}</p>
      </div>
      {verification.failureReason && (
        <p className="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm leading-6 text-rose-900">{verification.failureReason}</p>
      )}
      <div className="flex flex-wrap gap-x-6 gap-y-2 font-mono text-[10px] uppercase tracking-[0.12em] text-slate-400">
        <span>Polls {verification.attemptCount}</span>
        <span>Deadline {formatDate(verification.deadlineAt)}</span>
        <span>Checked {formatDate(verification.lastCheckedAt)}</span>
        <span>Verified {formatDate(verification.verifiedAt)}</span>
      </div>
    </div>
  );
}

export default function TaskDetail({ task, verification, loading, verificationLoading, advisory, advisoryLoading, onDecision, onRunAgent, agentBusy, onDiagnose, diagnoseBusy }) {
  if (loading && !task) {
    return <div className="h-[640px] animate-pulse rounded-[28px] bg-white" />;
  }
  if (!task) {
    return (
      <div className="grid min-h-[640px] place-items-center rounded-[28px] border border-slate-200 bg-white px-8 text-center">
        <div>
          <span className="mx-auto grid h-14 w-14 place-items-center rounded-2xl bg-emerald-50 text-emerald-800"><FileClock size={25} /></span>
          <h2 className="mt-5 text-xl font-semibold text-slate-950">Select a remediation task</h2>
          <p className="mt-2 max-w-sm text-sm leading-6 text-slate-500">Review the trigger, deterministic runbook, audit trail, and verification evidence before taking action.</p>
        </div>
      </div>
    );
  }

  const canDecide = task.status === 'WAITING_APPROVAL';

  return (
    <article className="overflow-hidden rounded-[28px] border border-slate-200 bg-white shadow-[0_18px_55px_rgba(15,23,42,0.06)]">
      <header className="border-b border-slate-200 bg-[radial-gradient(circle_at_top_right,_rgba(16,185,129,0.13),_transparent_40%)] px-5 py-6 sm:px-7">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <p className="font-mono text-[10px] uppercase tracking-[0.18em] text-slate-400">Remediation task #{task.id}</p>
            <h2 className="mt-2 text-2xl font-semibold tracking-tight text-slate-950">Recover {task.serviceName}</h2>
            <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">{task.triggerReason}</p>
          </div>
          <StatusBadge status={task.status} />
        </div>

        <div className="mt-6 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <DataPoint label="Instance record" mono value={`#${task.instanceId}`} />
          <DataPoint label="Incident" value={task.incidentId == null ? 'Not assigned' : `#${task.incidentId}`} />
          <DataPoint label="Risk" value={humanize(task.risk)} />
          <DataPoint label="Detected" value={formatDate(task.detectedAt || task.requestedAt)} />
        </div>
        <div className="mt-3 grid gap-3 sm:grid-cols-2">
          <DataPoint label="Event key" mono value={task.eventKey} />
          <DataPoint label="Runbook" mono value={`${task.runbookKey} v${task.runbookVersion}`} />
        </div>

        {task.failureReason && (
          <p className="mt-4 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm leading-6 text-rose-900">{task.failureReason}</p>
        )}

        {canDecide && (
          <div className="mt-6 flex flex-col gap-3 rounded-2xl border border-amber-200 bg-amber-50 p-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-3">
              <ShieldCheck className="mt-0.5 shrink-0 text-amber-800" size={20} />
              <div>
                <p className="text-sm font-semibold text-amber-950">Operator decision required</p>
                <p className="mt-1 text-xs leading-5 text-amber-800">Approval executes this reviewed runbook immediately. Reject records the reason and stops the task.</p>
              </div>
            </div>
            <div className="flex gap-2">
              <button className="inline-flex items-center gap-2 rounded-xl border border-rose-200 bg-white px-4 py-2.5 text-sm font-semibold text-rose-700 transition hover:bg-rose-50" onClick={() => onDecision('reject')} type="button">
                <XCircle size={16} /> Reject
              </button>
              <button className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-50" onClick={() => onDecision('cancel')} type="button">
                <Ban size={16} /> Cancel
              </button>
              <button className="inline-flex items-center gap-2 rounded-xl bg-emerald-800 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-900" onClick={() => onDecision('approve')} type="button">
                <Play size={16} fill="currentColor" /> Approve
              </button>
            </div>
          </div>
        )}
      </header>

      <div className="space-y-8 px-5 py-7 sm:px-7">
        <section>
          <SectionTitle description="Post-failure log, Prometheus metric, and cascading dependency risk analysis" icon={Sparkles} title="Root-cause &amp; risk diagnosis" />
          <DiagnosticPanel
            busy={diagnoseBusy}
            diagnosedAt={task.diagnosedAt}
            onDiagnose={onDiagnose}
            report={task.diagnosticReport}
            taskStatus={task.status}
          />
        </section>

        <section>
          <SectionTitle description="Recommendation plus allowlisted agent actions only." icon={Sparkles} title="Advisory" />
          <AdvisoryPanel
            advisory={advisory}
            agentBusy={agentBusy}
            canAct={canDecide}
            loading={advisoryLoading}
            onRunAgent={onRunAgent}
          />
          {(task.agentSummary || task.humanInterventions) && (
            <div className="mt-4 rounded-2xl border border-slate-200 bg-white p-5">
              <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-400">
                {task.agentActed ? 'Agent attempted allowlisted recovery' : 'Needs human review'}
              </p>
              {task.agentSummary && <p className="mt-3 text-sm leading-6 text-slate-800">{task.agentSummary}</p>}
              {task.humanInterventions && (
                <ul className="mt-3 list-disc space-y-1 pl-5 text-sm leading-6 text-slate-700">
                  {String(task.humanInterventions).split('\n').filter(Boolean).map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </section>

        <section>
          <SectionTitle description="Immutable plan selected before operator review" icon={CloudCog} title="Execution plan" />
          <div className="rounded-2xl border border-slate-200 bg-slate-50 p-5">
            <p className="text-sm leading-7 text-slate-700">{task.planningReason}</p>
            <div className="mt-4 flex flex-wrap gap-4 border-t border-slate-200 pt-4 font-mono text-[10px] uppercase tracking-[0.13em] text-slate-500">
              <span>Version {task.runbookVersion}</span>
              <span>Event {humanize(task.eventType)}</span>
              <span>Approval {task.approvalRequired ? 'Required' : 'Policy granted'}</span>
              <span>Attempts {task.executionAttemptCount ?? 0}</span>
            </div>
          </div>
          {task.beforeEvidence && (
            <div className="mt-3 rounded-2xl border border-slate-200 bg-white p-4">
              <p className="text-[10px] uppercase tracking-[0.16em] text-slate-400">Detection snapshot</p>
              <p className="mt-2 whitespace-pre-wrap break-words font-mono text-xs leading-6 text-slate-700">{task.beforeEvidence}</p>
            </div>
          )}
        </section>

        <section>
          <SectionTitle description="Every state change includes actor and timestamp" icon={Activity} title="Audit timeline" />
          <div className="space-y-0">
            {task.steps.map((step, index) => (
              <div className="relative grid grid-cols-[24px_1fr] gap-3 pb-5 last:pb-0" key={step.id}>
                {index < task.steps.length - 1 && <span className="absolute left-[11px] top-5 h-full w-px bg-slate-200" />}
                <span className={`relative z-10 mt-1 grid h-6 w-6 place-items-center rounded-full border-4 border-white ${step.toStatus === 'SUCCEEDED' ? 'bg-emerald-600' : step.toStatus === 'ESCALATED' || step.toStatus === 'FAILED' ? 'bg-rose-600' : 'bg-slate-800'}`}>
                  {step.toStatus === 'SUCCEEDED' ? <CheckCircle2 size={11} className="text-white" /> : <Circle size={7} fill="white" className="text-white" />}
                </span>
                <div className="rounded-2xl border border-slate-200 px-4 py-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="text-sm font-semibold text-slate-900">{humanize(step.toStatus)}</p>
                    <span className="font-mono text-[10px] uppercase tracking-[0.12em] text-slate-400">{formatDate(step.createdAt)}</span>
                  </div>
                  <p className="mt-1.5 text-xs leading-5 text-slate-600">{step.message}</p>
                  <p className="mt-2 font-mono text-[10px] text-slate-400">{step.actorType} · {step.actorId || 'system'}</p>
                </div>
              </div>
            ))}
          </div>
        </section>

        <section>
          <SectionTitle description="Independent health evidence after SSM execution" icon={TerminalSquare} title="Outcome verification" />
          <VerificationPanel loading={verificationLoading} verification={verification} />
        </section>

        {task.awsExecutionId && (
          <div className="flex items-center gap-3 rounded-2xl bg-slate-950 px-4 py-3 font-mono text-xs text-slate-300">
            <TerminalSquare className="shrink-0 text-emerald-400" size={16} />
            <span className="truncate">SSM command {task.awsExecutionId}</span>
          </div>
        )}
      </div>
    </article>
  );
}
