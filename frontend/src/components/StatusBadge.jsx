import { Activity, CheckCircle2, CircleAlert, Clock3, MinusCircle } from 'lucide-react';
import { humanize, statusTone } from '../lib/formatters.js';

const tones = {
  success: 'border-emerald-200 bg-emerald-50 text-emerald-800',
  danger: 'border-rose-200 bg-rose-50 text-rose-800',
  warning: 'border-amber-200 bg-amber-50 text-amber-800',
  neutral: 'border-stone-200 bg-stone-100 text-stone-600',
  active: 'border-sky-200 bg-sky-50 text-sky-800',
};

const icons = {
  success: CheckCircle2,
  danger: CircleAlert,
  warning: Clock3,
  neutral: MinusCircle,
  active: Activity,
};

export default function StatusBadge({ status, compact = false }) {
  const tone = statusTone(status);
  const Icon = icons[tone];

  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full border font-mono font-medium uppercase tracking-[0.12em] ${tones[tone]} ${compact ? 'px-2 py-1 text-[9px]' : 'px-2.5 py-1.5 text-[10px]'}`}>
      <Icon size={compact ? 11 : 12} strokeWidth={2} />
      {humanize(status)}
    </span>
  );
}
