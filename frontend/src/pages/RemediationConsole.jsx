import { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  Clock3,
  LogOut,
  RefreshCw,
  Server,
  ServerCog,
  ShieldCheck,
  Wrench,
} from 'lucide-react';
import DecisionDialog from '../components/DecisionDialog.jsx';
import TaskDetail from '../components/TaskDetail.jsx';
import TaskList from '../components/TaskList.jsx';
import { buildAdvisoryRequest, summarizeTasks } from '../lib/formatters.js';
import {
  ApiError,
  approveTask,
  cancelTask,
  diagnoseTask,
  getAdvisory,
  getTask,
  rejectTask,
  getVerification,
  listTasks,
  runAgent,
} from '../services/api.js';

const FILTERS = [
  ['ALL', 'All tasks'],
  ['WAITING_APPROVAL', 'Awaiting review'],
  ['EXECUTING', 'Executing'],
  ['VERIFYING', 'Verifying'],
  ['SUCCEEDED', 'Succeeded'],
  ['ESCALATED', 'Escalated'],
  ['CANCELLED', 'Cancelled'],
];

function StatCard({ icon: Icon, label, value, tone }) {
  const tones = {
    dark: 'bg-emerald-950 text-white',
    warning: 'bg-amber-50 text-amber-950 border border-amber-200',
    active: 'bg-sky-50 text-sky-950 border border-sky-200',
    danger: 'bg-rose-50 text-rose-950 border border-rose-200',
  };
  return (
    <div className={`rounded-2xl p-4 ${tones[tone]}`}>
      <div className="flex items-center justify-between">
        <p className="text-[10px] font-semibold uppercase tracking-[0.16em] opacity-60">{label}</p>
        <Icon size={16} className="opacity-70" />
      </div>
      <p className="mt-3 text-3xl font-semibold tracking-tight">{value}</p>
    </div>
  );
}

