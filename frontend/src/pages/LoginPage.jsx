import { useEffect, useState } from 'react';
import { ArrowRight, Eye, EyeOff, KeyRound, ServerCog, ShieldCheck } from 'lucide-react';
import { SectionMarker, SentinalPipelineDiagram, StarburstSticker } from '../components/SentinalGraphics.jsx';
import { exchangeGoogleCode, getAuthProviders, googleLoginUrl, login, register } from '../services/api.js';

function GoogleMark() {
  return (
    <svg aria-hidden="true" className="h-4 w-4 shrink-0" viewBox="0 0 24 24">
      <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.665-5.17 3.665-9.17Z" />
      <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.11-6.72-4.96H1.29v3.14C3.26 21.3 7.31 24 12 24Z" />
      <path fill="#FBBC05" d="M5.28 14.24c-.24-.72-.38-1.49-.38-2.24s.14-1.52.38-2.24V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.99-3.14Z" />
      <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.99 3.14c.95-2.85 3.6-4.96 6.72-4.96Z" />
    </svg>
  );
}

export default function LoginPage({ onAuthenticated }) {
  const [mode, setMode] = useState('login');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [busy, setBusy] = useState(false);
  const [googleBusy, setGoogleBusy] = useState(false);
  const [googleEnabled, setGoogleEnabled] = useState(false);
  const [error, setError] = useState('');
  const registering = mode === 'register';

  useEffect(() => {
    const controller = new AbortController();
    getAuthProviders(controller.signal)
      .then((data) => setGoogleEnabled(Boolean(data?.googleEnabled)))
      .catch(() => setGoogleEnabled(false));

    const hash = window.location.hash.startsWith('#') ? window.location.hash.slice(1) : '';
    const params = new URLSearchParams(hash);
    const oauthCode = params.get('oauth_code');
    const oauthError = params.get('oauth_error');

    if (oauthCode || oauthError) {
      window.history.replaceState(null, '', window.location.pathname + window.location.search);
    }

    if (oauthError) {
      setError(oauthError);
    } else if (oauthCode) {
      setGoogleBusy(true);
      exchangeGoogleCode(oauthCode, controller.signal)
        .then((response) => onAuthenticated(response))
        .catch((requestError) => {
          if (requestError.name !== 'AbortError') {
            setError(requestError.message || 'Could not complete Google sign-in.');
          }
        })
        .finally(() => setGoogleBusy(false));
    }

    return () => controller.abort();
  }, [onAuthenticated]);

  function startGoogleLogin() {
    if (!googleEnabled) {
      setError('Google Sign-In is not configured yet. Add GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET in .env.');
      return;
    }
    setError('');
    setGoogleBusy(true);
    window.location.assign(googleLoginUrl());
  }

  async function submit(event) {
    event.preventDefault();
    if (!email.trim() || !password || busy) return;
    if (registering && !firstName.trim()) return;
    setBusy(true);
    setError('');
    try {
      const response = registering
        ? await register({
            firstName: firstName.trim(),
            lastName: lastName.trim(),
            email: email.trim(),
            password,
          })
        : await login({ email: email.trim(), password });
      onAuthenticated(response);
    } catch (requestError) {
      if (requestError.status === 401) {
        setError('The email or password is incorrect.');
      } else if (requestError.status === 409) {
        setError('An operator account already exists for this email.');
      } else {
        setError(requestError.message);
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="nb-grid-bg min-h-screen px-4 py-6 text-[#111111] sm:px-6 lg:grid lg:grid-cols-[1.08fr_0.92fr] lg:gap-8 lg:p-8">
      {/* Left editorial showcase */}
      <section className="relative hidden flex-col justify-between rounded-[28px] border-[2.5px] border-[#111111] bg-[#f2ede2] p-9 shadow-[8px_8px_0_#111111] lg:flex xl:p-11">
        <div className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <span className="nb-icon-square h-11 w-11 bg-[#c4a1ff] text-[#111111]">
              <ServerCog size={22} strokeWidth={2.2} />
            </span>
            <div>
              <p className="font-display text-xl font-bold tracking-tight">Sentinal</p>
              <p className="font-mono text-[10px] font-bold uppercase tracking-[0.2em] text-[#615f59]">
                Operator control plane
              </p>
            </div>
          </div>
          <span className="nb-chip bg-white px-3 py-1.5 text-[10px] font-bold uppercase tracking-[0.14em]">
            <span className="h-2 w-2 rounded-full border border-[#111111] bg-[#b9f5c9]" />
            Safety-first AWS SSM
          </span>
        </div>

        <div className="my-8 space-y-7">
          <div className="max-w-xl">
            <SectionMarker accent="#c4a1ff" label="Deterministic auto-remediation" />
            <h1 className="mt-4 font-display text-4xl font-bold leading-[1.06] tracking-[-0.03em] xl:text-5xl">
              Connect workloads. Verify health. Recover{' '}
              <span className="nb-sticker">safely.</span>
            </h1>
            <p className="mt-4 max-w-lg text-base leading-7 text-[#3f3e3b]">
              Register EC2 instances, verify Prometheus and IAM trust, gate every runbook behind explicit approval, and inspect AI root-cause diagnostics when recovery escalates.
            </p>
          </div>

          {/* Offset-backed diagram frame + sticker */}
          <div className="relative pr-3 pb-3">
            <div
              aria-hidden="true"
              className="absolute inset-0 translate-x-3 translate-y-3 rounded-[20px] border-[2.5px] border-[#111111] bg-[#c4a1ff]"
            />
            <div className="relative overflow-hidden rounded-[20px] border-[2.5px] border-[#111111] bg-white">
              <div className="nb-band flex items-center justify-between bg-[#e7f48c] px-4 py-2 font-mono text-[10px] font-bold uppercase tracking-[0.15em]">
                <span>00 · Closed-loop architecture</span>
                <span>Allowlisted · Audited</span>
              </div>
              <SentinalPipelineDiagram />
            </div>
            <StarburstSticker className="absolute -right-4 -top-5 rotate-12" size={50} />
          </div>
        </div>

        <div className="grid grid-cols-3 gap-3">
          {[
            ['01', 'EC2 + IAM Verified', 'bg-white'],
            ['02', '3x Fail Detection', 'bg-[#e7f48c]'],
            ['03', 'SSM + AI Diagnosis', 'bg-[#b9f5c9]'],
          ].map(([number, label, bg]) => (
            <div className={`rounded-xl border-2 border-[#111111] p-3.5 shadow-[3px_3px_0_#111111] ${bg}`} key={number}>
              <p className="font-mono text-xs font-bold text-[#111111]">{number}</p>
              <p className="mt-1.5 text-xs font-bold text-[#111111]">{label}</p>
            </div>
          ))}
        </div>
      </section>

      {/* Right auth card */}
      <section className="flex min-h-[calc(100vh-3rem)] items-center justify-center py-6 lg:min-h-0 lg:py-0">
        <div className="w-full max-w-md">
          <div className="mb-6 flex items-center justify-between lg:hidden">
            <div className="flex items-center gap-3">
              <span className="nb-icon-square h-10 w-10 bg-[#c4a1ff] text-[#111111]">
                <ServerCog size={20} strokeWidth={2.2} />
              </span>
              <div>
                <p className="font-display text-lg font-bold">Sentinal</p>
                <p className="font-mono text-[9px] font-bold uppercase tracking-[0.2em] text-[#615f59]">
                  Operator console
                </p>
              </div>
            </div>
            <StarburstSticker size={36} />
          </div>

          <div className="nb-card-lg overflow-hidden">
            <div className="nb-band flex items-center justify-between bg-[#e7f48c] px-6 py-3">
              <span className="font-mono text-[11px] font-bold uppercase tracking-[0.16em]">
                {registering ? '01 · Register operator' : '01 · Operator sign in'}
              </span>
              <span className="rounded-md border-[1.5px] border-[#111111] bg-white px-2 py-0.5 font-mono text-[10px] font-bold">
                JWT IN-MEMORY
              </span>
            </div>

            <div className="p-6 sm:p-8">
              <div className="flex items-center gap-3">
                <span className="nb-icon-square h-11 w-11 bg-[#b9f5c9] text-[#111111]">
                  <KeyRound size={20} strokeWidth={2.2} />
                </span>
                <div>
                  <h2 className="font-display text-2xl font-bold tracking-tight sm:text-3xl">
                    {registering ? 'Create account' : 'Operator sign in'}
                  </h2>
                </div>
              </div>

              <p className="mt-3 text-sm leading-6 text-[#3f3e3b]">
                {registering
                  ? 'Register a local operator account. Your session JWT stays in React memory only.'
                  : 'Use your Sentinal credentials or Google account to govern owned infrastructure.'}
              </p>

              <form className="mt-6 space-y-4" onSubmit={submit}>
                {registering && (
                  <div className="grid gap-4 sm:grid-cols-2">
                    <label className="block">
                      <span className="mb-1.5 block font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">
                        First name
                      </span>
                      <input
                        autoComplete="given-name"
                        className="nb-input px-3.5 py-2.5 text-sm"
                        onChange={(event) => setFirstName(event.target.value)}
                        placeholder="Ada"
                        required
                        value={firstName}
                      />
                    </label>
                    <label className="block">
                      <span className="mb-1.5 block font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">
                        Last name
                      </span>
                      <input
                        autoComplete="family-name"
                        className="nb-input px-3.5 py-2.5 text-sm"
                        onChange={(event) => setLastName(event.target.value)}
                        placeholder="Lovelace"
                        value={lastName}
                      />
                    </label>
                  </div>
                )}

                <label className="block">
                  <span className="mb-1.5 block font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">
                    Email address
                  </span>
                  <input
                    autoComplete="email"
                    className="nb-input px-3.5 py-2.5 text-sm"
                    onChange={(event) => setEmail(event.target.value)}
                    placeholder="operator@company.com"
                    required
                    type="email"
                    value={email}
                  />
                </label>

                <label className="block">
                  <span className="mb-1.5 block font-mono text-[11px] font-bold uppercase tracking-[0.12em] text-[#3f3e3b]">
                    Password
                  </span>
                  <span className="relative block">
                    <input
                      autoComplete={registering ? 'new-password' : 'current-password'}
                      className="nb-input px-3.5 py-2.5 pr-11 text-sm"
                      onChange={(event) => setPassword(event.target.value)}
                      placeholder="Enter your password"
                      required
                      type={showPassword ? 'text' : 'password'}
                      value={password}
                    />
                    <button
                      aria-label={showPassword ? 'Hide password' : 'Show password'}
                      className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded-lg border border-transparent p-1.5 text-[#3f3e3b] hover:border-[#111111] hover:bg-[#f2ede2]"
                      onClick={() => setShowPassword((visible) => !visible)}
                      type="button"
                    >
                      {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
                    </button>
                  </span>
                </label>

                {error && (
                  <p className="rounded-xl border-2 border-[#111111] bg-[#ffe3e3] px-3.5 py-2.5 text-sm font-medium text-[#111111] shadow-[2px_2px_0_#111111]" role="alert">
                    {error}
                  </p>
                )}

                <button
                  className="nb-btn w-full bg-[#c4a1ff] px-4 py-3 text-sm text-[#111111]"
                  disabled={busy || googleBusy || !email.trim() || !password || (registering && !firstName.trim())}
                  type="submit"
                >
                  {busy ? (registering ? 'Creating account...' : 'Authenticating...') : registering ? 'Create account' : 'Enter operator console'}
                  {!busy && <ArrowRight size={17} strokeWidth={2.4} />}
                </button>
              </form>

              <div className="my-5 flex items-center gap-3 font-mono text-[10px] font-bold uppercase tracking-[0.14em] text-[#615f59]">
                <span className="h-[2px] flex-1 bg-[#111111]/20" />
                <span>or</span>
                <span className="h-[2px] flex-1 bg-[#111111]/20" />
              </div>

              <button
                className="nb-btn w-full bg-white px-4 py-3 text-sm text-[#111111]"
                disabled={busy || googleBusy}
                onClick={startGoogleLogin}
                type="button"
              >
                <GoogleMark />
                {googleBusy ? 'Completing Google sign-in...' : 'Continue with Google'}
              </button>
              {!googleEnabled && (
                <p className="mt-2 text-center font-mono text-[10px] text-[#615f59]">
                  Requires GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET in .env
                </p>
              )}

              <button
                className="mt-5 w-full text-center text-sm font-bold text-[#111111] underline decoration-2 underline-offset-4 hover:text-[#3f3e3b]"
                onClick={() => {
                  setMode(registering ? 'login' : 'register');
                  setError('');
                }}
                type="button"
              >
                {registering ? 'Already have an account? Sign in' : 'Need an account? Register'}
              </button>

              <div className="mt-5 flex items-start gap-2.5 rounded-xl border-2 border-[#111111] bg-[#f2ede2] px-3.5 py-2.5 text-xs leading-5 text-[#3f3e3b]">
                <ShieldCheck className="mt-0.5 shrink-0 text-[#111111]" size={15} strokeWidth={2.2} />
                <span>Your session token is held in memory only and is never written to browser storage.</span>
              </div>
            </div>
          </div>
        </div>
      </section>
    </main>
  );
}
