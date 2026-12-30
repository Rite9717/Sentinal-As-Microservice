import { useEffect, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  ArrowUpRight,
  CheckCircle2,
  CircleDot,
  CloudCog,
  Cpu,
  Database,
  Flame,
  Gauge,
  HardDrive,
  KeyRound,
  LogOut,
  MemoryStick,
  Plus,
  RefreshCw,
  Server,
  ServerCog,
  ShieldCheck,
  Sparkles,
  Wrench,
} from 'lucide-react';
import InstanceOnboardingWizard from '../components/InstanceOnboardingWizard.jsx';
import { ApiError, collectMetrics, getLatestMetrics, listInstances, provisionDemoInstance, stressInstance } from '../services/api.js';

const READY = 'READY_FOR_MONITORING';

function statusTone(state) {
  if (state === 'UP') return 'bg-emerald-100 text-emerald-800';
  if (state === 'SUSPECT') return 'bg-amber-100 text-amber-900';
  if (state === 'QUARANTINED' || state === 'TERMINATED') return 'bg-rose-100 text-rose-900';
  return 'bg-slate-100 text-slate-600';
}

function onboardingProgress(state) {
  if (state === READY) return 100;
  if (state === 'MONITORING_SUBMITTED' || state === 'IAM_ROLE_VERIFIED') return 72;
  if (state === 'IAM_ROLE_SUBMITTED' || state === 'IAM_SETUP_PENDING') return 42;
  return 18;
}

function formatTime(value) {
  if (!value) return 'Not collected';
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value));
}

function MetricCard({ icon: Icon, label, value, threshold, suffix = '%' }) {
  const available = typeof value === 'number' && Number.isFinite(value);
  const shown = available ? Math.round(value * 10) / 10 : null;
  const percent = available ? Math.max(0, Math.min(100, value)) : 0;
  const elevated = available && value >= threshold;

  return (
    <article className="rounded-2xl border border-slate-200 bg-white p-5 shadow-[0_12px_35px_rgba(15,23,42,0.04)]">
      <div className="flex items-center justify-between">
        <span className="grid h-10 w-10 place-items-center rounded-xl bg-slate-100 text-slate-700"><Icon size={18} /></span>
        <span className={`rounded-full px-2 py-1 font-mono text-[8px] uppercase tracking-[0.15em] ${elevated ? 'bg-rose-100 text-rose-800' : available ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-500'}`}>
          {elevated ? 'Elevated' : available ? 'Live' : 'Unavailable'}
        </span>
      </div>
      <p className="mt-5 text-xs font-semibold text-slate-500">{label}</p>
      <p className="mt-1 text-3xl font-semibold tracking-tight">{available ? `${shown}${suffix}` : '--'}</p>
      <div className="mt-4 h-1.5 overflow-hidden rounded-full bg-slate-100">
        <div className={`h-full rounded-full transition-[width] duration-500 ${elevated ? 'bg-rose-500' : 'bg-emerald-600'}`} style={{ width: `${percent}%` }} />
      </div>
      <p className="mt-2 font-mono text-[8px] uppercase tracking-[0.14em] text-slate-400">Alert threshold {threshold}%</p>
    </article>
  );
}

function SummaryCard({ icon: Icon, label, value, dark = false }) {
  return (
    <div className={`rounded-2xl border p-4 ${dark ? 'border-emerald-950 bg-emerald-950 text-white' : 'border-slate-200 bg-white text-slate-950'}`}>
      <div className="flex items-center justify-between">
        <p className="text-[10px] font-semibold uppercase tracking-[0.14em] opacity-55">{label}</p>
        <Icon size={16} className="opacity-65" />
      </div>
      <p className="mt-3 text-3xl font-semibold tracking-tight">{value}</p>
    </div>
  );
}

