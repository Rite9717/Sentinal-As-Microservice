import { useEffect, useState } from 'react';
import { Check, CloudCog, Copy, KeyRound, Server, ShieldCheck, X } from 'lucide-react';
import {
  registerInstance,
  saveIamRole,
  saveMonitoringConfig,
  startIamSetup,
  verifyIamRole,
  verifyMonitoring,
} from '../services/api.js';

const REGIONS = ['us-east-1', 'us-east-2', 'us-west-1', 'us-west-2', 'ap-south-1', 'ap-southeast-1', 'eu-west-1', 'eu-central-1'];

function currentStep(instance) {
  if (!instance) return 0;
  if (['REGISTERED', 'IAM_SETUP_PENDING', 'IAM_ROLE_SUBMITTED'].includes(instance.onboardingState)) return 1;
  if (['IAM_ROLE_VERIFIED', 'MONITORING_SUBMITTED'].includes(instance.onboardingState)) return 2;
  return 3;
}

function Step({ active, complete, index, label }) {
  return (
    <div className={`flex min-w-0 items-center gap-2 rounded-xl px-3 py-2 ${active ? 'bg-emerald-950 text-white' : 'text-slate-500'}`}>
      <span className={`grid h-6 w-6 shrink-0 place-items-center rounded-full text-[10px] font-bold ${complete ? 'bg-emerald-400 text-emerald-950' : active ? 'bg-white/15' : 'bg-slate-100'}`}>
        {complete ? <Check size={13} /> : index}
      </span>
      <span className="truncate text-xs font-semibold">{label}</span>
    </div>
  );
}

function Field({ label, hint, ...props }) {
  return (
    <label className="block">
      <span className="mb-2 block text-xs font-semibold text-slate-700">{label}</span>
      <input className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-3 text-sm outline-none transition placeholder:text-slate-400 focus:border-emerald-700 focus:ring-4 focus:ring-emerald-100" {...props} />
      {hint && <span className="mt-1.5 block font-mono text-[9px] leading-4 text-slate-400">{hint}</span>}
    </label>
  );
}

function walkthroughInstanceId() {
  return `i-0d0${crypto.randomUUID().replaceAll('-', '').slice(0, 14)}`;
}

