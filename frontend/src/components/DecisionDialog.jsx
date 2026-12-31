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
    <div className="fixed inset-0 z-50 grid place-items-center bg-[#111111]/45 px-4" role="presentation">
      <section
        aria-labelledby="decision-title"
        aria-modal="true"
        className="nb-card-lg w-full max-w-lg overflow-hidden bg-[#faf7f0]"
        role="dialog"
      >
        <div className={`nb-band flex items-start justify-between px-6 py-4 ${approving ? 'bg-[#b9f5c9]' : 'bg-[#ffadad]'}`}>
          <div className="flex gap-3">
            <span className="nb-icon-square h-10 w-10 shrink-0 bg-white text-[#111111]">
              {approving ? <Check size={19} strokeWidth={2.4} /> : <AlertTriangle size={19} strokeWidth={2.4} />}
            </span>
            <div>
              <h2 className="font-display text-lg font-bold text-[#111111]" id="decision-title">
                {title}
              </h2>
              <p className="mt-0.5 font-mono text-xs font-semibold text-[#3f3e3b]">
                Task #{task.id} · {task.serviceName}
              </p>
            </div>
          </div>
          <button
            aria-label="Close dialog"
            className="nb-btn h-8 w-8 bg-white text-[#111111]"
            disabled={busy}
            onClick={onClose}
            type="button"
          >
            <X size={16} strokeWidth={2.4} />
          </button>
        </div>

        <form className="space-y-5 p-6" onSubmit={submit}>
          <div className={`rounded-xl border-2 border-[#111111] p-4 text-sm font-medium leading-6 text-[#111111] ${approving ? 'bg-[#f3f9c6]' : 'bg-white'}`}>
            {warning}
          </div>

          <label className="block">
            <span className="mb-2 block font-mono text-[11px] font-bold uppercase tracking-[0.14em] text-[#3f3e3b]">
              Operator reason
            </span>
            <textarea
              className="nb-input min-h-28 resize-none px-4 py-3 text-sm leading-6"
              maxLength={1000}
              onChange={(event) => setMessage(event.target.value)}
              placeholder={placeholder}
              ref={textareaRef}
              value={message}
            />
            <span className="mt-1.5 block text-right font-mono text-[10px] text-[#615f59]">
              {message.length}/1000
            </span>
          </label>

          <div className="flex justify-end gap-3">
            <button className="nb-btn bg-white px-4 py-2.5 text-sm text-[#111111]" disabled={busy} onClick={onClose} type="button">
              Go back
            </button>
            <button
              className={`nb-btn px-5 py-2.5 text-sm text-[#111111] ${approving ? 'bg-[#b9f5c9]' : 'bg-[#ffadad]'}`}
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
