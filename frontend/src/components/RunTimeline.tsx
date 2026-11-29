import type { Job, JobStatus } from '../types'
import { formatDate, shortId } from '../format'
import { PriorityBadge, StatusBadge } from './Badges'

const dotStyles: Record<JobStatus, string> = {
  pending: 'border-sky-400 bg-sky-100',
  running: 'border-indigo-400 bg-indigo-100',
  succeeded: 'border-emerald-400 bg-emerald-100',
  dead: 'border-red-400 bg-red-100',
}

export function RunTimeline({ jobs, onRetry, busy = false }: { jobs: Job[]; onRetry?: (job: Job) => void; busy?: boolean }) {
  if (jobs.length === 0) {
    return <p className="px-1 py-4 text-sm text-slate-500">No executions yet.</p>
  }

  return (
    <ol className="relative ml-2 border-l border-slate-200">
      {jobs.map((job, index) => {
        const runNumber = jobs.length - index
        return (
          <li key={job.id} className="relative ml-6 pb-5 last:pb-0">
            <span
              className={`absolute -left-[31px] top-4 h-3 w-3 rounded-full border-2 ${dotStyles[job.status]}`}
              aria-hidden="true"
            />
            <article className="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">
                    Run {runNumber}
                  </p>
                  <div className="mt-1 flex flex-wrap items-center gap-2">
                    <StatusBadge status={job.status} />
                    <PriorityBadge priority={job.priority} />
                  </div>
                </div>
                <span className="font-mono text-xs text-slate-400" title={job.id}>
                  {shortId(job.id)}
                </span>
              </div>

              <dl className="mt-4 grid gap-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Attempt</dt>
                  <dd className="mt-0.5 text-slate-800">{job.attempt}</dd>
                </div>
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">HTTP</dt>
                  <dd className="mt-0.5 text-slate-800">{job.http_status ?? '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Scheduled</dt>
                  <dd className="mt-0.5 text-slate-600">{formatDate(job.scheduled_at)}</dd>
                </div>
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Finished</dt>
                  <dd className="mt-0.5 text-slate-600">{formatDate(job.finished_at)}</dd>
                </div>
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Started</dt>
                  <dd className="mt-0.5 text-slate-600">{formatDate(job.started_at)}</dd>
                </div>
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wide text-slate-400">Next attempt</dt>
                  <dd className="mt-0.5 text-slate-600">
                    {formatDate(job.status === 'pending' ? job.next_attempt_at : undefined)}
                  </dd>
                </div>
              </dl>

              {job.error && (
                <div className="mt-4 rounded-md border border-red-200 bg-red-50 px-3 py-2">
                  <p className="text-xs font-semibold uppercase tracking-wide text-red-700">Error</p>
                  <p className="mt-1 break-words text-sm text-red-800">{job.error}</p>
                </div>
              )}

              {job.status === 'dead' && onRetry && (
                <div className="mt-4 flex justify-end">
                  <button className="btn-secondary" disabled={busy} onClick={() => onRetry(job)}>
                    Retry
                  </button>
                </div>
              )}

              <div className="mt-4">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Output</p>
                {job.response_body ? (
                  <pre className="mt-1 max-h-48 overflow-auto whitespace-pre-wrap break-words rounded-md bg-slate-950 p-3 text-xs text-slate-100">
                    {job.response_body}
                  </pre>
                ) : (
                  <p className="mt-1 text-sm text-slate-500">
                    {job.status === 'succeeded' || job.status === 'dead'
                      ? 'No output retained for this execution.'
                      : 'Output appears after the attempt finishes.'}
                  </p>
                )}
              </div>
            </article>
          </li>
        )
      })}
    </ol>
  )
}
