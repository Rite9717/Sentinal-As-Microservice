export const ACTIVE_STATUSES = new Set([
  'WAITING_APPROVAL',
  'APPROVED',
  'EXECUTING',
  'VERIFYING',
]);

export function humanize(value) {
  if (!value) return 'Not available';
  return value
    .toLowerCase()
    .split('_')
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(' ');
}

export function formatDate(value) {
  if (!value) return 'Not recorded';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return 'Invalid timestamp';
  return new Intl.DateTimeFormat('en-IN', {
    day: '2-digit',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(date);
}

export function statusTone(status) {
  if (status === 'SUCCEEDED') return 'success';
  if (status === 'ESCALATED' || status === 'FAILED') return 'danger';
  if (status === 'WAITING_APPROVAL') return 'warning';
  if (status === 'CANCELLED') return 'neutral';
  return 'active';
}

export function summarizeTasks(tasks) {
  return tasks.reduce(
    (summary, task) => {
      summary.total += 1;
      if (task.status === 'WAITING_APPROVAL') summary.waiting += 1;
      if (task.status === 'EXECUTING' || task.status === 'VERIFYING') summary.running += 1;
      if (task.status === 'ESCALATED' || task.status === 'FAILED') summary.escalated += 1;
      return summary;
    },
    { total: 0, waiting: 0, running: 0, escalated: 0 },
  );
}
