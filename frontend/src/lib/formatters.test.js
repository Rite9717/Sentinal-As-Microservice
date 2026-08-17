import { describe, expect, it } from 'vitest';
import { humanize, statusTone, summarizeTasks } from './formatters.js';

describe('remediation formatters', () => {
  it('humanizes backend enum values', () => {
    expect(humanize('WAITING_APPROVAL')).toBe('Waiting Approval');
  });

  it('assigns operational status tones', () => {
    expect(statusTone('SUCCEEDED')).toBe('success');
    expect(statusTone('ESCALATED')).toBe('danger');
    expect(statusTone('VERIFYING')).toBe('active');
  });

  it('summarizes the operator queue', () => {
    expect(summarizeTasks([
      { status: 'WAITING_APPROVAL' },
      { status: 'VERIFYING' },
      { status: 'ESCALATED' },
    ])).toEqual({ total: 3, waiting: 1, running: 1, escalated: 1 });
  });
});