export default function InstanceOnboardingWizard({ instance: initialInstance, onClose, onSaved, token, walkthrough = false }) {
  const [instance, setInstance] = useState(initialInstance);
  const [step, setStep] = useState(currentStep(initialInstance));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [copied, setCopied] = useState(false);
  const [registration, setRegistration] = useState({
    awsAccountId: walkthrough ? '123456789012' : '',
    instanceId: walkthrough ? walkthroughInstanceId() : '',
    region: 'us-east-1',
    name: walkthrough ? 'Interview walkthrough · nginx' : '',
  });
  const [iam, setIam] = useState({
    roleArn: initialInstance?.roleArn || (walkthrough ? 'arn:aws:iam::123456789012:role/SentinalInterviewDemo' : ''),
    externalId: initialInstance?.externalId || (walkthrough ? 'sentinal-interview-demo' : `sentinal-${crypto.randomUUID()}`),
  });
  const [monitoring, setMonitoring] = useState({
    prometheusUrl: initialInstance?.prometheusUrl || (walkthrough ? 'http://demo.invalid/prometheus' : ''),
    grafanaUrl: initialInstance?.grafanaUrl || (walkthrough ? 'http://demo.invalid/grafana' : ''),
    nodeExporterStatus: 'INSTALLED',
  });

  useEffect(() => {
    setStep(currentStep(instance));
  }, [instance]);

  function update(next) {
    setInstance(next);
    onSaved(next);
  }

  async function submitRegistration(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      const created = await registerInstance(token, registration);
      update(await startIamSetup(token, created.id));
    } catch (requestError) {
      setError(requestError.message || 'Unable to register this instance.');
    } finally {
      setBusy(false);
    }
  }

  async function submitIam(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      await saveIamRole(token, instance.id, iam);
      update(await verifyIamRole(token, instance.id));
    } catch (requestError) {
      setError(requestError.message || 'Unable to verify this IAM role.');
    } finally {
      setBusy(false);
    }
  }

  async function submitMonitoring(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      await saveMonitoringConfig(token, instance.id, monitoring);
      update(await verifyMonitoring(token, instance.id));
    } catch (requestError) {
      setError(requestError.message || 'Unable to verify the monitoring stack.');
    } finally {
      setBusy(false);
    }
  }

  async function copyExternalId() {
    await navigator.clipboard.writeText(iam.externalId);
    setCopied(true);
    window.setTimeout(() => setCopied(false), 1500);
  }

  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-emerald-950/45 p-3 backdrop-blur-sm sm:p-6" role="dialog" aria-modal="true">
      <div className="max-h-[94vh] w-full max-w-4xl overflow-y-auto rounded-[28px] border border-white bg-[#f8faf6] shadow-2xl">
        <header className="sticky top-0 z-10 flex items-center justify-between border-b border-slate-200 bg-[#f8faf6]/95 px-5 py-4 backdrop-blur sm:px-7">
          <div>
            <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-emerald-700">{walkthrough ? 'Interview walkthrough · no AWS' : 'Provision registry target'}</p>
            <h2 className="mt-1 text-xl font-semibold tracking-tight">{instance ? instance.name : walkthrough ? 'Register a demo EC2' : 'Register AWS instance'}</h2>
          </div>
          <button className="grid h-9 w-9 place-items-center rounded-full bg-slate-100 text-slate-500 hover:bg-slate-200" onClick={onClose} type="button"><X size={17} /></button>
        </header>

        <div className="p-5 sm:p-7">
          <div className="grid gap-2 sm:grid-cols-4">
            <Step active={step === 0} complete={step > 0} index="1" label="Instance" />
            <Step active={step === 1} complete={step > 1} index="2" label="IAM access" />
            <Step active={step === 2} complete={step > 2} index="3" label="Monitoring" />
            <Step active={step === 3} complete={step === 3} index="4" label="Ready" />
          </div>

          {walkthrough && (
            <p className="mt-5 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm leading-6 text-amber-950">
              Fields are prefilled. Click each Continue. Sentinal stores the same onboarding states as a real EC2, but it does not call AWS, STS, or Prometheus.
            </p>
          )}
          {error && <div className="mt-5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800" role="alert">{error}</div>}

          {step === 0 && (
            <form className="mt-7" onSubmit={submitRegistration}>
              <div className="rounded-2xl bg-emerald-950 p-5 text-white">
                <Server size={20} className="text-emerald-300" />
                <h3 className="mt-3 font-semibold">Identify the EC2 workload</h3>
                <p className="mt-1 text-sm leading-6 text-emerald-100/65">{walkthrough ? 'Say: “The operator registers an instance they own. Account, instance ID, and region become the ownership boundary.”' : 'These details establish ownership and let Sentinal generate the correct cross-account setup.'}</p>
              </div>
              <div className="mt-6 grid gap-5 sm:grid-cols-2">
                <Field label="AWS account ID" hint="Exactly 12 digits" maxLength={12} onChange={(event) => setRegistration({ ...registration, awsAccountId: event.target.value })} placeholder="123456789012" required value={registration.awsAccountId} />
                <Field label="EC2 instance ID" hint="Example: i-0abc1234def567890" onChange={(event) => setRegistration({ ...registration, instanceId: event.target.value })} placeholder="i-0abc1234def567890" required value={registration.instanceId} />
                <label className="block">
                  <span className="mb-2 block text-xs font-semibold text-slate-700">AWS region</span>
                  <select className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-3 text-sm outline-none focus:border-emerald-700 focus:ring-4 focus:ring-emerald-100" onChange={(event) => setRegistration({ ...registration, region: event.target.value })} value={registration.region}>
                    {REGIONS.map((region) => <option key={region}>{region}</option>)}
                  </select>
                </label>
                <Field label="Display name" hint="A friendly name used throughout Sentinal" onChange={(event) => setRegistration({ ...registration, name: event.target.value })} placeholder="Production API" required value={registration.name} />
              </div>
              <div className="mt-7 flex justify-end"><button className="rounded-xl bg-emerald-950 px-5 py-3 text-sm font-semibold text-white disabled:opacity-50" disabled={busy} type="submit">{busy ? 'Registering...' : walkthrough ? 'Register this demo instance' : 'Register and continue'}</button></div>
            </form>
          )}

          {step === 1 && (
            <form className="mt-7" onSubmit={submitIam}>
              <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
                <div className="rounded-2xl bg-amber-50 p-5 text-amber-950">
                  <KeyRound size={20} />
                  <h3 className="mt-3 font-semibold">Create a least-privilege cross-account role</h3>
                  <ol className="mt-4 space-y-3 text-sm leading-6 text-amber-900/75">
                    <li>1. In AWS IAM, create a role trusted by the AWS identity running Sentinal.</li>
                    <li>2. Require the external ID shown here in the role trust policy.</li>
                    <li>3. Attach read-only EC2 permissions now. SSM remediation permissions can be added later.</li>
                    <li>4. Paste the resulting role ARN and verify the connection.</li>
                  </ol>
                  {walkthrough && <p className="mt-4 text-sm leading-6 text-amber-950">Say: “Sentinal assumes this role. If STS fails, onboarding stops. The demo skips STS because this account has no remaining AWS quota.”</p>}
                </div>
                <div className="space-y-5 rounded-2xl border border-slate-200 bg-white p-5">
                  <Field label="IAM role ARN" onChange={(event) => setIam({ ...iam, roleArn: event.target.value })} placeholder="arn:aws:iam::123456789012:role/SentinalRole" required value={iam.roleArn} />
                  <div>
                    <span className="mb-2 block text-xs font-semibold text-slate-700">External ID</span>
                    <div className="flex gap-2">
                      <input className="min-w-0 flex-1 rounded-xl border border-slate-300 bg-slate-50 px-3.5 py-3 font-mono text-xs" onChange={(event) => setIam({ ...iam, externalId: event.target.value })} value={iam.externalId} />
                      <button className="grid w-12 place-items-center rounded-xl border border-slate-300 bg-white text-slate-600" onClick={copyExternalId} type="button" title="Copy external ID">{copied ? <Check size={16} /> : <Copy size={16} />}</button>
                    </div>
                  </div>
                </div>
              </div>
              <div className="mt-7 flex justify-end"><button className="rounded-xl bg-emerald-950 px-5 py-3 text-sm font-semibold text-white disabled:opacity-50" disabled={busy} type="submit">{busy ? 'Assuming role...' : walkthrough ? 'Simulate IAM verify' : 'Save and verify IAM role'}</button></div>
            </form>
          )}

          {step === 2 && (
            <form className="mt-7" onSubmit={submitMonitoring}>
              <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
                <div className="rounded-2xl bg-sky-50 p-5 text-sky-950">
                  <CloudCog size={20} />
                  <h3 className="mt-3 font-semibold">Expose the monitoring stack</h3>
                  <ol className="mt-4 space-y-3 text-sm leading-6 text-sky-900/70">
                    <li>1. Run Node Exporter on port 9100 and add it as a Prometheus scrape target.</li>
                    <li>2. Make Prometheus <span className="font-mono text-xs">/-/ready</span> reachable from instance-service.</li>
                    <li>3. Make Grafana <span className="font-mono text-xs">/api/health</span> reachable from instance-service.</li>
                    <li>4. Sentinal verifies both endpoints before enabling collection.</li>
                  </ol>
                  {walkthrough && <p className="mt-4 text-sm leading-6 text-sky-950">Say: “Collection stays off until Prometheus and Grafana answer. That is why we never invent placeholder zeros.”</p>}
                </div>
                <div className="space-y-5 rounded-2xl border border-slate-200 bg-white p-5">
                  <Field label="Prometheus base URL" hint="Do not include /api/v1/query" onChange={(event) => setMonitoring({ ...monitoring, prometheusUrl: event.target.value })} placeholder="http://10.0.1.24:9090" required type="url" value={monitoring.prometheusUrl} />
                  <Field label="Grafana base URL" hint="Used as an operator deep link after verification" onChange={(event) => setMonitoring({ ...monitoring, grafanaUrl: event.target.value })} placeholder="http://10.0.1.24:3000" required type="url" value={monitoring.grafanaUrl} />
                </div>
              </div>
              <div className="mt-7 flex justify-end"><button className="rounded-xl bg-emerald-950 px-5 py-3 text-sm font-semibold text-white disabled:opacity-50" disabled={busy} type="submit">{busy ? 'Checking endpoints...' : walkthrough ? 'Simulate monitoring verify' : 'Save and verify monitoring'}</button></div>
            </form>
          )}

          {step === 3 && (
            <div className="mt-8 rounded-[24px] bg-emerald-950 p-7 text-center text-white">
              <span className="mx-auto grid h-14 w-14 place-items-center rounded-full bg-emerald-400 text-emerald-950"><ShieldCheck size={25} /></span>
              <h3 className="mt-5 text-2xl font-semibold">Telemetry path verified</h3>
              <p className="mx-auto mt-2 max-w-lg text-sm leading-6 text-emerald-100/70">{instance.name} is ready. Sentinal can now collect live CPU, memory, and disk metrics from Prometheus.</p>
              <button className="mt-6 rounded-xl bg-white px-5 py-3 text-sm font-semibold text-emerald-950" onClick={onClose} type="button">Open monitoring view</button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
