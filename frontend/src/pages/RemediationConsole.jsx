import { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  Clock3,
  RefreshCw,
  ShieldCheck,
} from 'lucide-react';
import ConsoleShell from '../components/ConsoleShell.jsx';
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
  getVerification,
  listTasks,
  rejectTask,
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
    lilac: 'bg-[#c4a1ff]',
    lime: 'bg-[#e7f48c]',
    mint: 'bg-[#b9f5c9]',
    danger: 'bg-[#ffadad]',
  };
  return (
    <div className={`nb-card p-4 ${tones[tone]}`}>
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
    <ConsoleShell
      activeScreen="remediations"
      eyebrow="Recovery operations"
      headerActions={(
        <>
          <span className="hidden rounded-lg border-2 border-[#111111] bg-[#f2ede2] px-3 py-2 font-mono text-[10px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b] sm:inline">
            Updated {lastRefresh.toLocaleTimeString()}
          </span>
          <button
            aria-label="Refresh tasks"
            className="nb-btn h-10 w-10 bg-white text-[#111111]"
            onClick={manualRefresh}
            type="button"
          >
            <RefreshCw className={refreshing ? 'animate-spin' : ''} size={17} strokeWidth={2.2} />
          </button>
        </>
      )}
      onLogout={onLogout}
      onNavigate={onNavigate}
      session={session}
      title="Remediation control room"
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

      <section className="grid grid-cols-2 gap-3.5 lg:grid-cols-4">
        <StatCard icon={ShieldCheck} label="Visible tasks" tone="lilac" value={summary.total} />
        <StatCard icon={Clock3} label="Awaiting review" tone="lime" value={summary.waiting} />
        <StatCard icon={Activity} label="In recovery" tone="mint" value={summary.running} />
        <StatCard icon={AlertTriangle} label="Needs operator" tone="danger" value={summary.escalated} />
      </section>

      <section className="mt-6 grid items-start gap-6 xl:grid-cols-[360px_minmax(0,1fr)]">
        <div className="nb-card-lg overflow-hidden bg-white xl:sticky xl:top-24">
          <div className="nb-band bg-[#f2ede2] p-4">
            <div className="flex items-center justify-between">
              <div>
                <h2 className="font-display font-bold text-[#111111]">Task queue</h2>
                <p className="mt-0.5 font-mono text-[10px] font-semibold text-[#615f59]">Auto-refreshes every 8s</p>
              </div>
              <span className="nb-icon-square h-8 w-8 bg-[#b9f5c9]">
                <CheckCircle2 size={16} strokeWidth={2.3} />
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
          <div className="max-h-[calc(100vh-260px)] min-h-80 overflow-y-auto bg-[#faf7f0]">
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

      {decision && selectedTask && (
        <DecisionDialog
          busy={decisionBusy}
          mode={decision}
          onClose={() => !decisionBusy && setDecision(null)}
          onConfirm={submitDecision}
          task={selectedTask}
        />
      )}
    </ConsoleShell>
  );
}
