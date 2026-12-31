import { useEffect, useState } from 'react';
import { Check, CloudCog, Copy, KeyRound, Server, ShieldCheck, X } from 'lucide-react';
import { SectionMarker } from './SentinalGraphics.jsx';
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
    <div
      className={`flex min-w-0 items-center gap-2 rounded-xl border-2 border-[#111111] px-3 py-2 ${
        complete
          ? 'bg-[#b9f5c9] shadow-[2px_2px_0_#111111]'
          : active
            ? 'bg-[#e7f48c] shadow-[3px_3px_0_#111111]'
            : 'bg-white text-[#615f59]'
      }`}
    >
      <span className="grid h-6 w-6 shrink-0 place-items-center rounded-md border-[1.5px] border-[#111111] bg-white font-mono text-[10px] font-bold text-[#111111]">
        {complete ? <Check size={13} strokeWidth={2.5} /> : index}
      </span>
      <span className="truncate font-mono text-[11px] font-bold uppercase tracking-[0.08em] text-[#111111]">
        {label}
      </span>
    </div>
  );
}

function Field({ label, hint, ...props }) {
  return (
    <label className="block">
      <span className="mb-1.5 block font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">
        {label}
      </span>
      <input className="nb-input px-3.5 py-2.5 text-sm" {...props} />
      {hint && <span className="mt-1.5 block font-mono text-[10px] leading-4 text-[#615f59]">{hint}</span>}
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
    <div className="fixed inset-0 z-50 grid place-items-center bg-[#111111]/45 p-3 sm:p-6" role="dialog" aria-modal="true">
      <div className="nb-card-lg max-h-[94vh] w-full max-w-4xl overflow-y-auto bg-[#faf7f0]">
        <header className="nb-band sticky top-0 z-10 flex items-center justify-between bg-[#c4a1ff] px-5 py-4 sm:px-7">
          <div>
            <SectionMarker accent="#ffffff" label={walkthrough ? 'Interview walkthrough · no AWS' : 'Provision registry target'} />
            <h2 className="mt-1 font-display text-xl font-bold tracking-tight text-[#111111]">
              {instance ? instance.name : walkthrough ? 'Register a demo EC2' : 'Register AWS instance'}
            </h2>
          </div>
          <button
            aria-label="Close wizard"
            className="nb-btn h-9 w-9 bg-white text-[#111111]"
            onClick={onClose}
            type="button"
          >
            <X size={17} strokeWidth={2.3} />
          </button>
        </header>

        <div className="p-5 sm:p-7">
          <div className="grid gap-2.5 sm:grid-cols-4">
            <Step active={step === 0} complete={step > 0} index="1" label="Instance" />
            <Step active={step === 1} complete={step > 1} index="2" label="IAM access" />
            <Step active={step === 2} complete={step > 2} index="3" label="Monitoring" />
            <Step active={step === 3} complete={step === 3} index="4" label="Ready" />
          </div>

          {walkthrough && (
            <p className="mt-5 rounded-xl border-2 border-[#111111] bg-[#f3f9c6] px-4 py-3 text-sm font-medium leading-6 text-[#111111] shadow-[3px_3px_0_#111111]">
              Fields are prefilled. Click each Continue. Sentinal stores the same onboarding states as a real EC2, but skips live AWS STS and Prometheus calls.
            </p>
          )}
          {error && (
            <div className="mt-5 rounded-xl border-2 border-[#111111] bg-[#ffe3e3] px-4 py-3 text-sm font-medium text-[#111111] shadow-[3px_3px_0_#111111]" role="alert">
              {error}
            </div>
          )}

          {step === 0 && (
            <form className="mt-6" onSubmit={submitRegistration}>
              <div className="nb-card flex items-start gap-4 bg-[#f2ede2] p-5">
                <span className="nb-icon-square h-11 w-11 shrink-0 bg-[#e7f48c] text-[#111111]">
                  <Server size={20} strokeWidth={2.2} />
                </span>
                <div>
                  <h3 className="font-display text-base font-bold">Identify the EC2 workload</h3>
                  <p className="mt-1 text-sm leading-6 text-[#3f3e3b]">
                    {walkthrough
                      ? 'Say: “The operator registers an instance they own. Account, instance ID, and region become the ownership boundary.”'
                      : 'These details establish ownership and let Sentinal generate the cross-account trust parameters.'}
                  </p>
                </div>
              </div>

              <div className="mt-6 grid gap-5 sm:grid-cols-2">
                <Field label="AWS account ID" hint="Exactly 12 digits" maxLength={12} onChange={(event) => setRegistration({ ...registration, awsAccountId: event.target.value })} placeholder="123456789012" required value={registration.awsAccountId} />
                <Field label="EC2 instance ID" hint="Example: i-0abc1234def567890" onChange={(event) => setRegistration({ ...registration, instanceId: event.target.value })} placeholder="i-0abc1234def567890" required value={registration.instanceId} />
                <label className="block">
                  <span className="mb-1.5 block font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">AWS region</span>
                  <select className="nb-input px-3.5 py-2.5 text-sm" onChange={(event) => setRegistration({ ...registration, region: event.target.value })} value={registration.region}>
                    {REGIONS.map((region) => <option key={region}>{region}</option>)}
                  </select>
                </label>
                <Field label="Display name" hint="A friendly name used throughout Sentinal" onChange={(event) => setRegistration({ ...registration, name: event.target.value })} placeholder="Production API" required value={registration.name} />
              </div>

              <div className="mt-7 flex justify-end">
                <button className="nb-btn bg-[#c4a1ff] px-5 py-3 text-sm text-[#111111]" disabled={busy} type="submit">
                  {busy ? 'Registering...' : walkthrough ? 'Register this demo instance' : 'Register and continue'}
                </button>
              </div>
            </form>
          )}

          {step === 1 && (
            <form className="mt-6" onSubmit={submitIam}>
              <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
                <div className="nb-card bg-[#f3f9c6] p-5">
                  <span className="nb-icon-square h-10 w-10 bg-white text-[#111111]">
                    <KeyRound size={18} strokeWidth={2.2} />
                  </span>
                  <h3 className="mt-4 font-display text-base font-bold">Least-privilege cross-account role</h3>
                  <ol className="mt-3 space-y-2.5 text-sm leading-6 text-[#3f3e3b]">
                    <li>1. In AWS IAM, create a role trusted by the Sentinal identity.</li>
                    <li>2. Require the external ID shown here in the trust policy.</li>
                    <li>3. Attach read-only EC2 permissions now; add SSM later.</li>
                    <li>4. Paste the role ARN and verify the STS connection.</li>
                  </ol>
                </div>

                <div className="nb-card space-y-5 p-5">
                  <Field label="IAM role ARN" onChange={(event) => setIam({ ...iam, roleArn: event.target.value })} placeholder="arn:aws:iam::123456789012:role/SentinalRole" required value={iam.roleArn} />
                  <div>
                    <span className="mb-1.5 block font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">External ID</span>
                    <div className="flex gap-2">
                      <input className="nb-input min-w-0 flex-1 bg-[#f2ede2] px-3.5 py-2.5 font-mono text-xs" onChange={(event) => setIam({ ...iam, externalId: event.target.value })} value={iam.externalId} />
                      <button className="nb-btn w-12 bg-white text-[#111111]" onClick={copyExternalId} title="Copy external ID" type="button">
                        {copied ? <Check size={16} /> : <Copy size={16} />}
                      </button>
                    </div>
                  </div>
                </div>
              </div>

              <div className="mt-7 flex justify-end">
                <button className="nb-btn bg-[#c4a1ff] px-5 py-3 text-sm text-[#111111]" disabled={busy} type="submit">
                  {busy ? 'Assuming role...' : walkthrough ? 'Simulate IAM verify' : 'Save and verify IAM role'}
                </button>
              </div>
            </form>
          )}

          {step === 2 && (
            <form className="mt-6" onSubmit={submitMonitoring}>
              <div className="grid gap-5 lg:grid-cols-[0.9fr_1.1fr]">
                <div className="nb-card bg-[#e6d8ff] p-5">
                  <span className="nb-icon-square h-10 w-10 bg-white text-[#111111]">
                    <CloudCog size={18} strokeWidth={2.2} />
                  </span>
                  <h3 className="mt-4 font-display text-base font-bold">Expose the monitoring stack</h3>
                  <ol className="mt-3 space-y-2.5 text-sm leading-6 text-[#3f3e3b]">
                    <li>1. Run Node Exporter on port 9100 and scrape via Prometheus.</li>
                    <li>2. Make Prometheus <code className="font-mono text-xs font-bold">/-/ready</code> reachable from instance-service.</li>
                    <li>3. Make Grafana <code className="font-mono text-xs font-bold">/api/health</code> reachable from instance-service.</li>
                    <li>4. Sentinal verifies both endpoints before enabling collection.</li>
                  </ol>
                </div>

                <div className="nb-card space-y-5 p-5">
                  <Field label="Prometheus base URL" hint="Do not include /api/v1/query" onChange={(event) => setMonitoring({ ...monitoring, prometheusUrl: event.target.value })} placeholder="http://10.0.1.24:9090" required type="url" value={monitoring.prometheusUrl} />
                  <Field label="Grafana base URL" hint="Used as an operator deep link after verification" onChange={(event) => setMonitoring({ ...monitoring, grafanaUrl: event.target.value })} placeholder="http://10.0.1.24:3000" required type="url" value={monitoring.grafanaUrl} />
                </div>
              </div>

              <div className="mt-7 flex justify-end">
                <button className="nb-btn bg-[#c4a1ff] px-5 py-3 text-sm text-[#111111]" disabled={busy} type="submit">
                  {busy ? 'Checking endpoints...' : walkthrough ? 'Simulate monitoring verify' : 'Save and verify monitoring'}
                </button>
              </div>
            </form>
          )}

          {step === 3 && (
            <div className="nb-card mt-7 bg-[#defae5] p-7 text-center">
              <span className="nb-icon-square mx-auto h-14 w-14 bg-[#b9f5c9] text-[#111111]">
                <ShieldCheck size={26} strokeWidth={2.2} />
              </span>
              <h3 className="mt-5 font-display text-2xl font-bold">Telemetry path verified</h3>
              <p className="mx-auto mt-2 max-w-lg text-sm leading-6 text-[#3f3e3b]">
                {instance.name} is ready. Sentinal can now collect live CPU, memory, and disk metrics from Prometheus.
              </p>
              <button className="nb-btn mt-6 bg-white px-5 py-3 text-sm text-[#111111]" onClick={onClose} type="button">
                Open monitoring view
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
