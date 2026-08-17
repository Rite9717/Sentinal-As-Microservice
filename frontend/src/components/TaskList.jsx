import { ChevronRight, ServerCog } from 'lucide-react';
import { formatDate, humanize } from '../lib/formatters.js';
import StatusBadge from './StatusBadge.jsx';

export default function TaskList({ tasks, selectedId, loading, onSelect }) {
  if (loading && tasks.length === 0) {
    return (
      <div className="space-y-3 p-3">
        {[1, 2, 3].map((item) => (
          <div className="h-36 animate-pulse rounded-2xl bg-slate-100" key={item} />
        ))}
      </div>
    );
  }

  if (tasks.length === 0) {
    return (
      <div className="grid min-h-80 place-items-center px-8 text-center">
        <div>
          <span className="mx-auto grid h-12 w-12 place-items-center rounded-2xl bg-slate-100 text-slate-500">
            <ServerCog size={22} />
          </span>
          <h3 className="mt-4 font-semibold text-slate-900">No remediation tasks</h3>
          <p className="mt-2 max-w-xs text-sm leading-6 text-slate-500">No tasks match this filter. The queue updates automatically when monitoring raises an event.</p>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-2 p-2">
      {tasks.map((task) => {
        const selected = task.id === selectedId;
        return (
          <button
            className={`w-full rounded-2xl border p-4 text-left transition duration-200 ${selected ? 'border-emerald-700 bg-emerald-950 text-white shadow-[0_14px_34px_rgba(6,78,59,0.18)]' : 'border-transparent bg-white text-slate-900 hover:-translate-y-0.5 hover:border-slate-200 hover:shadow-sm'}`}
            key={task.id}
            onClick={() => onSelect(task.id)}
            type="button"
          >
            <div className="flex items-start justify-between gap-3">
              <StatusBadge compact status={task.status} />
              <ChevronRight className={selected ? 'text-emerald-200' : 'text-slate-300'} size={17} />
            </div>
            <p className={`mt-4 font-mono text-[10px] uppercase tracking-[0.16em] ${selected ? 'text-emerald-200' : 'text-slate-400'}`}>Task #{task.id} · Instance {task.instanceId}</p>
            <h3 className="mt-1.5 text-base font-semibold">{task.serviceName}</h3>
            <p className={`mt-1 line-clamp-2 text-xs leading-5 ${selected ? 'text-emerald-100/80' : 'text-slate-500'}`}>{task.triggerReason}</p>
            <div className={`mt-4 flex items-center justify-between border-t pt-3 font-mono text-[10px] uppercase tracking-[0.12em] ${selected ? 'border-emerald-800 text-emerald-200' : 'border-slate-100 text-slate-400'}`}>
              <span>{humanize(task.risk)} risk</span>
              <span>{formatDate(task.updatedAt)}</span>
            </div>
          </button>
        );
      })}
    </div>
  );
}
