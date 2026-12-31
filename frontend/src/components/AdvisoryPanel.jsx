import { Sparkles } from 'lucide-react';

export default function AdvisoryPanel({ advisory, loading, unavailable, onRunAgent, agentBusy, canAct }) {
  if (loading) {
    return <div className="h-36 animate-pulse rounded-2xl border-2 border-[#111111] bg-[#f2ede2]" />;
  }

  if (unavailable || !advisory) {
    return (
      <p className="rounded-2xl border-2 border-dashed border-[#111111] bg-[#faf7f0] p-5 text-sm leading-6 text-[#3f3e3b]">
        Advisory is unavailable. Recovery still uses the deterministic runbook and operator approval.
      </p>
    );
  }

  return (
    <div className="nb-card overflow-hidden bg-[#e6d8ff]">
      <div className="nb-band flex items-center justify-between bg-[#c4a1ff] px-4 py-2.5">
        <div className="flex items-center gap-2.5">
          <span className="nb-icon-square h-8 w-8 bg-white text-[#111111]">
            <Sparkles size={15} strokeWidth={2.3} />
          </span>
          <span className="font-mono text-[11px] font-bold uppercase tracking-[0.14em] text-[#111111]">
            Advisory only
          </span>
        </div>
        {advisory.runbookKey && (
          <span className="rounded-md border-[1.5px] border-[#111111] bg-[#e7f48c] px-2 py-0.5 font-mono text-[10px] font-bold uppercase text-[#111111]">
            {advisory.runbookKey}
          </span>
        )}
      </div>

      <div className="p-5">
        <p className="font-mono text-[11px] font-semibold text-[#3f3e3b]">
          Cannot approve, execute, or change the target.{' '}
          {advisory.source === 'llm-summary'
            ? 'Summary prose polished by LLM.'
            : 'Recommendation from approved runbook map.'}
        </p>
        <p className="mt-3 text-sm leading-6 text-[#111111]">{advisory.summary}</p>
        <p className="mt-2.5 text-sm font-bold leading-6 text-[#111111]">{advisory.recommendation}</p>

        {canAct && (
          <button
            className="nb-btn mt-4 bg-[#e7f48c] px-4 py-2.5 text-sm text-[#111111]"
            disabled={agentBusy}
            onClick={onRunAgent}
            type="button"
          >
            {agentBusy ? 'Agent working…' : 'Run allowlisted agent'}
          </button>
        )}

        {!!advisory.cautions?.length && (
          <ul className="mt-4 list-disc space-y-1 border-t-2 border-[#111111]/20 pt-3 pl-5 text-xs leading-5 text-[#3f3e3b]">
            {advisory.cautions.map((caution) => <li key={caution}>{caution}</li>)}
          </ul>
        )}
      </div>
    </div>
  );
}
