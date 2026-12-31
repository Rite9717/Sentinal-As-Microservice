import { ChevronRight, ServerCog } from 'lucide-react';
import { formatDate, humanize } from '../lib/formatters.js';
import StatusBadge from './StatusBadge.jsx';

export default function TaskList({ tasks, selectedId, loading, onSelect }) {
  if (loading && tasks.length === 0) {
    return (
      <div className="space-y-3 p-3">
        {[1, 2, 3].map((item) => (
          <div className="h-36 animate-pulse rounded-2xl border-2 border-[#111111] bg-[#f2ede2]" key={item} />
        ))}
      </div>
    );
  }

  if (tasks.length === 0) {
    return (
      <div className="grid min-h-80 place-items-center px-8 text-center">
        <div>
          <span className="nb-icon-square mx-auto h-12 w-12 bg-[#f2ede2] text-[#111111]">
            <ServerCog size={22} strokeWidth={2.2} />
          </span>
          <h3 className="mt-4 font-display font-bold text-[#111111]">No remediation tasks</h3>
          <p className="mt-2 max-w-xs text-sm leading-6 text-[#615f59]">
            No tasks match this filter. The queue updates automatically when monitoring raises an event.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-2.5 p-3">
      {tasks.map((task) => {
        const selected = task.id === selectedId;
        return (
          <button
            className={`w-full rounded-2xl border-2 border-[#111111] p-4 text-left transition ${
              selected
                ? 'bg-[#c4a1ff] shadow-[4px_4px_0_#111111]'
                : 'bg-white hover:-translate-x-0.5 hover:-translate-y-0.5 hover:bg-[#faf7f0] hover:shadow-[3px_3px_0_#111111]'
            }`}
            key={task.id}
            onClick={() => onSelect(task.id)}
            type="button"
          >
            <div className="flex items-start justify-between gap-3">
              <StatusBadge compact status={task.status} />
              <ChevronRight className="text-[#111111]" size={17} strokeWidth={2.4} />
            </div>
            <p className="mt-3.5 font-mono text-[10px] font-bold uppercase tracking-[0.15em] text-[#3f3e3b]">
              Task #{task.id} · Instance {task.instanceId}
            </p>
            <h3 className="mt-1 font-display text-base font-bold text-[#111111]">{task.serviceName}</h3>
            <p className="mt-1 line-clamp-2 text-xs leading-5 text-[#3f3e3b]">{task.triggerReason}</p>
            <div className="mt-3.5 flex items-center justify-between border-t-2 border-[#111111]/15 pt-2.5 font-mono text-[10px] font-bold uppercase tracking-[0.1em] text-[#3f3e3b]">
              <span>{humanize(task.risk)} risk</span>
              <span>{formatDate(task.updatedAt)}</span>
            </div>
          </button>
        );
      })}
    </div>
  );
}
