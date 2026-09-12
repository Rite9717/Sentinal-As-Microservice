import { describe, expect, it } from 'vitest';
import { buildAdvisoryRequest, humanize, parseEvidence, statusTone, summarizeTasks } from './formatters.js';

describe('remediation formatters', () => {
  it('humanizes backend enum values', () => {
    expect(humanize('WAITING_APPROVAL')).toBe('Waiting Approval');
  });

  it('assigns operational status tones', () => {
    expect(statusTone('SUCCEEDED')).toBe('success');
    expect(statusTone('ESCALATED')).toBe('danger');
    expect(statusTone('VERIFYING')).toBe('active');
    expect(statusTone('OPEN')).toBe('warning');
    expect(statusTone('REMEDIATING')).toBe('active');
    expect(statusTone('RESOLVED')).toBe('success');
  });

  it('parses recovery evidence snapshots', () => {
    expect(parseEvidence('cpu=81.0 memory=72.0 service=nginx status=UNHEALTHY').metrics).toMatchObject({
      cpu: '81.0',
      memory: '72.0',
      service: 'nginx',
      status: 'UNHEALTHY',
    });
  });

  it('builds an advisory payload from a task or incident', () => {
    expect(buildAdvisoryRequest({
      id: 11,
      incidentId: 11,
      instanceId: 3,
      eventType: 'SERVICE_UNHEALTHY',
      serviceName: 'nginx',
      status: 'WAITING_APPROVAL',
      runbookKey: 'RESTART_SYSTEMD_SERVICE',
      evidenceSnapshot: 'cpu=81.0',
    })).toMatchObject({
      eventType: 'SERVICE_UNHEALTHY',
      serviceName: 'nginx',
      runbookKey: 'RESTART_SYSTEMD_SERVICE',
      beforeEvidence: 'cpu=81.0',
      incidentId: 11,
      instanceId: 3,
    });
  });

  it('summarizes the operator queue', () => {
    expect(summarizeTasks([
      { status: 'WAITING_APPROVAL' },
      { status: 'VERIFYING' },
      { status: 'ESCALATED' },
    ])).toEqual({ total: 3, waiting: 1, running: 1, escalated: 1 });
  });
});
