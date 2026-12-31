import { useEffect, useState } from 'react';
import {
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
  MemoryStick,
  Plus,
  RefreshCw,
  Server,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';
import ConsoleShell from '../components/ConsoleShell.jsx';
import InstanceOnboardingWizard from '../components/InstanceOnboardingWizard.jsx';
import { OnboardingFlowDiagram, StarburstSticker } from '../components/SentinalGraphics.jsx';
import { ApiError, collectMetrics, getLatestMetrics, listInstances, provisionDemoInstance, stressInstance } from '../services/api.js';

const READY = 'READY_FOR_MONITORING';

function statusTone(state) {
  if (state === 'UP') return 'bg-[#b9f5c9] text-[#111111]';
  if (state === 'SUSPECT') return 'bg-[#e7f48c] text-[#111111]';
  if (state === 'QUARANTINED' || state === 'TERMINATED') return 'bg-[#ffadad] text-[#111111]';
  return 'bg-[#f2ede2] text-[#3f3e3b]';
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
    <article className="nb-card bg-white p-5">
      <div className="flex items-center justify-between">
        <span className={`nb-icon-square h-10 w-10 ${elevated ? 'bg-[#ffadad]' : available ? 'bg-[#b9f5c9]' : 'bg-[#f2ede2]'}`}>
          <Icon size={18} strokeWidth={2.2} />
        </span>
        <span
          className={`nb-chip px-2.5 py-0.5 text-[9px] font-bold uppercase tracking-[0.12em] ${
            elevated ? 'bg-[#ffadad]' : available ? 'bg-[#e7f48c]' : 'bg-[#f2ede2]'
          }`}
        >
          {elevated ? 'Elevated' : available ? 'Live' : 'Unavailable'}
        </span>
      </div>
      <p className="mt-4 font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#615f59]">{label}</p>
      <p className="mt-1 font-display text-3xl font-bold tracking-tight text-[#111111]">
        {available ? `${shown}${suffix}` : '--'}
      </p>
      <div className="mt-4 h-2.5 overflow-hidden rounded-full border-2 border-[#111111] bg-[#f2ede2]">
        <div
          className={`h-full transition-[width] duration-500 ${elevated ? 'bg-[#ffadad]' : 'bg-[#c4a1ff]'}`}
          style={{ width: `${percent}%` }}
        />
      </div>
      <p className="mt-2 font-mono text-[9px] font-bold uppercase tracking-[0.14em] text-[#615f59]">
        Alert threshold {threshold}%
      </p>
    </article>
  );
}

