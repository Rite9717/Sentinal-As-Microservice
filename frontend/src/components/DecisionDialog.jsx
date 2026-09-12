import { useEffect, useRef, useState } from 'react';
import { AlertTriangle, Check, X } from 'lucide-react';

export default function DecisionDialog({ mode, task, busy, onClose, onConfirm }) {
  const [message, setMessage] = useState('');
  const textareaRef = useRef(null);
  const approving = mode === 'approve';
  const rejecting = mode === 'reject';
  const title = approving ? 'Approve and execute' : rejecting ? 'Reject remediation' : 'Cancel remediation';
  const confirmLabel = approving ? 'Approve runbook' : rejecting ? 'Reject task' : 'Cancel task';
  const warning = approving
    ? 'Approval immediately dispatches the reviewed runbook through AWS Systems Manager. Sentinal will verify service health after execution.'
    : rejecting
      ? 'Rejection records your reason and ends this task as cancelled. The runbook will not execute.'
      : 'Cancellation prevents this pending runbook from executing. The reason is retained in the immutable task timeline.';
  const placeholder = approving
    ? 'What evidence did you review before approving?'
    : rejecting
      ? 'Why should this runbook not execute?'
      : 'Why should this remediation not continue?';

  useEffect(() => {
    textareaRef.current?.focus();
  }, []);

  function submit(event) {
    event.preventDefault();
    const trimmed = message.trim();
    if (!trimmed || busy) return;
    onConfirm(trimmed);
  }

  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-slate-950/30 px-4 backdrop-blur-sm" role="presentation">
      <section
        aria-labelledby="decision-title"
        aria-modal="true"
        className="w-full max-w-lg overflow-hidden rounded-[28px] border border-white/70 bg-[#fbfcf8] shadow-[0_28px_80px_rgba(15,23,42,0.25)]"
        role="dialog"
      >
        <div className="flex items-start justify-between border-b border-slate-200 px-6 py-5">
          <div className="flex gap-3">
            <span className={`grid h-10 w-10 shrink-0 place-items-center rounded-2xl ${approving ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'}`}>
              {approving ? <Check size={19} /> : <AlertTriangle size={19} />}
            </span>
            <div>
              <h2 id="decision-title" className="text-lg font-semibold text-slate-950">
                {title}
              </h2>
              <p className="mt-1 text-sm text-slate-500">Task #{task.id} · {task.serviceName}</p>
            </div>
          </div>
          <button aria-label="Close dialog" className="rounded-full p-2 text-slate-500 transition hover:bg-slate-100 hover:text-slate-900" disabled={busy} onClick={onClose} type="button">
            <X size={18} />
          </button>
        </div>

        <form className="space-y-5 p-6" onSubmit={submit}>
          <div className={`rounded-2xl border p-4 text-sm leading-6 ${approving ? 'border-amber-200 bg-amber-50 text-amber-950' : 'border-slate-200 bg-slate-50 text-slate-700'}`}>
            {warning}
          </div>

          <label className="block">
            <span className="mb-2 block text-xs font-semibold uppercase tracking-[0.16em] text-slate-500">Operator reason</span>
            <textarea
              ref={textareaRef}
              className="min-h-28 w-full resize-none rounded-2xl border border-slate-300 bg-white px-4 py-3 text-sm leading-6 text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-emerald-600 focus:ring-4 focus:ring-emerald-100"
              maxLength={1000}
              onChange={(event) => setMessage(event.target.value)}
              placeholder={placeholder}
              value={message}
            />
            <span className="mt-1.5 block text-right font-mono text-[10px] text-slate-400">{message.length}/1000</span>
          </label>

          <div className="flex justify-end gap-3">
            <button className="rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-100 disabled:opacity-50" disabled={busy} onClick={onClose} type="button">
              Go back
            </button>
            <button
              className={`rounded-xl px-5 py-2.5 text-sm font-semibold text-white transition disabled:cursor-not-allowed disabled:opacity-40 ${approving ? 'bg-emerald-800 hover:bg-emerald-900' : 'bg-rose-700 hover:bg-rose-800'}`}
              disabled={!message.trim() || busy}
              type="submit"
            >
              {busy ? 'Processing...' : confirmLabel}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
