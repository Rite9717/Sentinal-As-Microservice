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
    <div className="rounded-xl border-2 border-[#111111] bg-white px-4 py-3 shadow-[2px_2px_0_#111111]">
      <p className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#615f59]">{label}</p>
      <p className={`mt-1 break-words text-sm font-bold text-[#111111] ${mono ? 'font-mono text-xs' : ''}`}>
        {value || 'Not available'}
      </p>
    </div>
  );
}

function SectionTitle({ icon: Icon, title, description, accent = 'bg-[#e7f48c]' }) {
  return (
    <div className="mb-4 flex items-start gap-3">
      <span className={`nb-icon-square h-9 w-9 shrink-0 text-[#111111] ${accent}`}>
        <Icon size={17} strokeWidth={2.3} />
      </span>
      <div>
        <h3 className="font-display text-base font-bold text-[#111111]">{title}</h3>
        {description && <p className="mt-0.5 text-xs text-[#615f59]">{description}</p>}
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
    <div className="overflow-hidden rounded-xl border-2 border-[#111111] bg-white">
      <table className="w-full text-left text-sm">
        <thead className="border-b-2 border-[#111111] bg-[#f2ede2] font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#111111]">
          <tr>
            <th className="px-4 py-2.5">Signal</th>
            <th className="px-4 py-2.5">Before</th>
            <th className="px-4 py-2.5">After</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((key) => (
            <tr className="border-t border-[#111111]/20" key={key}>
              <td className="px-4 py-2.5 font-medium text-[#3f3e3b]">{metricLabel(key)}</td>
              <td className="px-4 py-2.5 font-mono text-xs font-bold text-[#111111]">{before.metrics[key] || '—'}</td>
              <td className="px-4 py-2.5 font-mono text-xs font-bold text-[#111111]">{after.metrics[key] || '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function VerificationPanel({ verification, loading }) {
  if (loading) {
    return <div className="h-36 animate-pulse rounded-2xl border-2 border-[#111111] bg-[#f2ede2]" />;
  }
  if (!verification) {
    return (
      <p className="rounded-2xl border-2 border-dashed border-[#111111] bg-[#faf7f0] p-5 text-sm leading-6 text-[#3f3e3b]">
        Verification evidence appears after AWS Systems Manager finishes the command.
      </p>
    );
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
        <DataPoint label="Command exit" mono value={verification.commandResponseCode == null ? null : String(verification.commandResponseCode)} />
      </div>
      <MetricCompare afterEvidence={verification.afterEvidence} beforeEvidence={verification.beforeEvidence} />
      <div className="rounded-xl border-2 border-[#111111] bg-[#f2ede2] p-4">
        <p className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#3f3e3b]">Before evidence</p>
        <p className="mt-2 whitespace-pre-wrap break-words font-mono text-xs leading-6 text-[#111111]">
          {verification.beforeEvidence || 'No pre-remediation snapshot was stored.'}
        </p>
      </div>
      <div className="rounded-xl border-2 border-[#111111] bg-[#111111] p-4 font-mono text-xs leading-6 text-[#b9f5c9]">
        <p className="text-[10px] font-bold uppercase tracking-[0.16em] text-[#e7f48c]">SSM output and after evidence</p>
        <p className="mt-2 whitespace-pre-wrap break-words">
          {verification.afterEvidence || 'No post-execution evidence captured yet.'}
        </p>
      </div>
      {verification.failureReason && (
        <p className="rounded-xl border-2 border-[#111111] bg-[#ffe3e3] p-4 text-sm font-medium leading-6 text-[#111111]">
          {verification.failureReason}
        </p>
      )}
      <div className="flex flex-wrap gap-x-6 gap-y-2 font-mono text-[10px] font-bold uppercase tracking-[0.12em] text-[#615f59]">
        <span>Polls {verification.attemptCount}</span>
        <span>Deadline {formatDate(verification.deadlineAt)}</span>
        <span>Checked {formatDate(verification.lastCheckedAt)}</span>
        <span>Verified {formatDate(verification.verifiedAt)}</span>
      </div>
    </div>
  );
}

export default function TaskDetail({
  task,
  verification,
  loading,
  verificationLoading,
  advisory,
  advisoryLoading,
  onDecision,
  onRunAgent,
  agentBusy,
  onDiagnose,
  diagnoseBusy,
}) {
  if (loading && !task) {
    return <div className="nb-card-lg h-[640px] animate-pulse bg-[#f2ede2]" />;
  }
  if (!task) {
    return (
      <div className="nb-card-lg grid min-h-[600px] place-items-center bg-white px-8 text-center">
        <div>
          <span className="nb-icon-square mx-auto h-14 w-14 bg-[#e7f48c] text-[#111111]">
            <FileClock size={25} strokeWidth={2.2} />
          </span>
          <h2 className="mt-5 font-display text-2xl font-bold text-[#111111]">Select a remediation task</h2>
          <p className="mt-2 max-w-sm text-sm leading-6 text-[#3f3e3b]">
            Review the trigger, deterministic runbook, audit trail, and verification evidence before taking action.
          </p>
        </div>
      </div>
    );
  }

  const canDecide = task.status === 'WAITING_APPROVAL';

  return (
    <article className="nb-card-lg overflow-hidden bg-white">
      <div className="nb-band flex flex-wrap items-center justify-between gap-2 bg-[#c4a1ff] px-5 py-3 sm:px-7">
        <span className="font-mono text-[11px] font-bold uppercase tracking-[0.16em] text-[#111111]">
          Remediation task #{task.id} · {task.runbookKey}
        </span>
        <StatusBadge status={task.status} />
      </div>

      <header className="border-b-[2.5px] border-[#111111] bg-[#faf7f0] px-5 py-6 sm:px-7">
        <div>
          <h2 className="font-display text-2xl font-bold tracking-tight text-[#111111] sm:text-3xl">
            Recover {task.serviceName}
          </h2>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-[#3f3e3b]">{task.triggerReason}</p>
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
          <p className="mt-4 rounded-xl border-2 border-[#111111] bg-[#ffe3e3] p-4 text-sm font-medium leading-6 text-[#111111] shadow-[3px_3px_0_#111111]">
            {task.failureReason}
          </p>
        )}

        {canDecide && (
          <div className="mt-6 flex flex-col gap-4 rounded-2xl border-[2.5px] border-[#111111] bg-[#e7f48c] p-4 shadow-[4px_4px_0_#111111] sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-3">
              <span className="nb-icon-square h-9 w-9 shrink-0 bg-white text-[#111111]">
                <ShieldCheck size={18} strokeWidth={2.3} />
              </span>
              <div>
                <p className="font-display text-sm font-bold text-[#111111]">Operator decision required</p>
                <p className="mt-1 text-xs leading-5 text-[#3f3e3b]">
                  Approval executes this reviewed runbook immediately. Reject records the reason and stops the task.
                </p>
              </div>
            </div>
            <div className="flex flex-wrap gap-2">
              <button className="nb-btn bg-[#ffadad] px-4 py-2 text-sm text-[#111111]" onClick={() => onDecision('reject')} type="button">
                <XCircle size={15} strokeWidth={2.3} /> Reject
              </button>
              <button className="nb-btn bg-white px-4 py-2 text-sm text-[#111111]" onClick={() => onDecision('cancel')} type="button">
                <Ban size={15} strokeWidth={2.3} /> Cancel
              </button>
              <button className="nb-btn bg-[#b9f5c9] px-4 py-2 text-sm text-[#111111]" onClick={() => onDecision('approve')} type="button">
                <Play fill="currentColor" size={14} /> Approve
              </button>
            </div>
          </div>
        )}
      </header>

      <div className="space-y-8 px-5 py-7 sm:px-7">
        <section>
          <SectionTitle
            accent="bg-[#b9f5c9]"
            description="Post-failure log, Prometheus metric, and cascading dependency risk analysis"
            icon={Sparkles}
            title="Root-cause & risk diagnosis"
          />
          <DiagnosticPanel
            busy={diagnoseBusy}
            diagnosedAt={task.diagnosedAt}
            onDiagnose={onDiagnose}
            report={task.diagnosticReport}
            taskStatus={task.status}
          />
        </section>

        <section>
          <SectionTitle
            accent="bg-[#c4a1ff]"
            description="Recommendation plus allowlisted agent actions only."
            icon={Sparkles}
            title="Advisory"
          />
          <AdvisoryPanel
            advisory={advisory}
            agentBusy={agentBusy}
            canAct={canDecide}
            loading={advisoryLoading}
            onRunAgent={onRunAgent}
          />
          {(task.agentSummary || task.humanInterventions) && (
            <div className="nb-card mt-4 bg-[#faf7f0] p-5">
              <p className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#3f3e3b]">
                {task.agentActed ? 'Agent attempted allowlisted recovery' : 'Needs human review'}
              </p>
              {task.agentSummary && <p className="mt-2.5 text-sm leading-6 text-[#111111]">{task.agentSummary}</p>}
              {task.humanInterventions && (
                <ul className="mt-3 list-disc space-y-1 pl-5 text-sm leading-6 text-[#3f3e3b]">
                  {String(task.humanInterventions).split('\n').filter(Boolean).map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </section>

        <section>
          <SectionTitle
            accent="bg-[#e7f48c]"
            description="Immutable plan selected before operator review"
            icon={CloudCog}
            title="Execution plan"
          />
          <div className="rounded-2xl border-2 border-[#111111] bg-[#f2ede2] p-5">
            <p className="text-sm leading-7 text-[#111111]">{task.planningReason}</p>
            <div className="mt-4 flex flex-wrap gap-4 border-t-2 border-[#111111]/20 pt-3.5 font-mono text-[10px] font-bold uppercase tracking-[0.13em] text-[#3f3e3b]">
              <span>Version {task.runbookVersion}</span>
              <span>Event {humanize(task.eventType)}</span>
              <span>Approval {task.approvalRequired ? 'Required' : 'Policy granted'}</span>
              <span>Attempts {task.executionAttemptCount ?? 0}</span>
            </div>
          </div>
          {task.beforeEvidence && (
            <div className="mt-3 rounded-xl border-2 border-[#111111] bg-white p-4">
              <p className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#615f59]">Detection snapshot</p>
              <p className="mt-2 whitespace-pre-wrap break-words font-mono text-xs leading-6 text-[#111111]">
                {task.beforeEvidence}
              </p>
            </div>
          )}
        </section>

        <section>
          <SectionTitle
            accent="bg-[#b9f5c9]"
            description="Every state change includes actor and timestamp"
            icon={Activity}
            title="Audit timeline"
          />
          <div className="space-y-0">
            {task.steps.map((step, index) => (
              <div className="relative grid grid-cols-[24px_1fr] gap-3 pb-4 last:pb-0" key={step.id}>
                {index < task.steps.length - 1 && <span className="absolute left-[11px] top-5 h-full w-[2px] bg-[#111111]" />}
                <span
                  className={`relative z-10 mt-1.5 grid h-6 w-6 place-items-center rounded-full border-2 border-[#111111] ${
                    step.toStatus === 'SUCCEEDED'
                      ? 'bg-[#b9f5c9]'
                      : step.toStatus === 'ESCALATED' || step.toStatus === 'FAILED'
                        ? 'bg-[#ffadad]'
                        : 'bg-[#e7f48c]'
                  }`}
                >
                  {step.toStatus === 'SUCCEEDED' ? (
                    <CheckCircle2 className="text-[#111111]" size={12} strokeWidth={2.5} />
                  ) : (
                    <Circle className="text-[#111111]" fill="#111111" size={7} />
                  )}
                </span>
                <div className="rounded-xl border-2 border-[#111111] bg-white px-4 py-3 shadow-[2px_2px_0_#111111]">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="font-display text-sm font-bold text-[#111111]">{humanize(step.toStatus)}</p>
                    <span className="font-mono text-[10px] font-bold uppercase tracking-[0.12em] text-[#615f59]">
                      {formatDate(step.createdAt)}
                    </span>
                  </div>
                  <p className="mt-1.5 text-xs leading-5 text-[#3f3e3b]">{step.message}</p>
                  <p className="mt-2 font-mono text-[10px] font-bold text-[#615f59]">
                    {step.actorType} · {step.actorId || 'system'}
                  </p>
                </div>
              </div>
            ))}
          </div>
        </section>

        <section>
          <SectionTitle
            accent="bg-[#c4a1ff]"
            description="Independent health evidence after SSM execution"
            icon={TerminalSquare}
            title="Outcome verification"
          />
          <VerificationPanel loading={verificationLoading} verification={verification} />
        </section>

        {task.awsExecutionId && (
          <div className="flex items-center gap-3 rounded-xl border-2 border-[#111111] bg-[#111111] px-4 py-3 font-mono text-xs text-[#e7f48c]">
            <TerminalSquare className="shrink-0" size={16} />
            <span className="truncate">SSM command {task.awsExecutionId}</span>
          </div>
        )}
      </div>
    </article>
  );
}
