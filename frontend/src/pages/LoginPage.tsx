import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { getToken, login } from '../api'
import { ActivityIcon, CheckIcon, LogoIcon, ZapIcon } from '../components/Icons'

const highlights = [
  'Durable MySQL job queue',
  'Leases, retries, and a DLQ',
  'Run timelines with output',
]

export function LoginPage() {
  const navigate = useNavigate()
  const [tenant, setTenant] = useState('acme')
  const [username, setUsername] = useState('admin')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (getToken()) {
      navigate('/', { replace: true })
    }
  }, [navigate])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      await login(tenant, username, password)
      navigate('/', { replace: true })
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Login failed')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="grid min-h-screen bg-slate-50 lg:grid-cols-[1.05fr_1fr]">
      <section className="relative hidden overflow-hidden bg-slate-950 p-12 lg:flex lg:flex-col lg:justify-between">
        <div className="pointer-events-none absolute -right-24 -top-24 h-96 w-96 rounded-full bg-indigo-600/20 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-32 -left-20 h-96 w-96 rounded-full bg-cyan-500/10 blur-3xl" />
        <div className="relative">
          <div className="flex items-center gap-3">
            <span className="grid h-11 w-11 place-items-center rounded-2xl bg-gradient-to-br from-indigo-500 via-indigo-400 to-cyan-400 text-white shadow-lg shadow-indigo-950/50">
              <LogoIcon className="h-6 w-6" />
            </span>
            <div>
              <p className="text-lg font-semibold tracking-tight text-white">Chroner</p>
              <p className="text-xs text-slate-500">Cron and HTTP job scheduler</p>
            </div>
          </div>
        </div>

        <div className="relative max-w-lg">
          <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-300">Run work on time</p>
          <h1 className="mt-4 text-4xl font-semibold leading-tight tracking-tight text-white">
            Scheduled work,
            <br />
            without the guesswork.
          </h1>
          <p className="mt-4 text-sm leading-6 text-slate-400">
            Create a task, point it at an endpoint, and let the executor handle
            timing, retries, leases, and history. No broker to operate.
          </p>
          <ul className="mt-8 space-y-3">
            {highlights.map((item) => (
              <li key={item} className="flex items-center gap-3 text-sm text-slate-300">
                <span className="grid h-6 w-6 place-items-center rounded-full bg-emerald-400/10 text-emerald-300">
                  <CheckIcon className="h-3.5 w-3.5" />
                </span>
                {item}
              </li>
            ))}
          </ul>
        </div>

        <div className="relative flex items-center gap-6 text-xs text-slate-500">
          <span className="flex items-center gap-2"><ActivityIcon className="h-4 w-4" /> At-least-once delivery</span>
          <span className="flex items-center gap-2"><ZapIcon className="h-4 w-4" /> MySQL queue</span>
        </div>
      </section>

      <section className="flex items-center justify-center px-4 py-12 sm:px-8">
        <div className="w-full max-w-md">
          <div className="mb-8 flex items-center gap-3 lg:hidden">
            <span className="grid h-10 w-10 place-items-center rounded-2xl bg-gradient-to-br from-indigo-500 to-cyan-400 text-white">
              <LogoIcon className="h-5 w-5" />
            </span>
            <div>
              <p className="text-lg font-semibold tracking-tight">Chroner</p>
              <p className="text-xs text-slate-500">Job scheduler</p>
            </div>
          </div>

          <div className="card p-6 sm:p-8">
            <p className="eyebrow">Welcome back</p>
            <h2 className="mt-1 text-2xl font-semibold tracking-tight text-slate-900">Sign in</h2>
            <p className="mt-1 text-sm text-slate-500">Use your tenant credentials to open the console.</p>

            {error && (
              <div className="mt-5 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-800">
                {error}
              </div>
            )}

            <form onSubmit={(event) => void submit(event)} className="mt-6 space-y-4">
              <label>
                <span className="label">Tenant</span>
                <input id="tenant" className="input" value={tenant} onChange={(e) => setTenant(e.target.value)} autoComplete="organization" />
              </label>
              <label>
                <span className="label">Username</span>
                <input id="username" className="input" value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" />
              </label>
              <label>
                <span className="label">Password</span>
                <input id="password" type="password" className="input" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" required />
              </label>
              <button type="submit" className="btn-primary w-full py-2.5" disabled={busy}>
                {busy ? 'Signing in…' : 'Sign in'}
              </button>
            </form>

            <div className="mt-6 rounded-xl border border-slate-200 bg-slate-50 px-4 py-3">
              <p className="text-[10px] font-semibold uppercase tracking-[0.14em] text-slate-400">Demo account</p>
              <p className="mt-1 font-mono text-xs text-slate-600">acme / admin / admin123</p>
            </div>
          </div>
        </div>
      </section>
    </div>
  )
}
