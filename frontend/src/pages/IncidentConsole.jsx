import { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  FileClock,
  LogOut,
  RefreshCw,
  Server,
  ServerCog,
  ShieldCheck,
  Wrench,
} from 'lucide-react';
import AdvisoryPanel from '../components/AdvisoryPanel.jsx';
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
    <div className="min-h-screen bg-[#f2f4ee] text-slate-950">
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-emerald-900/10 bg-emerald-950 px-4 py-5 text-white lg:flex">
        <div className="flex items-center gap-3 px-2">
          <span className="grid h-11 w-11 place-items-center rounded-2xl bg-emerald-400 text-emerald-950"><ServerCog size={22} /></span>
          <div>
            <p className="text-lg font-semibold tracking-tight">Sentinal</p>
            <p className="font-mono text-[9px] uppercase tracking-[0.22em] text-emerald-300">Operator console</p>
          </div>
        </div>
        <nav className="mt-10 space-y-2" aria-label="Primary navigation">
          <button className="flex w-full items-center gap-3 rounded-2xl bg-white/10 px-4 py-3 text-left text-sm font-semibold text-white" type="button">
            <Activity size={18} /> Incidents
          </button>
          <button className="flex w-full items-center gap-3 rounded-2xl px-4 py-3 text-left text-sm text-emerald-100/70 transition hover:bg-white/5 hover:text-white" onClick={() => onNavigate?.('remediations')} type="button">
            <Wrench size={18} /> Remediations
          </button>
          <button className="flex w-full items-center gap-3 rounded-2xl px-4 py-3 text-left text-sm text-emerald-100/70 transition hover:bg-white/5 hover:text-white" onClick={() => onNavigate?.('instances')} type="button">
            <Server size={18} /> Instances
          </button>
        </nav>
        <div className="mt-auto rounded-2xl border border-emerald-800 bg-emerald-900/50 p-4">
          <div className="flex items-center gap-3">
            <span className="grid h-9 w-9 place-items-center rounded-full bg-emerald-200 text-sm font-bold uppercase text-emerald-950">{session.firstName?.[0] || session.email?.[0] || 'O'}</span>
            <div className="min-w-0">
              <p className="truncate text-sm font-semibold">{session.firstName || 'Operator'}</p>
              <p className="truncate text-[10px] text-emerald-200/60">{session.email}</p>
            </div>
          </div>
          <button className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl border border-emerald-700 px-3 py-2 text-xs font-semibold text-emerald-100 transition hover:bg-emerald-800" onClick={onLogout} type="button">
            <LogOut size={14} /> End session
          </button>
        </div>
      </aside>

      <main className="min-h-screen lg:pl-64">
        <header className="sticky top-0 z-20 border-b border-slate-200/80 bg-[#f2f4ee]/90 px-4 py-4 backdrop-blur-xl sm:px-6 lg:px-8">
          <div className="mx-auto flex max-w-[1500px] items-center justify-between gap-4">
            <div>
              <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-emerald-800">Detection evidence</p>
              <h1 className="text-lg font-semibold tracking-tight sm:text-xl">Incident records</h1>
            </div>
            <div className="flex items-center gap-2">
              <span className="hidden rounded-xl bg-amber-50 px-3 py-2 font-mono text-[10px] uppercase tracking-[0.14em] text-amber-800 sm:inline">{openCount} active</span>
              <button aria-label="Refresh incidents" className="grid h-10 w-10 place-items-center rounded-xl border border-slate-300 bg-white text-slate-600" onClick={() => setRefreshRevision((current) => current + 1)} type="button">
                <RefreshCw className={loading ? 'animate-spin' : ''} size={17} />
              </button>
              <button aria-label="End session" className="grid h-10 w-10 place-items-center rounded-xl border border-slate-300 bg-white text-slate-600 lg:hidden" onClick={onLogout} type="button"><LogOut size={17} /></button>
            </div>
          </div>
        </header>

        <div className="mx-auto max-w-[1500px] px-4 py-6 sm:px-6 lg:px-8">
          {error && (
            <div className="mb-5 flex items-start justify-between gap-4 rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-900" role="alert">
              <span className="flex items-start gap-2"><AlertTriangle className="mt-0.5 shrink-0" size={16} /> {error}</span>
              <button className="font-semibold" onClick={() => setError('')} type="button">Dismiss</button>
            </div>
          )}

          <section className="grid items-start gap-5 xl:grid-cols-[360px_minmax(0,1fr)]">
            <div className="overflow-hidden rounded-[26px] border border-slate-200 bg-white">
              <div className="border-b border-slate-200 p-4">
                <div className="flex items-center justify-between">
                  <h2 className="font-semibold text-slate-950">Incident queue</h2>
                  <ShieldCheck className="text-emerald-700" size={18} />
                </div>
                <select className="mt-4 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm" onChange={(event) => setFilter(event.target.value)} value={filter}>
                  {FILTERS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </div>
              <div className="max-h-[calc(100vh-250px)] min-h-80 overflow-y-auto">
                {loading && !incidents.length ? (
                  <div className="grid min-h-64 place-items-center"><RefreshCw className="animate-spin text-emerald-700" size={22} /></div>
                ) : !incidents.length ? (
                  <p className="p-6 text-sm leading-6 text-slate-500">No incidents yet. Monitoring creates one after three consecutive service failures.</p>
                ) : incidents.map((incident) => (
                  <button
                    className={`w-full border-b border-slate-100 px-4 py-4 text-left transition hover:bg-slate-50 ${selectedId === incident.id ? 'bg-emerald-50' : ''}`}
                    key={incident.id}
                    onClick={() => setSelectedId(incident.id)}
                    type="button"
                  >
                    <div className="flex items-center justify-between gap-3">
                      <p className="font-semibold text-slate-950">{incident.serviceName}</p>
                      <StatusBadge compact status={incident.status} />
                    </div>
                    <p className="mt-1 font-mono text-[10px] text-slate-400">Incident #{incident.id} · instance #{incident.instanceId}</p>
                    <p className="mt-2 line-clamp-2 text-xs leading-5 text-slate-500">{incident.triggerReason}</p>
                  </button>
                ))}
              </div>
            </div>

            {detailLoading && !selected ? (
              <div className="h-[640px] animate-pulse rounded-[28px] bg-white" />
            ) : !selected ? (
              <div className="grid min-h-[640px] place-items-center rounded-[28px] border border-slate-200 bg-white px-8 text-center">
                <div>
                  <span className="mx-auto grid h-14 w-14 place-items-center rounded-2xl bg-emerald-50 text-emerald-800"><FileClock size={25} /></span>
                  <h2 className="mt-5 text-xl font-semibold">Select an incident</h2>
                  <p className="mt-2 max-w-sm text-sm leading-6 text-slate-500">Review the detection snapshot and the linked remediation task.</p>
                </div>
              </div>
            ) : (
              <article className="overflow-hidden rounded-[28px] border border-slate-200 bg-white">
                <header className="border-b border-slate-200 px-6 py-6">
                  <div className="flex flex-wrap items-start justify-between gap-4">
                    <div>
                      <p className="font-mono text-[10px] uppercase tracking-[0.18em] text-slate-400">Incident #{selected.id}</p>
                      <h2 className="mt-2 text-2xl font-semibold tracking-tight">Unhealthy {selected.serviceName}</h2>
                      <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">{selected.triggerReason}</p>
                    </div>
                    <StatusBadge status={selected.status} />
                  </div>
                  <div className="mt-6 grid gap-3 sm:grid-cols-2">
                    <div className="rounded-2xl border border-slate-200 px-4 py-3">
                      <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-400">Event key</p>
                      <p className="mt-1 break-all font-mono text-xs">{selected.eventKey}</p>
                    </div>
                    <div className="rounded-2xl border border-slate-200 px-4 py-3">
                      <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-400">Detected</p>
                      <p className="mt-1 text-sm">{formatDate(selected.detectedAt)}</p>
                    </div>
                  </div>
                </header>
                <div className="space-y-6 px-6 py-7">
                  <section>
                    <h3 className="font-semibold text-slate-950">Detection snapshot</h3>
                    <div className="mt-3 grid gap-3 sm:grid-cols-3">
                      {['cpu', 'memory', 'disk'].map((key) => (
                        <div className="rounded-2xl border border-slate-200 px-4 py-3" key={key}>
                          <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-400">{humanize(key)}</p>
                          <p className="mt-1 font-mono text-lg">{evidence.metrics[key] || '—'}</p>
                        </div>
                      ))}
                    </div>
                    <pre className="mt-3 whitespace-pre-wrap break-words rounded-2xl bg-slate-950 p-4 font-mono text-xs leading-6 text-slate-200">{selected.evidenceSnapshot || 'No snapshot was stored.'}</pre>
                  </section>
                  <section>
                    <h3 className="font-semibold text-slate-950">Advisory</h3>
                    <div className="mt-3">
                      <AdvisoryPanel advisory={advisory} loading={advisoryLoading} />
                    </div>
                  </section>
                  <section className="rounded-2xl border border-slate-200 bg-slate-50 p-5">
                    <p className="text-[10px] font-semibold uppercase tracking-[0.16em] text-slate-400">Linked remediation</p>
                    <p className="mt-2 text-sm text-slate-700">
                      {selected.remediationTaskId
                        ? `Task #${selected.remediationTaskId} was opened from this incident.`
                        : 'No remediation task is linked yet.'}
                    </p>
                    {selected.remediationTaskId && (
                      <button className="mt-4 inline-flex items-center gap-2 rounded-xl bg-emerald-800 px-4 py-2.5 text-sm font-semibold text-white" onClick={() => onNavigate?.('remediations', { taskId: selected.remediationTaskId })} type="button">
                        <Wrench size={16} /> Open remediations
                      </button>
                    )}
                  </section>
                </div>
              </article>
            )}
          </section>
        </div>
      </main>
    </div>
  );
}
