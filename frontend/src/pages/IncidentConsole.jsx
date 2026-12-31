import { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  FileClock,
  RefreshCw,
  ShieldCheck,
  Wrench,
} from 'lucide-react';
import AdvisoryPanel from '../components/AdvisoryPanel.jsx';
import ConsoleShell from '../components/ConsoleShell.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import { buildAdvisoryRequest, formatDate, humanize, parseEvidence } from '../lib/formatters.js';
import { ApiError, getAdvisory, getIncident, listIncidents } from '../services/api.js';

const FILTERS = [
  ['ALL', 'All incidents'],
  ['OPEN', 'Open'],
  ['REMEDIATING', 'Remediating'],
  ['RESOLVED', 'Resolved'],
  ['ESCALATED', 'Escalated'],
  ['CANCELLED', 'Cancelled'],
];

export default function IncidentConsole({ session, onLogout, onNavigate }) {
  const [incidents, setIncidents] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [selected, setSelected] = useState(null);
  const [filter, setFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [error, setError] = useState('');
  const [refreshRevision, setRefreshRevision] = useState(0);
  const [advisory, setAdvisory] = useState(null);
  const [advisoryLoading, setAdvisoryLoading] = useState(false);

  const openCount = useMemo(
    () => incidents.filter((incident) => incident.status === 'OPEN' || incident.status === 'REMEDIATING').length,
    [incidents],
  );

  function handleRequestError(requestError) {
    if (requestError instanceof ApiError && requestError.status === 401) {
      onLogout();
      return;
    }
    if (requestError.name !== 'AbortError') {
      setError(requestError.message || 'The incident console could not complete the request.');
    }
  }

  useEffect(() => {
    let disposed = false;
    async function refresh() {
      setLoading(true);
      try {
        const result = await listIncidents(session.token, filter);
        if (disposed) return;
        const next = Array.isArray(result) ? result : [];
        setIncidents(next);
        setSelectedId((current) => {
          if (current && next.some((incident) => incident.id === current)) return current;
          return next[0]?.id ?? null;
        });
        setError('');
      } catch (requestError) {
        if (!disposed) handleRequestError(requestError);
      } finally {
        if (!disposed) setLoading(false);
      }
    }
    refresh();
    return () => {
      disposed = true;
    };
  }, [filter, refreshRevision, session.token]);

  useEffect(() => {
    if (!selectedId) {
      setSelected(null);
      return undefined;
    }
    let disposed = false;
    async function load() {
      setDetailLoading(true);
      try {
        const incident = await getIncident(session.token, selectedId);
        if (!disposed) setSelected(incident);
      } catch (requestError) {
        if (!disposed) handleRequestError(requestError);
      } finally {
        if (!disposed) setDetailLoading(false);
      }
    }
    load();
    return () => {
      disposed = true;
    };
  }, [selectedId, session.token]);

  useEffect(() => {
    if (!selected) {
      setAdvisory(null);
      return undefined;
    }
    let disposed = false;
    async function loadAdvisory() {
      setAdvisoryLoading(true);
      try {
        const next = await getAdvisory(session.token, buildAdvisoryRequest({
          ...selected,
          incidentId: selected.id,
          runbookKey: 'RESTART_SYSTEMD_SERVICE',
        }));
        if (!disposed) setAdvisory(next);
      } catch {
        if (!disposed) setAdvisory(null);
      } finally {
        if (!disposed) setAdvisoryLoading(false);
      }
    }
    loadAdvisory();
    return () => {
      disposed = true;
    };
  }, [selected, session.token]);

  const evidence = parseEvidence(selected?.evidenceSnapshot);

  return (
    <ConsoleShell
      activeScreen="incidents"
      eyebrow="Detection evidence"
      headerActions={(
        <>
          <span className="hidden rounded-lg border-2 border-[#111111] bg-[#e7f48c] px-3 py-2 font-mono text-[10px] font-bold uppercase tracking-[0.12em] text-[#111111] sm:inline">
            {openCount} active
          </span>
          <button
            aria-label="Refresh incidents"
            className="nb-btn h-10 w-10 bg-white text-[#111111]"
            onClick={() => setRefreshRevision((current) => current + 1)}
            type="button"
          >
            <RefreshCw className={loading ? 'animate-spin' : ''} size={17} strokeWidth={2.2} />
          </button>
        </>
      )}
      onLogout={onLogout}
      onNavigate={onNavigate}
      session={session}
      title="Incident records"
    >
      {error && (
        <div className="mb-5 flex items-start justify-between gap-4 rounded-xl border-2 border-[#111111] bg-[#ffe3e3] px-4 py-3 text-sm font-medium text-[#111111] shadow-[3px_3px_0_#111111]" role="alert">
          <span className="flex items-start gap-2">
            <AlertTriangle className="mt-0.5 shrink-0" size={16} strokeWidth={2.3} />
            {error}
          </span>
          <button className="font-mono text-xs font-bold uppercase underline" onClick={() => setError('')} type="button">
            Dismiss
          </button>
        </div>
      )}

      <section className="grid items-start gap-6 xl:grid-cols-[360px_minmax(0,1fr)]">
        <div className="nb-card-lg overflow-hidden bg-white xl:sticky xl:top-24">
          <div className="nb-band bg-[#f2ede2] p-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-[#111111]">Incident queue</h2>
              <span className="nb-icon-square h-8 w-8 bg-[#b9f5c9]">
                <ShieldCheck size={16} strokeWidth={2.3} />
              </span>
            </div>
            <select
              className="nb-input mt-3.5 px-3 py-2 text-sm font-medium"
              onChange={(event) => setFilter(event.target.value)}
              value={filter}
            >
              {FILTERS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </div>
          <div className="max-h-[calc(100vh-260px)] min-h-80 space-y-2.5 overflow-y-auto bg-[#faf7f0] p-3">
            {loading && !incidents.length ? (
              <div className="grid min-h-64 place-items-center">
                <RefreshCw className="animate-spin text-[#111111]" size={22} />
              </div>
            ) : !incidents.length ? (
              <p className="p-4 text-sm leading-6 text-[#615f59]">
                No incidents yet. Monitoring creates one after three consecutive service failures.
              </p>
            ) : (
              incidents.map((incident) => {
                const active = selectedId === incident.id;
                return (
                  <button
                    className={`w-full rounded-2xl border-2 border-[#111111] p-4 text-left transition ${
                      active
                        ? 'bg-[#b9f5c9] shadow-[4px_4px_0_#111111]'
                        : 'bg-white hover:-translate-x-0.5 hover:-translate-y-0.5 hover:shadow-[3px_3px_0_#111111]'
                    }`}
                    key={incident.id}
                    onClick={() => setSelectedId(incident.id)}
                    type="button"
                  >
                    <div className="flex items-center justify-between gap-2.5">
                      <p className="font-display font-bold text-[#111111]">{incident.serviceName}</p>
                      <StatusBadge compact status={incident.status} />
                    </div>
                    <p className="mt-1.5 font-mono text-[10px] font-bold text-[#3f3e3b]">
                      Incident #{incident.id} · instance #{incident.instanceId}
                    </p>
                    <p className="mt-1.5 line-clamp-2 text-xs leading-5 text-[#3f3e3b]">{incident.triggerReason}</p>
                  </button>
                );
              })
            )}
          </div>
        </div>

        {detailLoading && !selected ? (
          <div className="nb-card-lg h-[640px] animate-pulse bg-[#f2ede2]" />
        ) : !selected ? (
          <div className="nb-card-lg grid min-h-[600px] place-items-center bg-white px-8 text-center">
            <div>
              <span className="nb-icon-square mx-auto h-14 w-14 bg-[#b9f5c9] text-[#111111]">
                <FileClock size={25} strokeWidth={2.2} />
              </span>
              <h2 className="mt-5 font-display text-2xl font-bold text-[#111111]">Select an incident</h2>
              <p className="mt-2 max-w-sm text-sm leading-6 text-[#3f3e3b]">
                Review the detection snapshot and the linked remediation task.
              </p>
            </div>
          </div>
        ) : (
          <article className="nb-card-lg overflow-hidden bg-white">
            <div className="nb-band flex flex-wrap items-center justify-between gap-2 bg-[#b9f5c9] px-6 py-3">
              <span className="font-mono text-[11px] font-bold uppercase tracking-[0.16em] text-[#111111]">
                Incident #{selected.id} · Instance #{selected.instanceId}
              </span>
              <StatusBadge status={selected.status} />
            </div>

            <header className="border-b-[2.5px] border-[#111111] bg-[#faf7f0] px-6 py-6">
              <div>
                <h2 className="font-display text-2xl font-bold tracking-tight text-[#111111] sm:text-3xl">
                  Unhealthy {selected.serviceName}
                </h2>
                <p className="mt-2 max-w-2xl text-sm leading-6 text-[#3f3e3b]">{selected.triggerReason}</p>
              </div>
              <div className="mt-6 grid gap-3 sm:grid-cols-2">
                <div className="rounded-xl border-2 border-[#111111] bg-white px-4 py-3 shadow-[2px_2px_0_#111111]">
                  <p className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#615f59]">Event key</p>
                  <p className="mt-1 break-all font-mono text-xs font-bold text-[#111111]">{selected.eventKey}</p>
                </div>
                <div className="rounded-xl border-2 border-[#111111] bg-white px-4 py-3 shadow-[2px_2px_0_#111111]">
                  <p className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#615f59]">Detected</p>
                  <p className="mt-1 text-sm font-bold text-[#111111]">{formatDate(selected.detectedAt)}</p>
                </div>
              </div>
            </header>

            <div className="space-y-7 px-6 py-7">
              <section>
                <h3 className="font-display text-base font-bold text-[#111111]">Detection snapshot</h3>
                <div className="mt-3 grid gap-3 sm:grid-cols-3">
                  {['cpu', 'memory', 'disk'].map((key) => (
                    <div className="rounded-xl border-2 border-[#111111] bg-[#f2ede2] px-4 py-3 shadow-[2px_2px_0_#111111]" key={key}>
                      <p className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#3f3e3b]">
                        {humanize(key)}
                      </p>
                      <p className="mt-1 font-mono text-lg font-bold text-[#111111]">{evidence.metrics[key] || '—'}</p>
                    </div>
                  ))}
                </div>
                <pre className="mt-3 whitespace-pre-wrap break-words rounded-xl border-2 border-[#111111] bg-[#111111] p-4 font-mono text-xs leading-6 text-[#b9f5c9]">
                  {selected.evidenceSnapshot || 'No snapshot was stored.'}
                </pre>
              </section>

              <section>
                <h3 className="font-display text-base font-bold text-[#111111]">Advisory</h3>
                <div className="mt-3">
                  <AdvisoryPanel advisory={advisory} loading={advisoryLoading} />
                </div>
              </section>

              <section className="nb-card bg-[#f3f9c6] p-5">
                <p className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#3f3e3b]">
                  Linked remediation
                </p>
                <p className="mt-2 text-sm font-medium text-[#111111]">
                  {selected.remediationTaskId
                    ? `Task #${selected.remediationTaskId} was opened from this incident.`
                    : 'No remediation task is linked yet.'}
                </p>
                {selected.remediationTaskId && (
                  <button
                    className="nb-btn mt-4 bg-[#c4a1ff] px-4 py-2.5 text-sm text-[#111111]"
                    onClick={() => onNavigate?.('remediations', { taskId: selected.remediationTaskId })}
                    type="button"
                  >
                    <Wrench size={16} strokeWidth={2.2} /> Open remediations
                  </button>
                )}
              </section>
            </div>
          </article>
        )}
      </section>
    </ConsoleShell>
  );
}
