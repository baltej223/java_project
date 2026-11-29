import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { Job } from '../types'
import { formatDate, shortId } from '../format'
import { StatusBadge } from '../components/Badges'
import { AlertIcon, CheckIcon, RefreshIcon } from '../components/Icons'

export function DlqPage() {
  const [jobs, setJobs] = useState<Job[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState('')

  async function load() {
    setLoading(true)
    setError('')
    try {
      setJobs(await api.dlq())
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not load the DLQ')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [])

  async function retry(job: Job) {
    setBusy(job.id)
    try {
      await api.retryJob(job.id)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not retry job')
    } finally {
      setBusy('')
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="eyebrow">Needs attention</p>
          <h2 className="mt-1 text-2xl font-semibold tracking-tight text-slate-900">
            {jobs.length ? `${jobs.length} dead ${jobs.length === 1 ? 'run' : 'runs'}` : 'All clear'}
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Jobs that used all their attempts. Retry grants one more attempt.
          </p>
        </div>
        <button type="button" className="btn-secondary self-start" onClick={() => void load()} disabled={loading}>
          <RefreshIcon className="h-4 w-4" />
          Refresh
        </button>
      </div>

      {error && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">{error}</div>
      )}

      {jobs.length > 0 && !loading && (
        <div className="flex items-center gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
          <AlertIcon className="h-4 w-4 shrink-0" />
          Review the error, then retry. A retry uses the same idempotency key.
        </div>
      )}

      <section className="card overflow-hidden">
        {loading ? (
          <div className="space-y-3 p-5">
            {[0, 1, 2].map((item) => (
              <div key={item} className="h-12 animate-pulse rounded-xl bg-slate-100" />
            ))}
          </div>
        ) : jobs.length === 0 ? (
          <div className="flex flex-col items-center justify-center px-6 py-16 text-center">
            <span className="grid h-12 w-12 place-items-center rounded-2xl bg-emerald-50 text-emerald-600">
              <CheckIcon className="h-6 w-6" />
            </span>
            <p className="mt-4 text-sm font-semibold text-slate-800">The DLQ is empty</p>
            <p className="mt-1 max-w-sm text-sm text-slate-500">
              No job has exhausted its attempts. Everything is flowing.
            </p>
            <Link to="/tasks" className="btn-secondary mt-5">Back to tasks</Link>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr>
                  <th className="table-head">Job</th>
                  <th className="table-head">Task</th>
                  <th className="table-head">Status</th>
                  <th className="table-head">Attempt</th>
                  <th className="table-head">HTTP</th>
                  <th className="table-head">Finished</th>
                  <th className="table-head">Error</th>
                  <th className="table-head text-right">Action</th>
                </tr>
              </thead>
              <tbody>
                {jobs.map((job) => (
                  <tr key={job.id} className="group hover:bg-slate-50/70">
                    <td className="table-cell font-mono text-xs text-slate-500" title={job.id}>{shortId(job.id)}</td>
                    <td className="table-cell">
                      <Link className="font-semibold text-slate-800 hover:text-indigo-600" to={`/tasks/${job.task_id}`}>
                        {shortId(job.task_id)}
                      </Link>
                    </td>
                    <td className="table-cell"><StatusBadge status={job.status} /></td>
                    <td className="table-cell text-slate-600">{job.attempt}</td>
                    <td className="table-cell">
                      <span className={`inline-flex rounded-md px-1.5 py-0.5 font-mono text-xs font-semibold ${job.http_status && job.http_status >= 400 ? 'bg-red-50 text-red-700' : 'bg-slate-100 text-slate-600'}`}>
                        {job.http_status ?? '—'}
                      </span>
                    </td>
                    <td className="table-cell text-slate-500">{formatDate(job.finished_at)}</td>
                    <td className="table-cell max-w-xs">
                      <p className="truncate text-red-700" title={job.error}>{job.error || '—'}</p>
                    </td>
                    <td className="table-cell text-right">
                      <div className="flex justify-end gap-2">
                        <Link to={`/tasks/${job.task_id}`} className="btn-ghost">Open</Link>
                        <button className="btn-secondary" disabled={busy === job.id} onClick={() => void retry(job)}>
                          Retry
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  )
}
