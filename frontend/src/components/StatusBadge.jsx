import { Activity, CheckCircle2, CircleAlert, Clock3, MinusCircle } from 'lucide-react';
import { humanize, statusTone } from '../lib/formatters.js';

const tones = {
  success: 'bg-[#b9f5c9] text-[#111111]',
  danger: 'bg-[#ffadad] text-[#111111]',
  warning: 'bg-[#e7f48c] text-[#111111]',
  neutral: 'bg-[#f2ede2] text-[#3f3e3b]',
  active: 'bg-[#c4a1ff] text-[#111111]',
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
    <span
      className={`nb-chip font-bold uppercase tracking-[0.11em] ${tones[tone]} ${
        compact ? 'px-2.5 py-1 text-[9px]' : 'px-3 py-1 text-[10px]'
      }`}
    >
      <Icon size={compact ? 11 : 12} strokeWidth={2.4} />
      {humanize(status)}
    </span>
  );
}
