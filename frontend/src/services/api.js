const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

async function request(path, { token, method = 'GET', body, signal } = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    method,
    signal,
    headers: {
      Accept: 'application/json',
      ...(body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    ...(body ? { body: JSON.stringify(body) } : {}),
  });

  const text = await response.text();
  let payload = null;
  if (text) {
    try {
      payload = JSON.parse(text);
    } catch {
      payload = text;
    }
  }

  if (!response.ok) {
    const message = typeof payload === 'object' && payload
      ? payload.message || payload.detail || payload.error
      : payload;
    throw new ApiError(message || `Request failed with status ${response.status}`, response.status);
  }
  return payload;
}

export function login(credentials, signal) {
  return request('/api/auth/login', { method: 'POST', body: credentials, signal });
}

export function register(account, signal) {
  return request('/api/auth/register', { method: 'POST', body: account, signal });
}

export function getAuthProviders(signal) {
  return request('/api/auth/providers', { signal });
}

export function exchangeGoogleCode(code, signal) {
  return request('/api/auth/oauth2/exchange', {
    method: 'POST',
    body: { code },
    signal,
  });
}

export function googleLoginUrl() {
  return `${API_BASE_URL}/oauth2/authorization/google`;
}

export function listInstances(token, signal) {
  return request('/api/instances', { token, signal });
}

export function registerInstance(token, instance) {
  return request('/api/instances', { token, method: 'POST', body: instance });
}

export function startIamSetup(token, instanceId) {
  return request(`/api/instances/${instanceId}/iam/setup-started`, { token, method: 'POST' });
}

export function saveIamRole(token, instanceId, role) {
  return request(`/api/instances/${instanceId}/iam/role`, { token, method: 'POST', body: role });
}

export function verifyIamRole(token, instanceId) {
  return request(`/api/instances/${instanceId}/iam/verify`, { token, method: 'POST' });
}

export function saveMonitoringConfig(token, instanceId, config) {
  return request(`/api/instances/${instanceId}/monitoring/config`, { token, method: 'POST', body: config });
}

export function verifyMonitoring(token, instanceId) {
  return request(`/api/instances/${instanceId}/monitoring/verify`, { token, method: 'POST' });
}

export function getLatestMetrics(token, instanceId, signal) {
  return request(`/api/metrics/instances/${instanceId}/latest`, { token, signal });
}

export function collectMetrics(token, instanceId) {
  return request(`/api/metrics/instances/${instanceId}/collect`, { token, method: 'POST' });
}

export function provisionDemoInstance(token) {
  return request('/api/instances/demo', { token, method: 'POST' });
}

export function stressInstance(token, instanceId) {
  return request(`/api/metrics/instances/${instanceId}/stress`, { token, method: 'POST' });
}

export function listIncidents(token, status, signal) {
  const query = status && status !== 'ALL' ? `?status=${encodeURIComponent(status)}` : '';
  return request(`/api/incidents${query}`, { token, signal });
}

export function getIncident(token, incidentId, signal) {
  return request(`/api/incidents/${incidentId}`, { token, signal });
}

export function getAdvisory(token, context, signal) {
  return request('/api/ai/advisory', { token, method: 'POST', body: context, signal });
}

export function runAgent(token, body) {
  return request('/api/ai/agent/run', { token, method: 'POST', body });
}

export function actAgent(token, body) {
  return request('/api/ai/agent/act', { token, method: 'POST', body });
}

export function listTasks(token, status, signal) {
  const query = status && status !== 'ALL' ? `?status=${encodeURIComponent(status)}` : '';
  return request(`/api/remediations/tasks${query}`, { token, signal });
}

export function getTask(token, taskId, signal) {
  return request(`/api/remediations/tasks/${taskId}`, { token, signal });
}

export function getVerification(token, taskId, signal) {
  return request(`/api/remediations/tasks/${taskId}/verification`, { token, signal });
}

export function approveTask(token, taskId, message) {
  return request(`/api/remediations/tasks/${taskId}/approve`, {
    token,
    method: 'POST',
    body: { message },
  });
}

export function rejectTask(token, taskId, message) {
  return request(`/api/remediations/tasks/${taskId}/reject`, {
    token,
    method: 'POST',
    body: { message },
  });
}

export function cancelTask(token, taskId, message) {
  return request(`/api/remediations/tasks/${taskId}/cancel`, {
    token,
    method: 'POST',
    body: { message },
  });
}

export function diagnoseTask(token, taskId) {
  return request(`/api/remediations/tasks/${taskId}/diagnose`, {
    token,
    method: 'POST',
  });
}