export default function InstanceConsole({ session, onLogout, onNavigate }) {
  const [instances, setInstances] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [metrics, setMetrics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [metricsLoading, setMetricsLoading] = useState(false);
  const [collecting, setCollecting] = useState(false);
  const [error, setError] = useState('');
  const [wizardInstance, setWizardInstance] = useState(undefined);
  const [wizardOpen, setWizardOpen] = useState(false);
  const [wizardWalkthrough, setWizardWalkthrough] = useState(false);
  const [demoBusy, setDemoBusy] = useState(false);
  const [stressBusy, setStressBusy] = useState(false);
  const [stressResult, setStressResult] = useState(null);

  const selected = instances.find((instance) => instance.id === selectedId) || null;
  const readyCount = instances.filter((instance) => instance.onboardingState === READY).length;
  const healthyCount = instances.filter((instance) => instance.state === 'UP').length;

  function handleError(requestError) {
    if (requestError instanceof ApiError && requestError.status === 401) {
      onLogout();
      return;
    }
    if (requestError.name !== 'AbortError') {
      setError(requestError.message || 'Sentinal could not complete this request.');
    }
  }

  useEffect(() => {
    const controller = new AbortController();
    let timer;
    let disposed = false;

    async function refresh(silent = false) {
      if (!silent) setLoading(true);
      try {
        const response = await listInstances(session.token, controller.signal);
        if (disposed) return;
        const next = Array.isArray(response) ? response : [];
        setInstances(next);
        setSelectedId((current) => current && next.some((item) => item.id === current) ? current : next[0]?.id ?? null);
        setError('');
      } catch (requestError) {
        if (!disposed) handleError(requestError);
      } finally {
        if (!disposed) {
          setLoading(false);
          timer = window.setTimeout(() => refresh(true), 15000);
        }
      }
    }

    refresh();
    return () => {
      disposed = true;
      controller.abort();
      window.clearTimeout(timer);
    };
  }, [session.token]);

  useEffect(() => {
    if (!selected || selected.onboardingState !== READY) {
      setMetrics(null);
      setMetricsLoading(false);
      return undefined;
    }

    let disposed = false;
    let timer;

    async function refreshLatest(silent = false) {
      if (!silent) setMetricsLoading(true);
      try {
        const response = await getLatestMetrics(session.token, selected.id);
        if (!disposed) setMetrics(response);
      } catch (requestError) {
        if (!disposed && requestError.status === 404) setMetrics(null);
        if (!disposed && requestError.status !== 404) handleError(requestError);
      } finally {
        if (!disposed) {
          setMetricsLoading(false);
          timer = window.setTimeout(() => refreshLatest(true), 10000);
        }
      }
    }

    refreshLatest();
    return () => {
      disposed = true;
      window.clearTimeout(timer);
    };
  }, [selected?.id, selected?.onboardingState, session.token]);

  function openNewInstance() {
    setWizardWalkthrough(false);
    setWizardInstance(null);
    setWizardOpen(true);
  }

  function openRegistrationWalkthrough() {
    setWizardWalkthrough(true);
    setWizardInstance(null);
    setWizardOpen(true);
  }

  function resumeOnboarding(instance) {
    setWizardWalkthrough(/^(i-demo|i-0d0)/.test(instance?.instanceId || ''));
    setWizardInstance(instance);
    setWizardOpen(true);
  }

  function saveInstance(next) {
    setInstances((current) => {
      const exists = current.some((item) => item.id === next.id);
      return exists ? current.map((item) => item.id === next.id ? next : item) : [next, ...current];
    });
    setSelectedId(next.id);
  }

  async function collectNow() {
    if (!selected || collecting) return;
    setCollecting(true);
    setError('');
    try {
      setMetrics(await collectMetrics(session.token, selected.id));
    } catch (requestError) {
      handleError(requestError);
    } finally {
      setCollecting(false);
    }
  }

  async function loadDemoInstance() {
    if (demoBusy) return;
    setDemoBusy(true);
    setError('');
    setStressResult(null);
    try {
      const demo = await provisionDemoInstance(session.token);
      saveInstance(demo);
      try {
        setMetrics(await collectMetrics(session.token, demo.id));
      } catch {
        setMetrics(null);
      }
    } catch (requestError) {
      handleError(requestError);
    } finally {
      setDemoBusy(false);
    }
  }

  async function simulateStress() {
    if (!selected || stressBusy) return;
    setStressBusy(true);
    setError('');
    try {
      const result = await stressInstance(session.token, selected.id);
      if (result?.metrics) setMetrics(result.metrics);
      setStressResult(result);
    } catch (requestError) {
      handleError(requestError);
    } finally {
      setStressBusy(false);
    }
  }

  return (
    <div className="min-h-screen bg-[#f2f4ee] text-slate-950">
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-emerald-900/10 bg-emerald-950 px-4 py-5 text-white lg:flex">
        <div className="flex items-center gap-3 px-2">
          <span className="grid h-11 w-11 place-items-center rounded-2xl bg-emerald-400 text-emerald-950"><ServerCog size={22} /></span>
          <div>
            <p className="text-lg font-semibold tracking-tight">Sentinal</p>
            <p className="font-mono text-[9px] uppercase tracking-[0.22em] text-emerald-300">Infrastructure control</p>
          </div>
        </div>

        <nav className="mt-10 space-y-2" aria-label="Primary navigation">
          <button className="flex w-full items-center gap-3 rounded-2xl bg-white/10 px-4 py-3 text-left text-sm font-semibold text-white" type="button"><Server size={18} /> Instances</button>
          <button className="flex w-full items-center gap-3 rounded-2xl px-4 py-3 text-left text-sm text-emerald-100/70 transition hover:bg-white/5 hover:text-white" onClick={() => onNavigate('remediations')} type="button"><Wrench size={18} /> Remediations</button>
          <button className="flex w-full items-center gap-3 rounded-2xl px-4 py-3 text-left text-sm text-emerald-100/70 transition hover:bg-white/5 hover:text-white" onClick={() => onNavigate('incidents')} type="button"><Activity size={18} /> Incidents</button>
        </nav>

        <div className="mt-auto rounded-2xl border border-emerald-800 bg-emerald-900/50 p-4">
          <div className="flex items-center gap-3">
            <span className="grid h-9 w-9 place-items-center rounded-full bg-emerald-200 text-sm font-bold uppercase text-emerald-950">{session.firstName?.[0] || session.email?.[0] || 'O'}</span>
            <div className="min-w-0"><p className="truncate text-sm font-semibold">{session.firstName || 'Operator'}</p><p className="truncate text-[10px] text-emerald-200/60">{session.email}</p></div>
          </div>
          <button className="mt-4 flex w-full items-center justify-center gap-2 rounded-xl border border-emerald-700 px-3 py-2 text-xs font-semibold text-emerald-100 transition hover:bg-emerald-800" onClick={onLogout} type="button"><LogOut size={14} /> End session</button>
        </div>
      </aside>

      <main className="min-h-screen lg:pl-64">
        <header className="sticky top-0 z-20 border-b border-slate-200/80 bg-[#f2f4ee]/90 px-4 py-4 backdrop-blur-xl sm:px-6 lg:px-8">
          <div className="mx-auto flex max-w-[1500px] items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              <span className="grid h-10 w-10 place-items-center rounded-2xl bg-emerald-950 text-white lg:hidden"><ServerCog size={19} /></span>
              <div><p className="font-mono text-[9px] uppercase tracking-[0.2em] text-emerald-800">Asset registry</p><h1 className="text-lg font-semibold tracking-tight sm:text-xl">Instance monitoring</h1></div>
            </div>
            <div className="flex items-center gap-2">
              <button className="hidden rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-xs font-semibold text-slate-700 sm:block lg:hidden" onClick={() => onNavigate('incidents')} type="button">Incidents</button>
              <button className="hidden rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-xs font-semibold text-slate-700 sm:block lg:hidden" onClick={() => onNavigate('remediations')} type="button">Remediations</button>
              <button className="flex items-center gap-2 rounded-xl border border-emerald-800 bg-white px-3.5 py-2.5 text-xs font-semibold text-emerald-950" onClick={openRegistrationWalkthrough} type="button"><KeyRound size={15} /> <span className="hidden lg:inline">Walk through registration</span><span className="lg:hidden">Walkthrough</span></button>
              <button className="flex items-center gap-2 rounded-xl border border-emerald-800 bg-white px-3.5 py-2.5 text-xs font-semibold text-emerald-950" disabled={demoBusy} onClick={loadDemoInstance} type="button"><Sparkles size={15} /> <span className="hidden sm:inline">{demoBusy ? 'Loading demo…' : 'Load demo instance'}</span></button>
              <button className="flex items-center gap-2 rounded-xl bg-emerald-950 px-3.5 py-2.5 text-xs font-semibold text-white" onClick={openNewInstance} type="button"><Plus size={15} /> <span className="hidden sm:inline">Register instance</span></button>
              <button aria-label="End session" className="grid h-10 w-10 place-items-center rounded-xl border border-slate-300 bg-white text-slate-600 lg:hidden" onClick={onLogout} type="button"><LogOut size={17} /></button>
            </div>
          </div>
        </header>

        <div className="mx-auto max-w-[1500px] px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
          {error && <div className="mb-5 flex items-start justify-between gap-4 rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-900" role="alert"><span className="flex gap-2"><AlertTriangle className="mt-0.5 shrink-0" size={16} />{error}</span><button className="font-semibold" onClick={() => setError('')} type="button">Dismiss</button></div>}

          <section className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <SummaryCard dark icon={Database} label="Registered" value={instances.length} />
            <SummaryCard icon={ShieldCheck} label="Monitoring ready" value={readyCount} />
            <SummaryCard icon={CheckCircle2} label="Healthy" value={healthyCount} />
            <SummaryCard icon={CloudCog} label="Onboarding" value={Math.max(0, instances.length - readyCount)} />
          </section>

          {loading && !instances.length ? (
            <div className="mt-6 grid min-h-96 place-items-center rounded-[28px] border border-slate-200 bg-white"><RefreshCw className="animate-spin text-emerald-700" size={24} /></div>
          ) : !instances.length ? (
            <section className="mt-6 overflow-hidden rounded-[30px] bg-emerald-950 p-7 text-white sm:p-10">
              <div className="max-w-2xl">
                <span className="grid h-12 w-12 place-items-center rounded-2xl bg-emerald-400 text-emerald-950"><Server size={22} /></span>
                <h2 className="mt-7 text-3xl font-semibold tracking-tight">Connect your first workload</h2>
                <p className="mt-3 max-w-xl text-sm leading-7 text-emerald-100/65">Load the interview demo instance to show a healthy nginx host, then press Stress to replay three failures, an incident, and the allowlisted restart task. Or register a real EC2 when you have AWS access.</p>
                <div className="mt-7 flex flex-wrap gap-3">
                  <button className="flex items-center gap-2 rounded-xl bg-white px-5 py-3 text-sm font-semibold text-emerald-950" onClick={openRegistrationWalkthrough} type="button"><KeyRound size={17} /> Walk through registration</button>
                  <button className="flex items-center gap-2 rounded-xl border border-white/30 px-5 py-3 text-sm font-semibold text-white disabled:opacity-60" disabled={demoBusy} onClick={loadDemoInstance} type="button"><Sparkles size={17} /> {demoBusy ? 'Loading demo…' : 'Skip to ready demo'}</button>
                  <button className="flex items-center gap-2 rounded-xl border border-white/30 px-5 py-3 text-sm font-semibold text-white" onClick={openNewInstance} type="button"><Plus size={17} /> Real AWS setup</button>
                </div>
              </div>
            </section>
          ) : (
            <section className="mt-6 grid items-start gap-5 xl:grid-cols-[340px_minmax(0,1fr)]">
              <div className="overflow-hidden rounded-[26px] border border-slate-200 bg-white shadow-[0_14px_44px_rgba(15,23,42,0.05)] xl:sticky xl:top-24">
                <div className="border-b border-slate-200 p-4"><h2 className="font-semibold">Registered instances</h2><p className="mt-1 text-xs text-slate-500">Select a workload to inspect</p></div>
                <div className="max-h-[calc(100vh-220px)] space-y-2 overflow-y-auto p-3">
                  {instances.map((instance) => (
                    <button className={`w-full rounded-2xl border p-4 text-left transition ${selectedId === instance.id ? 'border-emerald-700 bg-emerald-50' : 'border-transparent bg-slate-50 hover:border-slate-200'}`} key={instance.id} onClick={() => setSelectedId(instance.id)} type="button">
                      <div className="flex items-start justify-between gap-3"><div className="min-w-0"><p className="truncate text-sm font-semibold">{instance.name}</p><p className="mt-1 truncate font-mono text-[9px] text-slate-500">{instance.instanceId}</p></div><span className={`rounded-full px-2 py-1 font-mono text-[8px] uppercase ${statusTone(instance.state)}`}>{instance.state}</span></div>
                      <div className="mt-4 h-1 overflow-hidden rounded-full bg-slate-200"><div className="h-full rounded-full bg-emerald-600" style={{ width: `${onboardingProgress(instance.onboardingState)}%` }} /></div>
                      <p className="mt-2 font-mono text-[8px] uppercase tracking-[0.12em] text-slate-400">{instance.onboardingState?.replaceAll('_', ' ')}</p>
                    </button>
                  ))}
                </div>
              </div>

              {selected && (
                <div className="space-y-5">
                  <article className="overflow-hidden rounded-[26px] border border-slate-200 bg-white shadow-[0_14px_44px_rgba(15,23,42,0.05)]">
                    <div className="flex flex-col gap-5 border-b border-slate-200 p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
                      <div className="flex items-start gap-4">
                        <span className="grid h-12 w-12 shrink-0 place-items-center rounded-2xl bg-emerald-950 text-white"><Server size={21} /></span>
                        <div><div className="flex flex-wrap items-center gap-2"><h2 className="text-xl font-semibold tracking-tight">{selected.name}</h2><span className={`rounded-full px-2.5 py-1 font-mono text-[8px] uppercase ${statusTone(selected.state)}`}>{selected.state}</span></div><p className="mt-1 font-mono text-[10px] text-slate-500">{selected.instanceId} · {selected.region} · AWS {selected.awsAccountId}</p></div>
                      </div>
                      <div className="flex gap-2">
                        {selected.grafanaUrl && <a className="flex items-center gap-2 rounded-xl border border-slate-300 px-3.5 py-2.5 text-xs font-semibold text-slate-700 hover:border-emerald-700" href={selected.grafanaUrl} rel="noreferrer" target="_blank">Grafana <ArrowUpRight size={14} /></a>}
                        {selected.onboardingState !== READY && <button className="rounded-xl bg-emerald-950 px-4 py-2.5 text-xs font-semibold text-white" onClick={() => resumeOnboarding(selected)} type="button">Continue setup</button>}
                      </div>
                    </div>

                    {selected.onboardingState !== READY ? (
                      <div className="p-5 sm:p-6">
                        <div className="rounded-2xl bg-amber-50 p-5 text-amber-950">
                          <div className="flex items-center gap-3"><KeyRound size={19} /><h3 className="font-semibold">Monitoring is not active yet</h3></div>
                          <p className="mt-2 max-w-2xl text-sm leading-6 text-amber-900/70">Complete the remaining verified setup steps. Sentinal deliberately does not create placeholder zero metrics before Prometheus is reachable.</p>
                          <div className="mt-4 h-2 overflow-hidden rounded-full bg-amber-100"><div className="h-full rounded-full bg-amber-500" style={{ width: `${onboardingProgress(selected.onboardingState)}%` }} /></div>
                        </div>
                      </div>
                    ) : (
                      <div className="p-5 sm:p-6">
                        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                          <div><p className="font-mono text-[9px] uppercase tracking-[0.16em] text-emerald-700">Prometheus collection</p><h3 className="mt-1 text-lg font-semibold">Current resource envelope</h3><p className="mt-1 text-xs text-slate-500">Last sample: {formatTime(metrics?.collectedAt)}</p></div>
                          <div className="flex flex-wrap gap-2">
                            <button className="flex items-center justify-center gap-2 rounded-xl border border-rose-300 bg-rose-600 px-4 py-3 text-xs font-semibold text-white disabled:opacity-50" disabled={stressBusy} onClick={simulateStress} type="button"><Flame className={stressBusy ? 'animate-pulse' : ''} size={15} />{stressBusy ? 'Applying stress…' : 'Stress'}</button>
                            <button className="flex items-center justify-center gap-2 rounded-xl bg-emerald-950 px-4 py-3 text-xs font-semibold text-white disabled:opacity-50" disabled={collecting} onClick={collectNow} type="button"><RefreshCw className={collecting ? 'animate-spin' : ''} size={15} />{collecting ? 'Collecting...' : 'Collect now'}</button>
                          </div>
                        </div>

                        {stressResult && (
                          <div className="mt-5 rounded-2xl border border-rose-200 bg-rose-50 px-4 py-4 text-sm text-rose-950">
                            <p className="font-semibold">Stress handled</p>
                            <p className="mt-1 leading-6">{stressResult.summary}</p>
                            <div className="mt-3 flex flex-wrap gap-2">
                              <button className="rounded-xl bg-rose-900 px-3 py-2 text-xs font-semibold text-white" onClick={() => onNavigate('incidents')} type="button">Open incident</button>
                              {stressResult.remediationTaskId && (
                                <button className="rounded-xl border border-rose-300 bg-white px-3 py-2 text-xs font-semibold text-rose-900" onClick={() => onNavigate('remediations', { taskId: stressResult.remediationTaskId })} type="button">Open restart task</button>
                              )}
                            </div>
                          </div>
                        )}

                        {metrics && metrics.valid === false && <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900"><strong>Metrics unavailable.</strong> {metrics.errorMessage || 'Prometheus returned no usable samples.'}</div>}
                        {!metrics && !metricsLoading && <div className="mt-5 rounded-xl border border-sky-200 bg-sky-50 px-4 py-3 text-sm text-sky-900">No sample has been stored yet. Use <strong>Collect now</strong> for the first collection; the production scheduler can be enabled separately.</div>}

                        <div className="mt-5 grid gap-3 md:grid-cols-3">
                          <MetricCard icon={Cpu} label="CPU usage" threshold={90} value={metrics?.valid ? metrics.cpuUsage : null} />
                          <MetricCard icon={MemoryStick} label="Memory usage" threshold={85} value={metrics?.valid ? metrics.memoryUsage : null} />
                          <MetricCard icon={HardDrive} label="Disk usage" threshold={90} value={metrics?.valid ? metrics.diskUsage : null} />
                        </div>

                        <div className="mt-5 grid gap-3 sm:grid-cols-2">
                          <div className="rounded-2xl bg-slate-50 p-4"><div className="flex items-center gap-2 text-slate-700"><Gauge size={16} /><p className="text-xs font-semibold">Collection integrity</p></div><p className="mt-2 text-sm">{metrics?.valid ? 'Valid Prometheus sample' : 'Awaiting a valid sample'}</p></div>
                          <div className="rounded-2xl bg-slate-50 p-4"><div className="flex items-center gap-2 text-slate-700"><CircleDot size={16} /><p className="text-xs font-semibold">Node exporter</p></div><p className="mt-2 text-sm">{selected.nodeExporterStatus || 'Not verified'}</p></div>
                        </div>
                      </div>
                    )}
                  </article>
                </div>
              )}
            </section>
          )}
        </div>
      </main>

      {wizardOpen && (
        <InstanceOnboardingWizard
          instance={wizardInstance}
          onClose={() => setWizardOpen(false)}
          onSaved={saveInstance}
          token={session.token}
          walkthrough={wizardWalkthrough}
        />
      )}
    </div>
  );
}