function SummaryCard({ icon: Icon, label, value, bg = 'bg-white' }) {
  return (
    <div className={`nb-card p-4 ${bg}`}>
      <div className="flex items-center justify-between">
        <p className="font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#111111]">{label}</p>
        <span className="grid h-7 w-7 place-items-center rounded-lg border-[1.5px] border-[#111111] bg-white">
          <Icon size={14} strokeWidth={2.3} />
        </span>
      </div>
      <p className="mt-2.5 font-display text-3xl font-bold tracking-tight text-[#111111]">{value}</p>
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
        setSelectedId((current) => (current && next.some((item) => item.id === current) ? current : next[0]?.id ?? null));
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
      return exists ? current.map((item) => (item.id === next.id ? next : item)) : [next, ...current];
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
    <ConsoleShell
      activeScreen="instances"
      eyebrow="Asset registry"
      headerActions={(
        <>
          <button className="nb-btn bg-white px-3.5 py-2 text-xs text-[#111111]" onClick={openRegistrationWalkthrough} type="button">
            <KeyRound size={14} strokeWidth={2.2} />
            <span className="hidden lg:inline">Walk through registration</span>
            <span className="lg:hidden">Walkthrough</span>
          </button>
          <button className="nb-btn bg-[#e7f48c] px-3.5 py-2 text-xs text-[#111111]" disabled={demoBusy} onClick={loadDemoInstance} type="button">
            <Sparkles size={14} strokeWidth={2.2} />
            <span className="hidden sm:inline">{demoBusy ? 'Loading demo…' : 'Load demo instance'}</span>
          </button>
          <button className="nb-btn bg-[#c4a1ff] px-3.5 py-2 text-xs text-[#111111]" onClick={openNewInstance} type="button">
            <Plus size={14} strokeWidth={2.4} />
            <span className="hidden sm:inline">Register instance</span>
          </button>
        </>
      )}
      onLogout={onLogout}
      onNavigate={onNavigate}
      session={session}
      title="Instance monitoring"
    >
      {error && (
        <div className="mb-5 flex items-start justify-between gap-4 rounded-xl border-2 border-[#111111] bg-[#ffe3e3] px-4 py-3 text-sm font-medium text-[#111111] shadow-[3px_3px_0_#111111]" role="alert">
          <span className="flex gap-2">
            <AlertTriangle className="mt-0.5 shrink-0" size={16} strokeWidth={2.3} />
            {error}
          </span>
          <button className="font-mono text-xs font-bold uppercase underline" onClick={() => setError('')} type="button">
            Dismiss
          </button>
        </div>
      )}

      <section className="grid grid-cols-2 gap-3.5 lg:grid-cols-4">
        <SummaryCard bg="bg-[#c4a1ff]" icon={Database} label="Registered" value={instances.length} />
        <SummaryCard bg="bg-[#e7f48c]" icon={ShieldCheck} label="Monitoring ready" value={readyCount} />
        <SummaryCard bg="bg-[#b9f5c9]" icon={CheckCircle2} label="Healthy" value={healthyCount} />
        <SummaryCard bg="bg-white" icon={CloudCog} label="Onboarding" value={Math.max(0, instances.length - readyCount)} />
      </section>

      {loading && !instances.length ? (
        <div className="nb-card-lg mt-6 grid min-h-96 place-items-center bg-white">
          <RefreshCw className="animate-spin text-[#111111]" size={26} />
        </div>
      ) : !instances.length ? (
        <section className="nb-card-lg nb-grid-bg relative mt-6 overflow-hidden p-6 sm:p-10">
          <StarburstSticker className="absolute right-6 top-6 hidden sm:block" size={54} />
          <div className="grid items-center gap-8 lg:grid-cols-[1fr_1.05fr]">
            <div>
              <span className="nb-icon-square h-12 w-12 bg-[#c4a1ff] text-[#111111]">
                <Server size={22} strokeWidth={2.2} />
              </span>
              <h2 className="mt-6 font-display text-3xl font-bold tracking-tight text-[#111111]">
                Connect your first <span className="nb-sticker">workload</span>
              </h2>
              <p className="mt-3 max-w-xl text-sm leading-7 text-[#3f3e3b]">
                Load the demo instance to see a healthy nginx host, then press Stress to replay three failures, an incident, and the allowlisted restart task—or register a real EC2 instance.
              </p>
              <div className="mt-6 flex flex-wrap gap-3">
                <button className="nb-btn bg-[#e7f48c] px-5 py-3 text-sm text-[#111111]" onClick={openRegistrationWalkthrough} type="button">
                  <KeyRound size={16} strokeWidth={2.2} /> Walk through registration
                </button>
                <button className="nb-btn bg-[#b9f5c9] px-5 py-3 text-sm text-[#111111]" disabled={demoBusy} onClick={loadDemoInstance} type="button">
                  <Sparkles size={16} strokeWidth={2.2} /> {demoBusy ? 'Loading demo…' : 'Skip to ready demo'}
                </button>
                <button className="nb-btn bg-[#c4a1ff] px-5 py-3 text-sm text-[#111111]" onClick={openNewInstance} type="button">
                  <Plus size={16} strokeWidth={2.3} /> Real AWS setup
                </button>
              </div>
            </div>

            <div className="relative pr-2.5 pb-2.5">
              <div aria-hidden="true" className="absolute inset-0 translate-x-2.5 translate-y-2.5 rounded-2xl border-2 border-[#111111] bg-[#e7f48c]" />
              <div className="relative overflow-hidden rounded-2xl border-2 border-[#111111] bg-white">
                <OnboardingFlowDiagram />
              </div>
            </div>
          </div>
        </section>
      ) : (
        <section className="mt-6 grid items-start gap-6 xl:grid-cols-[340px_minmax(0,1fr)]">
          <div className="nb-card-lg overflow-hidden bg-white xl:sticky xl:top-24">
            <div className="nb-band bg-[#f2ede2] p-4">
              <h2 className="font-display font-bold text-[#111111]">Registered instances</h2>
              <p className="mt-0.5 font-mono text-[10px] font-semibold text-[#615f59]">Select a workload to inspect</p>
            </div>
            <div className="max-h-[calc(100vh-240px)] space-y-2.5 overflow-y-auto bg-[#faf7f0] p-3">
              {instances.map((instance) => {
                const active = selectedId === instance.id;
                return (
                  <button
                    className={`w-full rounded-2xl border-2 border-[#111111] p-4 text-left transition ${
                      active
                        ? 'bg-[#e7f48c] shadow-[4px_4px_0_#111111]'
                        : 'bg-white hover:-translate-x-0.5 hover:-translate-y-0.5 hover:shadow-[3px_3px_0_#111111]'
                    }`}
                    key={instance.id}
                    onClick={() => setSelectedId(instance.id)}
                    type="button"
                  >
                    <div className="flex items-start justify-between gap-2.5">
                      <div className="min-w-0">
                        <p className="truncate font-display text-sm font-bold text-[#111111]">{instance.name}</p>
                        <p className="mt-1 truncate font-mono text-[10px] text-[#3f3e3b]">{instance.instanceId}</p>
                      </div>
                      <span className={`nb-chip shrink-0 px-2 py-0.5 text-[9px] font-bold uppercase ${statusTone(instance.state)}`}>
                        {instance.state}
                      </span>
                    </div>
                    <div className="mt-3.5 h-2 overflow-hidden rounded-full border-[1.5px] border-[#111111] bg-white">
                      <div className="h-full bg-[#c4a1ff]" style={{ width: `${onboardingProgress(instance.onboardingState)}%` }} />
                    </div>
                    <p className="mt-2 font-mono text-[9px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">
                      {instance.onboardingState?.replaceAll('_', ' ')}
                    </p>
                  </button>
                );
              })}
            </div>
          </div>

          {selected && (
            <div className="space-y-5">
              <article className="nb-card-lg overflow-hidden bg-white">
                <div className="nb-band flex flex-wrap items-center justify-between gap-3 bg-[#e7f48c] px-5 py-3 sm:px-6">
                  <span className="font-mono text-[11px] font-bold uppercase tracking-[0.14em] text-[#111111]">
                    Instance #{selected.id} · {selected.region}
                  </span>
                  <span className={`nb-chip px-2.5 py-0.5 text-[10px] font-bold uppercase ${statusTone(selected.state)}`}>
                    {selected.state}
                  </span>
                </div>

                <div className="flex flex-col gap-5 border-b-2 border-[#111111] bg-[#faf7f0] p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
                  <div className="flex items-start gap-4">
                    <span className="nb-icon-square h-12 w-12 shrink-0 bg-[#c4a1ff] text-[#111111]">
                      <Server size={21} strokeWidth={2.2} />
                    </span>
                    <div>
                      <h2 className="font-display text-xl font-bold tracking-tight text-[#111111] sm:text-2xl">
                        {selected.name}
                      </h2>
                      <p className="mt-1 font-mono text-xs font-medium text-[#3f3e3b]">
                        {selected.instanceId} · {selected.region} · AWS {selected.awsAccountId}
                      </p>
                    </div>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    {selected.grafanaUrl && (
                      <a className="nb-btn bg-white px-3.5 py-2 text-xs text-[#111111]" href={selected.grafanaUrl} rel="noreferrer" target="_blank">
                        Grafana <ArrowUpRight size={14} />
                      </a>
                    )}
                    {selected.onboardingState !== READY && (
                      <button className="nb-btn bg-[#c4a1ff] px-4 py-2 text-xs text-[#111111]" onClick={() => resumeOnboarding(selected)} type="button">
                        Continue setup
                      </button>
                    )}
                  </div>
                </div>

                {selected.onboardingState !== READY ? (
                  <div className="p-5 sm:p-6">
                    <div className="nb-card bg-[#f3f9c6] p-5">
                      <div className="flex items-center gap-3">
                        <span className="nb-icon-square h-9 w-9 bg-white">
                          <KeyRound size={17} strokeWidth={2.2} />
                        </span>
                        <h3 className="font-display text-base font-bold">Monitoring is not active yet</h3>
                      </div>
                      <p className="mt-2.5 max-w-2xl text-sm leading-6 text-[#3f3e3b]">
                        Complete the remaining verified setup steps. Sentinal deliberately does not create placeholder zero metrics before Prometheus is reachable.
                      </p>
                      <div className="mt-4 h-3 overflow-hidden rounded-full border-2 border-[#111111] bg-white">
                        <div className="h-full bg-[#c4a1ff]" style={{ width: `${onboardingProgress(selected.onboardingState)}%` }} />
                      </div>
                    </div>
                  </div>
                ) : (
                  <div className="p-5 sm:p-6">
                    <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                      <div>
                        <p className="font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-[#615f59]">
                          Prometheus collection
                        </p>
                        <h3 className="mt-1 font-display text-lg font-bold text-[#111111]">Current resource envelope</h3>
                        <p className="mt-1 font-mono text-xs text-[#3f3e3b]">Last sample: {formatTime(metrics?.collectedAt)}</p>
                      </div>
                      <div className="flex flex-wrap gap-2.5">
                        <button className="nb-btn bg-[#ffadad] px-4 py-2.5 text-xs text-[#111111]" disabled={stressBusy} onClick={simulateStress} type="button">
                          <Flame className={stressBusy ? 'animate-pulse' : ''} size={15} strokeWidth={2.3} />
                          {stressBusy ? 'Applying stress…' : 'Stress'}
                        </button>
                        <button className="nb-btn bg-[#b9f5c9] px-4 py-2.5 text-xs text-[#111111]" disabled={collecting} onClick={collectNow} type="button">
                          <RefreshCw className={collecting ? 'animate-spin' : ''} size={15} strokeWidth={2.3} />
                          {collecting ? 'Collecting...' : 'Collect now'}
                        </button>
                      </div>
                    </div>

                    {stressResult && (
                      <div className="nb-card mt-5 bg-[#ffe3e3] px-4 py-4 text-sm text-[#111111]">
                        <p className="font-display font-bold">Stress handled</p>
                        <p className="mt-1 leading-6 text-[#3f3e3b]">{stressResult.summary}</p>
                        <div className="mt-3 flex flex-wrap gap-2.5">
                          <button className="nb-btn bg-white px-3.5 py-2 text-xs text-[#111111]" onClick={() => onNavigate('incidents')} type="button">
                            Open incident
                          </button>
                          {stressResult.remediationTaskId && (
                            <button
                              className="nb-btn bg-[#e7f48c] px-3.5 py-2 text-xs text-[#111111]"
                              onClick={() => onNavigate('remediations', { taskId: stressResult.remediationTaskId })}
                              type="button"
                            >
                              Open restart task
                            </button>
                          )}
                        </div>
                      </div>
                    )}

                    {metrics && metrics.valid === false && (
                      <div className="mt-5 rounded-xl border-2 border-[#111111] bg-[#f3f9c6] px-4 py-3 text-sm text-[#111111]">
                        <strong>Metrics unavailable.</strong> {metrics.errorMessage || 'Prometheus returned no usable samples.'}
                      </div>
                    )}
                    {!metrics && !metricsLoading && (
                      <div className="mt-5 rounded-xl border-2 border-[#111111] bg-[#e6d8ff] px-4 py-3 text-sm text-[#111111]">
                        No sample has been stored yet. Use <strong>Collect now</strong> for the first collection.
                      </div>
                    )}

                    <div className="mt-5 grid gap-4 md:grid-cols-3">
                      <MetricCard icon={Cpu} label="CPU usage" threshold={90} value={metrics?.valid ? metrics.cpuUsage : null} />
                      <MetricCard icon={MemoryStick} label="Memory usage" threshold={85} value={metrics?.valid ? metrics.memoryUsage : null} />
                      <MetricCard icon={HardDrive} label="Disk usage" threshold={90} value={metrics?.valid ? metrics.diskUsage : null} />
                    </div>

                    <div className="mt-5 grid gap-3 sm:grid-cols-2">
                      <div className="rounded-xl border-2 border-[#111111] bg-[#f2ede2] p-4">
                        <div className="flex items-center gap-2 text-[#111111]">
                          <Gauge size={16} strokeWidth={2.2} />
                          <p className="font-mono text-xs font-bold uppercase">Collection integrity</p>
                        </div>
                        <p className="mt-2 text-sm font-medium text-[#3f3e3b]">
                          {metrics?.valid ? 'Valid Prometheus sample' : 'Awaiting a valid sample'}
                        </p>
                      </div>
                      <div className="rounded-xl border-2 border-[#111111] bg-[#f2ede2] p-4">
                        <div className="flex items-center gap-2 text-[#111111]">
                          <CircleDot size={16} strokeWidth={2.2} />
                          <p className="font-mono text-xs font-bold uppercase">Node exporter</p>
                        </div>
                        <p className="mt-2 text-sm font-medium text-[#3f3e3b]">
                          {selected.nodeExporterStatus || 'Not verified'}
                        </p>
                      </div>
                    </div>
                  </div>
                )}
              </article>
            </div>
          )}
        </section>
      )}

      {wizardOpen && (
        <InstanceOnboardingWizard
          instance={wizardInstance}
          onClose={() => setWizardOpen(false)}
          onSaved={saveInstance}
          token={session.token}
          walkthrough={wizardWalkthrough}
        />
      )}
    </ConsoleShell>
  );
}
