import { useEffect, useState } from 'react';
import { ArrowRight, Eye, EyeOff, KeyRound, ServerCog, ShieldCheck } from 'lucide-react';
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
    <main className="relative min-h-screen overflow-hidden bg-[#f2f4ee] px-4 py-6 text-slate-950 sm:px-6 lg:grid lg:grid-cols-[1.05fr_0.95fr] lg:p-5">
      <div className="pointer-events-none absolute inset-0 bg-[radial-gradient(circle_at_12%_16%,rgba(16,185,129,0.14),transparent_25%),radial-gradient(circle_at_85%_90%,rgba(14,116,144,0.1),transparent_28%)]" />

      <section className="relative hidden overflow-hidden rounded-[36px] bg-emerald-950 p-10 text-white lg:flex lg:flex-col lg:justify-between xl:p-14">
        <div className="absolute -right-24 -top-24 h-80 w-80 rounded-full border border-emerald-700/40" />
        <div className="absolute -right-10 -top-10 h-52 w-52 rounded-full border border-emerald-600/30" />
        <div className="relative flex items-center gap-3">
          <span className="grid h-11 w-11 place-items-center rounded-2xl bg-emerald-400 text-emerald-950"><ServerCog size={22} /></span>
          <div>
            <p className="text-lg font-semibold tracking-tight">Sentinal</p>
            <p className="font-mono text-[9px] uppercase tracking-[0.24em] text-emerald-300">Operator control plane</p>
          </div>
        </div>

        <div className="relative max-w-xl py-16">
          <p className="font-mono text-[10px] uppercase tracking-[0.22em] text-emerald-300">Infrastructure operations</p>
          <h1 className="mt-5 text-5xl font-semibold leading-[1.05] tracking-[-0.04em] xl:text-6xl">Connect infrastructure. See health. Recover safely.</h1>
          <p className="mt-6 max-w-lg text-base leading-7 text-emerald-100/70">Register AWS instances, verify the monitoring stack, and govern evidence-backed recovery from one owner-scoped control plane.</p>
        </div>

        <div className="relative grid grid-cols-3 gap-3">
          {[
            ['01', 'Instance connected'],
            ['02', 'Telemetry verified'],
            ['03', 'Recovery governed'],
          ].map(([number, label]) => (
            <div className="border-t border-emerald-800 pt-4" key={number}>
              <p className="font-mono text-xs text-emerald-400">{number}</p>
              <p className="mt-2 text-xs text-emerald-100/70">{label}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="relative flex min-h-[calc(100vh-3rem)] items-center justify-center py-8 lg:min-h-0 lg:py-0">
        <div className="w-full max-w-md">
          <div className="mb-10 flex items-center gap-3 lg:hidden">
            <span className="grid h-10 w-10 place-items-center rounded-2xl bg-emerald-900 text-white"><ServerCog size={20} /></span>
            <div>
              <p className="font-semibold">Sentinal</p>
              <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-slate-500">Operator console</p>
            </div>
          </div>

          <div className="rounded-[30px] border border-white/80 bg-white/75 p-6 shadow-[0_25px_80px_rgba(15,23,42,0.08)] backdrop-blur-xl sm:p-8">
            <span className="grid h-11 w-11 place-items-center rounded-2xl bg-emerald-100 text-emerald-900"><KeyRound size={20} /></span>
            <h2 className="mt-6 text-3xl font-semibold tracking-tight">{registering ? 'Create operator account' : 'Operator sign in'}</h2>
            <p className="mt-2 text-sm leading-6 text-slate-500">
              {registering
                ? 'Register a local operator account. The session token stays in memory only.'
                : 'Use your Sentinal account to connect and monitor the infrastructure you own.'}
            </p>

            <form className="mt-8 space-y-5" onSubmit={submit}>
              {registering && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <label className="block">
                    <span className="mb-2 block text-xs font-semibold text-slate-700">First name</span>
                    <input
                      autoComplete="given-name"
                      className="w-full rounded-2xl border border-slate-300 bg-white px-4 py-3 text-sm outline-none transition placeholder:text-slate-400 focus:border-emerald-700 focus:ring-4 focus:ring-emerald-100"
                      onChange={(event) => setFirstName(event.target.value)}
                      placeholder="Ada"
                      required
                      value={firstName}
                    />
                  </label>
                  <label className="block">
                    <span className="mb-2 block text-xs font-semibold text-slate-700">Last name</span>
                    <input
                      autoComplete="family-name"
                      className="w-full rounded-2xl border border-slate-300 bg-white px-4 py-3 text-sm outline-none transition placeholder:text-slate-400 focus:border-emerald-700 focus:ring-4 focus:ring-emerald-100"
                      onChange={(event) => setLastName(event.target.value)}
                      placeholder="Lovelace"
                      value={lastName}
                    />
                  </label>
                </div>
              )}
              <label className="block">
                <span className="mb-2 block text-xs font-semibold text-slate-700">Email address</span>
                <input
                  autoComplete="email"
                  className="w-full rounded-2xl border border-slate-300 bg-white px-4 py-3 text-sm outline-none transition placeholder:text-slate-400 focus:border-emerald-700 focus:ring-4 focus:ring-emerald-100"
                  onChange={(event) => setEmail(event.target.value)}
                  placeholder="operator@company.com"
                  required
                  type="email"
                  value={email}
                />
              </label>

              <label className="block">
                <span className="mb-2 block text-xs font-semibold text-slate-700">Password</span>
                <span className="relative block">
                  <input
                    autoComplete={registering ? 'new-password' : 'current-password'}
                    className="w-full rounded-2xl border border-slate-300 bg-white px-4 py-3 pr-12 text-sm outline-none transition placeholder:text-slate-400 focus:border-emerald-700 focus:ring-4 focus:ring-emerald-100"
                    onChange={(event) => setPassword(event.target.value)}
                    placeholder="Enter your password"
                    required
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                  />
                  <button aria-label={showPassword ? 'Hide password' : 'Show password'} className="absolute right-3 top-1/2 -translate-y-1/2 rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700" onClick={() => setShowPassword((visible) => !visible)} type="button">
                    {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                  </button>
                </span>
              </label>

              {error && <p className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800" role="alert">{error}</p>}

              <button className="flex w-full items-center justify-center gap-2 rounded-2xl bg-emerald-900 px-4 py-3.5 text-sm font-semibold text-white transition hover:bg-emerald-950 disabled:cursor-not-allowed disabled:opacity-50" disabled={busy || googleBusy || !email.trim() || !password || (registering && !firstName.trim())} type="submit">
                {busy ? (registering ? 'Creating account...' : 'Authenticating...') : registering ? 'Create account' : 'Enter operator console'}
                {!busy && <ArrowRight size={17} />}
              </button>
            </form>

            <div className="my-5 flex items-center gap-3 text-xs text-slate-400">
              <span className="h-px flex-1 bg-slate-200" />
              <span>or</span>
              <span className="h-px flex-1 bg-slate-200" />
            </div>

            <button
              className="flex w-full items-center justify-center gap-2.5 rounded-2xl border border-slate-300 bg-white px-4 py-3 text-sm font-semibold text-slate-800 transition hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-60"
              disabled={busy || googleBusy}
              onClick={startGoogleLogin}
              type="button"
            >
              <GoogleMark />
              {googleBusy ? 'Completing Google sign-in...' : 'Continue with Google'}
            </button>
            {!googleEnabled && (
              <p className="mt-2 text-center text-[11px] text-slate-400">
                Requires <code className="font-mono">GOOGLE_CLIENT_ID</code> and <code className="font-mono">GOOGLE_CLIENT_SECRET</code> in <code className="font-mono">.env</code>
              </p>
            )}

            <button
              className="mt-4 w-full text-center text-sm font-semibold text-emerald-800 transition hover:text-emerald-950"
              onClick={() => {
                setMode(registering ? 'login' : 'register');
                setError('');
              }}
              type="button"
            >
              {registering ? 'Already have an account? Sign in' : 'Need an account? Register'}
            </button>

            <div className="mt-6 flex items-start gap-2 border-t border-slate-200 pt-5 text-xs leading-5 text-slate-500">
              <ShieldCheck className="mt-0.5 shrink-0 text-emerald-700" size={15} />
              Your token is held in memory for this session and is not written to browser storage.
            </div>
          </div>
        </div>
      </section>
    </main>
  );
}
