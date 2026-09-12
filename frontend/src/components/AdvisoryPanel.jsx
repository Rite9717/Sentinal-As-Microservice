import { Sparkles } from 'lucide-react';

export default function AdvisoryPanel({ advisory, loading, unavailable, onRunAgent, agentBusy, canAct }) {
  if (loading) {
    return <div className="h-36 animate-pulse rounded-2xl bg-slate-100" />;
  }

  if (unavailable || !advisory) {
    return (
      <p className="rounded-2xl border border-dashed border-slate-300 p-5 text-sm leading-6 text-slate-500">
        Advisory is unavailable. Recovery still uses the deterministic runbook and operator approval.
      </p>
    );
  }

  return (
    <div className="rounded-2xl border border-indigo-100 bg-indigo-50/70 p-5">
      <div className="flex items-start gap-3">
        <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-indigo-950 text-white">
          <Sparkles size={16} />
        </span>
        <div>
          <p className="text-sm font-semibold text-indigo-950">Advisory only</p>
          <p className="mt-1 text-xs leading-5 text-indigo-800">
            This cannot approve, execute, or change the target. {advisory.source === 'llm-summary' ? 'Summary prose was polished by an LLM.' : 'Recommendation comes from the approved runbook map.'}
          </p>
        </div>
      </div>
      <p className="mt-4 text-sm leading-6 text-slate-800">{advisory.summary}</p>
      <p className="mt-3 text-sm font-medium leading-6 text-slate-950">{advisory.recommendation}</p>
      {advisory.runbookKey && (
        <p className="mt-3 font-mono text-[10px] uppercase tracking-[0.14em] text-indigo-700">Runbook {advisory.runbookKey}</p>
      )}
      {canAct && (
        <button
          className="mt-4 inline-flex items-center gap-2 rounded-xl bg-indigo-950 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-60"
          disabled={agentBusy}
          onClick={onRunAgent}
          type="button"
        >
          {agentBusy ? 'Agent working…' : 'Run allowlisted agent'}
        </button>
      )}
      {!!advisory.cautions?.length && (
        <ul className="mt-3 list-disc space-y-1 pl-5 text-xs leading-5 text-indigo-900/80">
          {advisory.cautions.map((caution) => <li key={caution}>{caution}</li>)}
        </ul>
      )}
    </div>
  );
}
