import { useEffect, useState, type ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { Job, Task, WebhookInfo } from '../types'
import { formatDate } from '../format'
import { PriorityBadge, StatusBadge } from '../components/Badges'
import { RunTimeline } from '../components/RunTimeline'
import {
  ChevronRightIcon,
  PauseIcon,
  PencilIcon,
  PlayIcon,
  TrashIcon,
} from '../components/Icons'

export function TaskDetailPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [task, setTask] = useState<Task | null>(null)
  const [jobs, setJobs] = useState<Job[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [webhookInfo, setWebhookInfo] = useState<WebhookInfo | null>(null)
  const [notice, setNotice] = useState('')

  async function load(taskId: string) {
    setLoading(true)
    setError('')
    try {
      const [current, history] = await Promise.all([api.getTask(taskId), api.taskJobs(taskId, 100)])
      setTask(current)
      setJobs(history)
      if (current.trigger_type === 'webhook') {
        try {
          setWebhookInfo(await api.webhookInfo(taskId))
        } catch {
          setWebhookInfo(null)
        }
      } else {
        setWebhookInfo(null)
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not load task')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (!id) {
      return
    }
    void load(id)
  }, [id])

  async function toggle() {
    if (!task) {
      return
    }
    setBusy(true)
    try {
      if (task.status === 'active') {
        await api.pauseTask(task.id)
      } else {
        await api.resumeTask(task.id)
      }
      await load(task.id)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not update task')
    } finally {
      setBusy(false)
    }
  }

  async function remove() {
    if (!task || !window.confirm(`Delete “${task.name}”? History is kept.`)) {
      return
    }
    setBusy(true)
    try {
      await api.deleteTask(task.id)
      navigate('/tasks')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not delete task')
    } finally {
      setBusy(false)
    }
  }

  async function runNow() {
    if (!task) return
    setBusy(true)
    setNotice('')
    try {
      const job = await api.runTask(task.id)
      setNotice(`Queued job ${job.id}`)
      await load(task.id)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not run task')
    } finally {
      setBusy(false)
    }
  }

  async function copy(label: string, value: string) {
    try {
      await navigator.clipboard.writeText(value)
      setNotice(`${label} copied`)
    } catch {
      setError('Could not copy to the clipboard')
    }
  }

  async function retry(job: Job) {
    setBusy(true)
    try {
      await api.retryJob(job.id)
      if (id) {
        await load(id)
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not retry job')
    } finally {
      setBusy(false)
    }
  }

  if (!id) {
    return <p className="text-sm text-red-700">Missing task id.</p>
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0">
          <div className="flex items-center gap-1.5 text-xs font-medium text-slate-400">
            <Link to="/tasks" className="hover:text-slate-600">Tasks</Link>
            <ChevronRightIcon className="h-3 w-3" />
            <span className="truncate">Detail</span>
          </div>
          <h2 className="mt-2 truncate text-2xl font-semibold tracking-tight text-slate-900">
            {task?.name ?? 'Task detail'}
          </h2>
          <p className="mt-1 font-mono text-xs text-slate-400">{id}</p>
          {task && (
            <div className="mt-3 flex flex-wrap items-center gap-2">
              <StatusBadge status={task.status} />
              <PriorityBadge priority={task.priority} />
              <span className="rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-semibold capitalize text-slate-600">
                {task.trigger_type.replace('_', ' ')}
              </span>
            </div>
          )}
        </div>
        <div className="flex shrink-0 flex-wrap gap-2">
          {task?.trigger_type === 'manual' && (
            <button className="btn-primary" disabled={busy} onClick={() => void runNow()}>
              <PlayIcon className="h-4 w-4" />
              Run now
            </button>
          )}
          {task && (
            <Link to={`/tasks/${task.id}/edit`} className="btn-secondary">
              <PencilIcon className="h-4 w-4" />
              Edit
            </Link>
          )}
          <button className="btn-secondary" disabled={busy || !task} onClick={() => void toggle()}>
            {task?.status === 'active'
              ? <><PauseIcon className="h-4 w-4" /> Pause</>
              : <><PlayIcon className="h-4 w-4" /> Resume</>}
          </button>
          <button className="btn-danger" disabled={busy || !task} onClick={() => void remove()}>
            <TrashIcon className="h-4 w-4" />
            Delete
          </button>
        </div>
      </div>

      {error && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{error}</div>
      )}

      {notice && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">{notice}</div>
      )}

      {loading ? (
        <div className="space-y-4">
          <div className="card h-48 animate-pulse bg-white" />
          <div className="card h-64 animate-pulse bg-white" />
        </div>
      ) : task ? (
        <>
          <section className="card overflow-hidden">
            <div className="border-b border-slate-200/80 px-5 py-4">
              <h3 className="section-title">Configuration</h3>
              <p className="section-copy">The request copied into each new job.</p>
            </div>
            <div className="grid gap-x-6 gap-y-5 p-5 sm:grid-cols-2 lg:grid-cols-4">
              <Info label="Method"><code className="rounded bg-slate-100 px-1.5 py-0.5 text-xs font-semibold text-slate-700">{task.request.method}</code></Info>
              <Info label="Timeout">{task.timeout_ms} ms</Info>
              <Info label="Retry">{task.retry.max_attempts} attempts</Info>
              <Info label="Backoff">{task.retry.backoff_ms} ms</Info>
              <Info label="Trigger">{task.trigger_type.replace('_', ' ')}</Info>
              <Info label="Step">{task.step_type}</Info>
              <Info label="Next run">{formatDate(task.next_run_at)}</Info>
              {task.trigger_type === 'after_task' && (
                <Info label="After task" wide>
                  {task.after_task_id
                    ? <Link className="text-indigo-600 hover:text-indigo-500" to={`/tasks/${task.after_task_id}`}>{task.after_task_id}</Link>
                    : '—'}
                </Info>
              )}
              <Info label="Schedule" wide>
                {task.cron
                  ? <span className="font-mono text-xs">{task.cron} <span className="font-sans text-slate-400">({task.timezone})</span></span>
                  : task.at
                    ? `once · ${formatDate(task.at)}`
                    : 'now'}
              </Info>
              <Info label="URL" wide>
                <code className="break-all text-xs text-slate-600">{task.request.url}</code>
              </Info>
              <Info label="Created">{formatDate(task.created_at)}</Info>
              <Info label="Updated">{formatDate(task.updated_at)}</Info>
              <Info label="Version">v{task.version}</Info>
              {task.step_type !== 'http' && (
                <Info label="Step config" wide>
                  <pre className="max-h-40 overflow-auto whitespace-pre-wrap rounded-lg bg-slate-100 p-2 text-xs text-slate-600">{JSON.stringify(task.step_config, null, 2)}</pre>
                </Info>
              )}
            </div>
          </section>

          {webhookInfo && (
            <section className="card overflow-hidden">
              <div className="border-b border-slate-200/80 px-5 py-4">
                <h3 className="section-title">Webhook trigger</h3>
                <p className="section-copy">Sign the raw body with the secret in the <code>X-Chroner-Signature: sha256=&lt;hex&gt;</code> header.</p>
              </div>
              <div className="space-y-4 p-5">
                <div>
                  <p className="text-[10px] font-semibold uppercase tracking-[0.14em] text-slate-400">URL</p>
                  <div className="mt-1 flex flex-wrap items-center gap-2">
                    <code className="min-w-0 flex-1 break-all rounded-lg bg-slate-100 px-3 py-2 text-xs text-slate-700">
                      {window.location.origin}{webhookInfo.url}
                    </code>
                    <button className="btn-secondary" onClick={() => void copy('Webhook URL', `${window.location.origin}${webhookInfo.url}`)}>Copy</button>
                  </div>
                </div>
                <div>
                  <p className="text-[10px] font-semibold uppercase tracking-[0.14em] text-slate-400">Secret</p>
                  <div className="mt-1 flex flex-wrap items-center gap-2">
                    <code className="min-w-0 flex-1 break-all rounded-lg bg-slate-100 px-3 py-2 text-xs text-slate-700">{webhookInfo.secret}</code>
                    <button className="btn-secondary" onClick={() => void copy('Webhook secret', webhookInfo.secret)}>Copy</button>
                  </div>
                </div>
              </div>
            </section>
          )}

          <section className="card">
            <div className="flex items-center justify-between border-b border-slate-200/80 px-5 py-4">
              <div>
                <h3 className="section-title">Run timeline</h3>
                <p className="section-copy">Each execution with its latest attempt, output, and error.</p>
              </div>
              <span className="rounded-full bg-slate-100 px-2.5 py-1 text-xs font-semibold text-slate-500">
                {jobs.length} {jobs.length === 1 ? 'run' : 'runs'}
              </span>
            </div>
            <div className="p-4 sm:p-5">
              <RunTimeline jobs={jobs} onRetry={retry} busy={busy} />
            </div>
          </section>
        </>
      ) : (
        <p className="text-sm text-slate-500">Task not found.</p>
      )}
    </div>
  )
}

function Info({ label, children, wide = false }: { label: string; children: ReactNode; wide?: boolean }) {
  return (
    <div className={wide ? 'sm:col-span-2' : ''}>
      <p className="text-[10px] font-semibold uppercase tracking-[0.14em] text-slate-400">{label}</p>
      <div className="mt-1.5 text-sm text-slate-800">{children}</div>
    </div>
  )
}
