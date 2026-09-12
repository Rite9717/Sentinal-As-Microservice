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
  if (status === 'WAITING_APPROVAL' || status === 'OPEN') return 'warning';
  if (status === 'REMEDIATING') return 'active';
  if (status === 'RESOLVED') return 'success';
  if (status === 'CANCELLED') return 'neutral';
  return 'active';
}

export function parseEvidence(value) {
  if (!value) return { raw: '', metrics: {} };
  const metrics = {};
  const pairs = String(value).matchAll(/([A-Za-z]+)=([^\s]+)/g);
  for (const [, key, metricValue] of pairs) {
    metrics[key] = metricValue;
  }
  return { raw: value, metrics };
}

export function metricLabel(key) {
  const labels = {
    cpu: 'CPU',
    cpuUsage: 'CPU',
    memory: 'Memory',
    memoryUsage: 'Memory',
    disk: 'Disk',
    diskUsage: 'Disk',
    service: 'Service',
    serviceName: 'Service',
    status: 'Service status',
    serviceStatus: 'Service status',
    consecutiveFailures: 'Consecutive failures',
    metricsValid: 'Metrics valid',
  };
  return labels[key] || humanize(key);
}

export function buildAdvisoryRequest(source = {}) {
  return {
    eventType: source.eventType || null,
    serviceName: source.serviceName || null,
    status: source.status || null,
    runbookKey: source.runbookKey || null,
    triggerReason: source.triggerReason || null,
    beforeEvidence: source.beforeEvidence || source.evidenceSnapshot || null,
    failureReason: source.failureReason || null,
    incidentId: source.incidentId ?? source.id ?? null,
    instanceId: source.instanceId ?? null,
  };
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