export default function RemediationConsole({ session, onLogout, onNavigate, focusTaskId }) {
  const [tasks, setTasks] = useState([]);
  const [selectedId, setSelectedId] = useState(focusTaskId ?? null);
  const [selectedTask, setSelectedTask] = useState(null);
  const [verification, setVerification] = useState(null);
  const [advisory, setAdvisory] = useState(null);
  const [advisoryLoading, setAdvisoryLoading] = useState(false);
  const [agentBusy, setAgentBusy] = useState(false);
  const [diagnoseBusy, setDiagnoseBusy] = useState(false);
  const [filter, setFilter] = useState('ALL');
  const [queueLoading, setQueueLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [verificationLoading, setVerificationLoading] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [decision, setDecision] = useState(null);
  const [decisionBusy, setDecisionBusy] = useState(false);
  const [error, setError] = useState('');
  const [lastRefresh, setLastRefresh] = useState(new Date());
  const [refreshRevision, setRefreshRevision] = useState(0);

  const summary = useMemo(() => summarizeTasks(tasks), [tasks]);

  function handleRequestError(requestError) {
    if (requestError instanceof ApiError && requestError.status === 401) {
      onLogout();
      return;
    }
    if (requestError.name !== 'AbortError') {
      setError(requestError.message || 'The operator console could not complete the request.');
    }
  }

  useEffect(() => {
    let disposed = false;
    let timer;

    async function refreshQueue(silent = false) {
      if (!silent) setQueueLoading(true);
      try {
        const result = await listTasks(session.token, filter);
        if (disposed) return;
        const nextTasks = Array.isArray(result) ? result : [];
        setTasks(nextTasks);
        setSelectedId((current) => {
          if (focusTaskId && nextTasks.some((task) => task.id === focusTaskId)) return focusTaskId;
          if (current && nextTasks.some((task) => task.id === current)) return current;
          return nextTasks[0]?.id ?? null;
        });
        setLastRefresh(new Date());
        setError('');
      } catch (requestError) {
        if (!disposed) handleRequestError(requestError);
      } finally {
        if (!disposed) {
          setQueueLoading(false);
          setRefreshing(false);
          timer = window.setTimeout(() => refreshQueue(true), 8000);
        }
      }
    }

    refreshQueue();
    return () => {
      disposed = true;
      window.clearTimeout(timer);
    };
  }, [filter, focusTaskId, refreshRevision, session.token]);

  useEffect(() => {
    if (!selectedId) {
      setSelectedTask(null);
      setVerification(null);
      setAdvisory(null);
      return undefined;
    }

    let disposed = false;
    let timer;

    async function refreshDetail(silent = false) {
      if (!silent) setDetailLoading(true);
      try {
        const task = await getTask(session.token, selectedId);
        if (disposed) return;
        setSelectedTask(task);
        setTasks((current) => current.map((item) => (item.id === task.id ? task : item)));

        if (['EXECUTING', 'VERIFYING', 'SUCCEEDED', 'FAILED', 'ESCALATED'].includes(task.status)) {
          setVerificationLoading(true);
          try {
            const evidence = await getVerification(session.token, selectedId);
            if (!disposed) setVerification(evidence);
          } catch (verificationError) {
            if (!disposed && verificationError.status !== 404) handleRequestError(verificationError);
            if (!disposed && verificationError.status === 404) setVerification(null);
          } finally {
            if (!disposed) setVerificationLoading(false);
          }
        } else {
          setVerification(null);
        }
      } catch (requestError) {
        if (!disposed) handleRequestError(requestError);
      } finally {
        if (!disposed) {
          setDetailLoading(false);
          timer = window.setTimeout(() => refreshDetail(true), 5000);
        }
      }
    }

    refreshDetail();
    return () => {
      disposed = true;
      window.clearTimeout(timer);
    };
  }, [refreshRevision, selectedId, session.token]);

  useEffect(() => {
    if (!selectedTask) {
      setAdvisory(null);
      return undefined;
    }
    let disposed = false;
    async function loadAdvisory() {
      setAdvisoryLoading(true);
      try {
        const next = await getAdvisory(session.token, buildAdvisoryRequest(selectedTask));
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
  }, [selectedTask?.failureReason, selectedTask?.id, selectedTask?.status, session.token]);

  async function handleRunAgent() {
    if (!selectedTask) return;
    setAgentBusy(true);
    setError('');
    try {
      const result = await runAgent(session.token, { taskId: selectedTask.id });
      if (!result?.performed) {
        setError(result?.reason || 'The agent refused to act.');
        return;
      }
      if (result.task) {
        setSelectedTask(result.task);
        setTasks((current) => current.map((task) => (task.id === result.task.id ? result.task : task)));
      }
      setLastRefresh(new Date());
    } catch (requestError) {
      handleRequestError(requestError);
    } finally {
      setAgentBusy(false);
    }
  }

  async function handleDiagnose() {
    if (!selectedTask) return;
    setDiagnoseBusy(true);
    setError('');
    try {
      const updated = await diagnoseTask(session.token, selectedTask.id);
      setSelectedTask(updated);
      setTasks((current) => current.map((task) => (task.id === updated.id ? updated : task)));
      setLastRefresh(new Date());
    } catch (requestError) {
      handleRequestError(requestError);
    } finally {
      setDiagnoseBusy(false);
    }
  }

  async function submitDecision(message) {
    if (!selectedTask || !decision) return;
    setDecisionBusy(true);
    setError('');
    try {
      const updated = decision === 'approve'
        ? await approveTask(session.token, selectedTask.id, message)
        : decision === 'reject'
          ? await rejectTask(session.token, selectedTask.id, message)
          : await cancelTask(session.token, selectedTask.id, message);
      setSelectedTask(updated);
      setTasks((current) => current.map((task) => (task.id === updated.id ? updated : task)));
      setDecision(null);
      setLastRefresh(new Date());
    } catch (requestError) {
      handleRequestError(requestError);
    } finally {
      setDecisionBusy(false);
    }
  }

  function manualRefresh() {
    setRefreshing(true);
    setRefreshRevision((current) => current + 1);
  }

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
            <Wrench size={18} /> Remediations
          </button>
          <button className="flex w-full items-center gap-3 rounded-2xl px-4 py-3 text-left text-sm text-emerald-100/70 transition hover:bg-white/5 hover:text-white" onClick={() => onNavigate?.('instances')} type="button">
            <Server size={18} /> Instances
          </button>
          <button className="flex w-full items-center gap-3 rounded-2xl px-4 py-3 text-left text-sm text-emerald-100/70 transition hover:bg-white/5 hover:text-white" onClick={() => onNavigate?.('incidents')} type="button">
            <Activity size={18} /> Incidents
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
            <div className="flex items-center gap-3">
              <span className="grid h-10 w-10 place-items-center rounded-2xl bg-emerald-950 text-white lg:hidden"><ServerCog size={19} /></span>
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-emerald-800">Recovery operations</p>
                <h1 className="text-lg font-semibold tracking-tight sm:text-xl">Remediation control room</h1>
              </div>
            </div>
            <div className="flex items-center gap-2">
              <span className="hidden font-mono text-[9px] uppercase tracking-[0.13em] text-slate-400 sm:inline">Updated {lastRefresh.toLocaleTimeString()}</span>
              <button aria-label="Refresh tasks" className="grid h-10 w-10 place-items-center rounded-xl border border-slate-300 bg-white text-slate-600 transition hover:border-slate-400 hover:text-slate-900" onClick={manualRefresh} type="button">
                <RefreshCw className={refreshing ? 'animate-spin' : ''} size={17} />
              </button>
              <button aria-label="End session" className="grid h-10 w-10 place-items-center rounded-xl border border-slate-300 bg-white text-slate-600 lg:hidden" onClick={onLogout} type="button"><LogOut size={17} /></button>
            </div>
          </div>
        </header>

        <div className="mx-auto max-w-[1500px] px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
          {error && (
            <div className="mb-5 flex items-start justify-between gap-4 rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-900" role="alert">
              <span className="flex items-start gap-2"><AlertTriangle className="mt-0.5 shrink-0" size={16} /> {error}</span>
              <button className="font-semibold" onClick={() => setError('')} type="button">Dismiss</button>
            </div>
          )}

          <section className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <StatCard icon={ShieldCheck} label="Visible tasks" tone="dark" value={summary.total} />
            <StatCard icon={Clock3} label="Awaiting review" tone="warning" value={summary.waiting} />
            <StatCard icon={Activity} label="In recovery" tone="active" value={summary.running} />
            <StatCard icon={AlertTriangle} label="Needs operator" tone="danger" value={summary.escalated} />
          </section>

          <section className="mt-6 grid items-start gap-5 xl:grid-cols-[360px_minmax(0,1fr)]">
            <div className="overflow-hidden rounded-[26px] border border-slate-200 bg-white shadow-[0_14px_44px_rgba(15,23,42,0.05)] xl:sticky xl:top-24">
              <div className="border-b border-slate-200 p-4">
                <div className="flex items-center justify-between">
                  <div>
                    <h2 className="font-semibold text-slate-950">Task queue</h2>
                    <p className="mt-1 text-xs text-slate-500">Auto-refreshes every 8 seconds</p>
                  </div>
                  <CheckCircle2 className="text-emerald-700" size={19} />
                </div>
                <select className="mt-4 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm text-slate-700 outline-none focus:border-emerald-700 focus:ring-4 focus:ring-emerald-100" onChange={(event) => setFilter(event.target.value)} value={filter}>
                  {FILTERS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </div>
              <div className="max-h-[calc(100vh-250px)] min-h-80 overflow-y-auto">
                <TaskList loading={queueLoading} onSelect={setSelectedId} selectedId={selectedId} tasks={tasks} />
              </div>
            </div>

            <TaskDetail
              advisory={advisory}
              advisoryLoading={advisoryLoading}
              agentBusy={agentBusy}
              diagnoseBusy={diagnoseBusy}
              loading={detailLoading}
              onDecision={setDecision}
              onDiagnose={handleDiagnose}
              onRunAgent={handleRunAgent}
              task={selectedTask}
              verification={verification}
              verificationLoading={verificationLoading}
            />
          </section>
        </div>
      </main>

      {decision && selectedTask && (
        <DecisionDialog
          busy={decisionBusy}
          mode={decision}
          onClose={() => !decisionBusy && setDecision(null)}
          onConfirm={submitDecision}
          task={selectedTask}
        />
      )}
    </div>
  );
}
