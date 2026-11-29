import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { CreateTaskInput, Priority, StepType, Task, TaskRequest, TriggerType } from '../types'
import { CheckIcon, ClockIcon, CodeIcon, ZapIcon } from '../components/Icons'

type ScheduleMode = 'now' | 'at' | 'cron'

function toLocalInput(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return ''
  }
  const pad = (number: number) => String(number).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function TaskFormPage() {
  const navigate = useNavigate()
  const { id } = useParams()
  const editing = Boolean(id)
  const [loading, setLoading] = useState(editing)
  const [name, setName] = useState('')
  const [url, setUrl] = useState('')
  const [method, setMethod] = useState('POST')
  const [priority, setPriority] = useState<Priority>('normal')
  const [triggerType, setTriggerType] = useState<TriggerType>('cron')
  const [stepType, setStepType] = useState<StepType>('http')
  const [stepConfigText, setStepConfigText] = useState('{}')
  const [afterTaskId, setAfterTaskId] = useState('')
  const [parentTasks, setParentTasks] = useState<Task[]>([])
  const [schedule, setSchedule] = useState<ScheduleMode>('now')
  const [at, setAt] = useState('')
  const [cron, setCron] = useState('')
  const [timezone, setTimezone] = useState('UTC')
  const [timeoutMs, setTimeoutMs] = useState(10000)
  const [maxAttempts, setMaxAttempts] = useState(3)
  const [backoffMs, setBackoffMs] = useState(1000)
  const [headersText, setHeadersText] = useState('')
  const [body, setBody] = useState('')
  const [idempotencyKey, setIdempotencyKey] = useState('')
  const [preserveSecrets, setPreserveSecrets] = useState(true)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.listTasks()
      .then((items) => setParentTasks(items.filter((item) => item.id !== id)))
      .catch(() => setParentTasks([]))
  }, [id])

  useEffect(() => {
    if (!id) {
      setLoading(false)
      return
    }
    let cancelled = false
    async function load(taskId: string) {
      setLoading(true)
      setError('')
      try {
        const task = await api.getTask(taskId)
        if (cancelled) return
        setName(task.name)
        setUrl(task.request.url)
        setMethod(task.request.method)
        setPriority(task.priority)
        setTriggerType(task.trigger_type)
        setStepType(task.step_type)
        setStepConfigText(JSON.stringify(task.step_config ?? {}, null, 2))
        setAfterTaskId(task.after_task_id ?? '')
        setSchedule(task.cron ? 'cron' : task.at ? 'at' : 'now')
        setAt(task.at ? toLocalInput(task.at) : '')
        setCron(task.cron)
        setTimezone(task.timezone)
        setTimeoutMs(task.timeout_ms)
        setMaxAttempts(task.retry.max_attempts)
        setBackoffMs(task.retry.backoff_ms)
        setPreserveSecrets(true)
      } catch (err) {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : 'Could not load task')
        }
      } finally {
        if (!cancelled) {
          setLoading(false)
        }
      }
    }
    void load(id)
    return () => {
      cancelled = true
    }
  }, [id])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      let headers: Record<string, string> = {}
      if (headersText.trim()) {
        const parsed: unknown = JSON.parse(headersText)
        if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
          throw new Error('Headers must be a JSON object.')
        }
        headers = {}
        for (const [key, value] of Object.entries(parsed)) {
          if (typeof value !== 'string') {
            throw new Error(`Header “${key}” must be a string.`)
          }
          headers[key] = value
        }
      }

      let stepConfig: Record<string, unknown> = {}
      if (stepType !== 'http' && stepConfigText.trim()) {
        const parsed: unknown = JSON.parse(stepConfigText)
        if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
          throw new Error('Step configuration must be a JSON object.')
        }
        stepConfig = parsed as Record<string, unknown>
      }

      const request: TaskRequest = { method: method.toUpperCase(), url, headers, body }
      const input: CreateTaskInput = {
        name,
        trigger_type: triggerType,
        step_type: stepType,
        step_config: stepConfig,
        timezone,
        priority,
        request,
        timeout_ms: timeoutMs,
        retry: { max_attempts: maxAttempts, backoff_ms: backoffMs },
      }
      if (triggerType === 'after_task') {
        if (!afterTaskId) {
          throw new Error('Choose the task that must succeed first.')
        }
        input.after_task_id = afterTaskId
      }
      if (triggerType === 'cron') {
        if (schedule === 'cron') {
          input.cron = cron
        }
        if (schedule === 'at') {
          if (!at) {
            throw new Error('Choose a date and time.')
          }
          input.at = new Date(at).toISOString()
        }
      }
      if (editing) {
        input.preserve_secrets = preserveSecrets
      }

      const task = editing && id
        ? await api.updateTask(id, input)
        : await api.createTask(input, idempotencyKey)
      navigate(`/tasks/${task.id}`)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not save task')
    } finally {
      setBusy(false)
    }
  }

  if (loading) {
    return <div className="card h-96 animate-pulse bg-white" />
  }

  const scheduleLabel = triggerType === 'cron'
    ? schedule === 'cron'
      ? (cron || 'cron expression')
      : schedule === 'at'
        ? (at ? new Date(at).toLocaleString() : 'choose a time')
        : 'run now'
    : triggerType === 'webhook'
      ? 'webhook'
      : triggerType === 'manual'
        ? 'manual'
        : 'after parent task'

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_320px]">
      <form onSubmit={(event) => void submit(event)} className="space-y-6">
        {error && (
          <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
            {error}
          </div>
        )}

        <section className="card p-5 sm:p-6">
          <div className="mb-5">
            <h3 className="section-title">Basics</h3>
            <p className="section-copy">What to call the task and where to send it.</p>
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <label>
              <span className="label">Name</span>
              <input id="name" name="name" className="input" value={name} onChange={(e) => setName(e.target.value)} required maxLength={255} placeholder="daily-report" />
            </label>
            <label>
              <span className="label">Step type</span>
              <select
                id="step_type"
                name="step_type"
                className="input"
                value={stepType}
                onChange={(e) => {
                  const value = e.target.value
                  setStepType(value === 'delay' || value === 'condition' || value === 'sql' || value === 'shell' ? value : 'http')
                }}
              >
                <option value="http">HTTP request</option>
                <option value="delay">Delay</option>
                <option value="condition">Condition</option>
                <option value="sql">SQL (read-only)</option>
                <option value="shell">Shell (gated)</option>
              </select>
            </label>
          </div>

          {stepType === 'http' ? (
            <>
              <div className="mt-4 grid gap-4 sm:grid-cols-[160px_minmax(0,1fr)]">
                <label>
                  <span className="label">Method</span>
                  <select id="method" name="method" className="input" value={method} onChange={(e) => setMethod(e.target.value)}>
                    {['GET', 'POST', 'PUT', 'PATCH', 'DELETE'].map((verb) => (
                      <option key={verb} value={verb}>{verb}</option>
                    ))}
                  </select>
                </label>
                <label>
                  <span className="label">Endpoint URL</span>
                  <input id="url" name="url" className="input" type="url" value={url} onChange={(e) => setUrl(e.target.value)} placeholder="https://api.example.com/run" required />
                </label>
              </div>
            </>
          ) : (
            <label className="mt-4 block">
              <span className="label">Step configuration (JSON)</span>
              <textarea id="step_config" name="step_config" className="input font-mono" rows={4} value={stepConfigText} onChange={(e) => setStepConfigText(e.target.value)} />
              <span className="mt-1 block text-xs text-slate-500">
                {stepType === 'delay' && '{"delay_ms": 5000}'}
                {stepType === 'condition' && '{"path": "status", "equals": "ok"} — evaluates the webhook payload.'}
                {stepType === 'sql' && '{"sql": "SELECT ..."} — SELECT only, executor flag required.'}
                {stepType === 'shell' && '{"command": "..."} — executor flag required.'}
              </span>
            </label>
          )}
        </section>

        <section className="card p-5 sm:p-6">
          <div className="mb-5">
            <h3 className="section-title">Trigger &amp; schedule</h3>
            <p className="section-copy">Cron, inbound webhook, manual run, or after another task.</p>
          </div>
          <div className="grid gap-4 sm:grid-cols-3">
            <label>
              <span className="label">Priority</span>
              <select
                id="priority"
                name="priority"
                className="input"
                value={priority}
                onChange={(e) => {
                  const value = e.target.value
                  setPriority(value === 'critical' || value === 'high' || value === 'normal' || value === 'low' ? value : 'normal')
                }}
              >
                {['critical', 'high', 'normal', 'low'].map((value) => (
                  <option key={value} value={value}>{value}</option>
                ))}
              </select>
            </label>
            <label>
              <span className="label">Trigger source</span>
              <select
                id="trigger_type"
                name="trigger_type"
                className="input"
                value={triggerType}
                onChange={(e) => {
                  const value = e.target.value
                  setTriggerType(value === 'webhook' || value === 'manual' || value === 'after_task' ? value : 'cron')
                }}
              >
                <option value="cron">Cron / schedule</option>
                <option value="webhook">Webhook</option>
                <option value="manual">Manual</option>
                <option value="after_task">After a task</option>
              </select>
            </label>
            {triggerType === 'cron' && (
              <label>
                <span className="label">When</span>
                <select
                  id="schedule"
                  name="schedule"
                  className="input"
                  value={schedule}
                  onChange={(e) => {
                    const value = e.target.value
                    setSchedule(value === 'at' || value === 'cron' ? value : 'now')
                  }}
                >
                  <option value="now">Now</option>
                  <option value="at">At a time</option>
                  <option value="cron">Cron</option>
                </select>
              </label>
            )}
          </div>

          {triggerType === 'after_task' && (
            <label className="mt-4 block">
              <span className="label">Parent task</span>
              <select id="after_task_id" name="after_task_id" className="input" value={afterTaskId} onChange={(e) => setAfterTaskId(e.target.value)}>
                <option value="">Choose a task…</option>
                {parentTasks.map((parent) => (
                  <option key={parent.id} value={parent.id}>{parent.name}</option>
                ))}
              </select>
              <span className="mt-1 block text-xs text-slate-500">Starts only after this task&apos;s job succeeds.</span>
            </label>
          )}

          {triggerType === 'webhook' && (
            <p className="mt-4 rounded-xl border border-sky-100 bg-sky-50 px-3.5 py-2.5 text-xs leading-5 text-sky-800">
              Save the task, then use the webhook URL and secret on the task detail page. Requests need an
              <code className="mx-1 rounded bg-white px-1 py-0.5">X-Chroner-Signature</code>
              HMAC header.
            </p>
          )}

          {triggerType === 'manual' && (
            <p className="mt-4 rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-xs leading-5 text-slate-600">
              No automatic schedule. Use <strong>Run now</strong> on the task detail page.
            </p>
          )}

          {triggerType === 'cron' && (
            <label className="mt-4 block sm:max-w-xs">
              <span className="label">Timezone</span>
              <input id="timezone" name="timezone" className="input" value={timezone} onChange={(e) => setTimezone(e.target.value)} />
            </label>
          )}

          {triggerType === 'cron' && schedule === 'at' && (
            <label className="mt-4 block">
              <span className="label">Run at (your local time)</span>
              <input id="at" name="at" className="input" type="datetime-local" value={at} onChange={(e) => setAt(e.target.value)} />
            </label>
          )}

          {triggerType === 'cron' && schedule === 'cron' && (
            <label className="mt-4 block">
              <span className="label">Cron expression</span>
              <input id="cron" name="cron" className="input font-mono" value={cron} onChange={(e) => setCron(e.target.value)} placeholder="0 9 * * *" />
              <span className="mt-1 block text-xs text-slate-500">Five fields: minute hour day month weekday.</span>
            </label>
          )}
        </section>

        <section className="card p-5 sm:p-6">
          <div className="mb-5">
            <h3 className="section-title">Execution</h3>
            <p className="section-copy">Timeouts and retry behaviour for every job.</p>
          </div>
          <div className="grid gap-4 sm:grid-cols-3">
            <label>
              <span className="label">Timeout (ms)</span>
              <input id="timeout" name="timeout" className="input" type="number" min={100} max={300000} value={timeoutMs} onChange={(e) => setTimeoutMs(Number(e.target.value))} />
            </label>
            <label>
              <span className="label">Max attempts</span>
              <input id="attempts" name="attempts" className="input" type="number" min={1} max={25} value={maxAttempts} onChange={(e) => setMaxAttempts(Number(e.target.value))} />
            </label>
            <label>
              <span className="label">Backoff (ms)</span>
              <input id="backoff" name="backoff" className="input" type="number" min={100} max={3600000} value={backoffMs} onChange={(e) => setBackoffMs(Number(e.target.value))} />
            </label>
          </div>
        </section>

        {stepType === 'http' && <section className="card p-5 sm:p-6">
          <div className="mb-5">
            <h3 className="section-title">Request secrets</h3>
            <p className="section-copy">Headers and body are encrypted at rest and never returned.</p>
          </div>

          {editing && (
            <div className="mb-4 rounded-xl border border-slate-200 bg-slate-50 p-3.5">
              <label className="flex items-center gap-2.5 text-sm font-medium text-slate-700">
                <input
                  type="checkbox"
                  className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                  checked={preserveSecrets}
                  onChange={(e) => setPreserveSecrets(e.target.checked)}
                />
                Keep the existing encrypted headers and body
              </label>
              <p className="mt-1.5 pl-6 text-xs text-slate-500">
                Uncheck to replace or clear the stored secrets. Existing jobs are not changed.
              </p>
            </div>
          )}

          {(!editing || !preserveSecrets) && (
            <div className="space-y-4">
              <label className="block">
                <span className="label">Headers (optional JSON)</span>
                <textarea id="headers" name="headers" className="input font-mono" rows={3} value={headersText} onChange={(e) => setHeadersText(e.target.value)} placeholder={'{"Authorization": "Bearer …"}'} />
              </label>
              <label className="block">
                <span className="label">Body (optional)</span>
                <textarea id="body" name="body" className="input font-mono" rows={3} value={body} onChange={(e) => setBody(e.target.value)} placeholder='{"hello":"world"}' />
              </label>
            </div>
          )}

          {!editing && (
            <label className="mt-4 block">
              <span className="label">Idempotency key (optional)</span>
              <input id="idempotency" name="idempotency" className="input" value={idempotencyKey} onChange={(e) => setIdempotencyKey(e.target.value)} placeholder="hello-1" />
            </label>
          )}
        </section>}

        <div className="flex justify-end gap-2 pb-2">
          <button type="button" className="btn-secondary" onClick={() => navigate(editing && id ? `/tasks/${id}` : '/tasks')}>
            Cancel
          </button>
          <button type="submit" className="btn-primary" disabled={busy}>
            <CheckIcon className="h-4 w-4" />
            {busy ? 'Saving…' : editing ? 'Save changes' : 'Create task'}
          </button>
        </div>
      </form>

      <aside className="space-y-4 self-start lg:sticky lg:top-28">
        <section className="card p-5">
          <p className="eyebrow">Summary</p>
          <h3 className="mt-2 break-words text-lg font-semibold text-slate-900">{name || 'Untitled task'}</h3>
          <span className="mt-1 inline-flex rounded-md bg-slate-100 px-1.5 py-0.5 font-mono text-[11px] font-semibold text-slate-600">{method}</span>
          <div className="mt-4 space-y-3 border-t border-slate-100 pt-4 text-sm">
            <div>
              <p className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">URL</p>
              <p className="mt-0.5 break-all text-xs text-slate-600">{url || 'No URL yet'}</p>
            </div>
            <div className="flex items-center justify-between gap-3">
              <span className="text-slate-500">Priority</span>
              <span className="font-medium capitalize text-slate-800">{priority}</span>
            </div>
            <div className="flex items-center justify-between gap-3">
              <span className="text-slate-500">Step</span>
              <span className="font-medium capitalize text-slate-800">{stepType}</span>
            </div>
            <div className="flex items-center gap-2 text-slate-500">
              <ClockIcon className="h-4 w-4 text-slate-400" />
              <span className="truncate text-xs">{scheduleLabel}</span>
            </div>
            <div className="flex items-center gap-2 text-slate-500">
              <ZapIcon className="h-4 w-4 text-slate-400" />
              <span className="text-xs">{maxAttempts} attempts · {backoffMs} ms backoff</span>
            </div>
          </div>
        </section>

        <section className="rounded-2xl border border-indigo-100 bg-indigo-50/60 p-5">
          <div className="flex items-center gap-2 text-indigo-800">
            <CodeIcon className="h-4 w-4" />
            <p className="text-sm font-semibold">How Chroner runs it</p>
          </div>
          <ul className="mt-3 space-y-2 text-xs leading-5 text-indigo-900/70">
            <li>The scheduler plans jobs ahead of the due time.</li>
            <li>An executor claims the job and sends the request.</li>
            <li>Failures retry with backoff, then go to the DLQ.</li>
          </ul>
        </section>
      </aside>
    </div>
  )
}
