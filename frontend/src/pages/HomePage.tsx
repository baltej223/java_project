import { useEffect, useState, type ComponentType, type SVGProps } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { Job, Task } from '../types'
import { formatDate } from '../format'
import { PriorityBadge, StatusBadge } from '../components/Badges'
import {
  ActivityIcon,
  AlertIcon,
  ArrowRightIcon,
  CalendarIcon,
  ChevronRightIcon,
  ClockIcon,
  ListIcon,
  PlusIcon,
  ZapIcon,
} from '../components/Icons'

export function HomePage() {
  const [tasks, setTasks] = useState<Task[]>([])
  const [dlq, setDlq] = useState<Job[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let cancelled = false
    async function load() {
      setLoading(true)
      setError('')
      try {
        const [taskList, deadJobs] = await Promise.all([api.listTasks(), api.dlq()])
        if (!cancelled) {
          setTasks(taskList)
          setDlq(deadJobs)
        }
      } catch (err) {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : 'Could not load data')
        }
      } finally {
        if (!cancelled) {
          setLoading(false)
        }
      }
    }
    void load()
    return () => {
      cancelled = true
    }
  }, [])

  const active = tasks.filter((task) => task.status === 'active').length
  const paused = tasks.filter((task) => task.status === 'paused').length
  const recent = tasks.slice(0, 5)
  const nextRun = tasks
    .map((task) => task.next_run_at)
    .filter((value): value is string => Boolean(value))
    .sort()[0]

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="eyebrow">Workspace snapshot</p>
          <h2 className="mt-1 text-2xl font-semibold tracking-tight text-slate-900">
            Everything that matters, in one place.
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Tasks, upcoming runs, and failures for your tenant.
          </p>
        </div>
        <Link to="/tasks" className="btn-secondary">
          <ListIcon className="h-4 w-4" />
          View all tasks
        </Link>
      </div>

      {error && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          {error}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Stat
          label="Total tasks"
          value={tasks.length}
          hint={`${active} active`}
          icon={ActivityIcon}
          tone="indigo"
        />
        <Stat
          label="Active"
          value={active}
          hint={paused > 0 ? `${paused} paused` : 'All enabled'}
          icon={ZapIcon}
          tone="emerald"
        />
        <Stat
          label="Next scheduled"
          value={nextRun ? formatDate(nextRun) : '—'}
          hint={nextRun ? 'Next due task' : 'No future runs'}
          icon={CalendarIcon}
          tone="sky"
          compact={Boolean(nextRun)}
        />
        <Stat
          label="Dead letter queue"
          value={dlq.length}
          hint={dlq.length ? 'Needs attention' : 'All clear'}
          icon={AlertIcon}
          tone={dlq.length ? 'red' : 'slate'}
        />
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        <section className="card overflow-hidden lg:col-span-2">
          <div className="flex items-center justify-between border-b border-slate-200/80 px-5 py-4">
            <div>
              <h3 className="section-title">Recent tasks</h3>
              <p className="section-copy">Latest configuration and next run.</p>
            </div>
            <Link to="/tasks" className="text-sm font-semibold text-indigo-600 hover:text-indigo-500">
              View all
            </Link>
          </div>

          {loading ? (
            <div className="space-y-3 p-5">
              {[0, 1, 2].map((item) => (
                <div key={item} className="h-12 animate-pulse rounded-xl bg-slate-100" />
              ))}
            </div>
          ) : recent.length === 0 ? (
            <div className="flex flex-col items-center justify-center px-6 py-14 text-center">
              <span className="grid h-12 w-12 place-items-center rounded-2xl bg-slate-100 text-slate-400">
                <ClockIcon className="h-6 w-6" />
              </span>
              <p className="mt-4 text-sm font-semibold text-slate-800">No tasks yet</p>
              <p className="mt-1 max-w-xs text-sm text-slate-500">Create your first scheduled HTTP task to get started.</p>
              <Link to="/tasks/new" className="btn-primary mt-5">
                <PlusIcon className="h-4 w-4" />
                Create task
              </Link>
            </div>
          ) : (
            <ul className="divide-y divide-slate-100">
              {recent.map((task) => (
                <li key={task.id} className="group flex items-center gap-4 px-5 py-4 transition hover:bg-slate-50/70">
                  <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-slate-100 text-slate-500">
                    <ClockIcon className="h-4 w-4" />
                  </span>
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <Link to={`/tasks/${task.id}`} className="truncate text-sm font-semibold text-slate-900 hover:text-indigo-600">
                        {task.name}
                      </Link>
                      <StatusBadge status={task.status} />
                    </div>
                    <p className="mt-0.5 truncate text-xs text-slate-500">
                      {task.cron ? `cron ${task.cron} · ${task.timezone}` : task.at ? `once · ${formatDate(task.at)}` : 'now'}
                    </p>
                  </div>
                  <div className="hidden text-right sm:block">
                    <p className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">Next run</p>
                    <p className="mt-0.5 text-xs text-slate-600">{formatDate(task.next_run_at)}</p>
                  </div>
                  <PriorityBadge priority={task.priority} />
                  <Link to={`/tasks/${task.id}`} className="rounded-lg p-1.5 text-slate-300 transition group-hover:text-indigo-500" aria-label={`Open ${task.name}`}>
                    <ChevronRightIcon className="h-4 w-4" />
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>

        <div className="space-y-4">
          <section className="card p-5">
            <h3 className="section-title">Quick actions</h3>
            <p className="section-copy">Jump straight into the workflow.</p>
            <div className="mt-4 space-y-2">
              <QuickAction to="/tasks/new" label="Create a task" description="HTTP now, once, or cron" icon={PlusIcon} />
              <QuickAction to="/tasks" label="Browse tasks" description="Pause, resume, edit" icon={ListIcon} />
              <QuickAction to="/dlq" label="Review the DLQ" description={`${dlq.length} dead ${dlq.length === 1 ? 'job' : 'jobs'}`} icon={AlertIcon} danger={dlq.length > 0} />
            </div>
          </section>

          <section className={`overflow-hidden rounded-2xl border p-5 ${dlq.length ? 'border-red-200 bg-red-50/60' : 'border-emerald-200 bg-emerald-50/60'}`}>
            <div className="flex items-start gap-3">
              <span className={`grid h-9 w-9 place-items-center rounded-xl ${dlq.length ? 'bg-red-100 text-red-600' : 'bg-emerald-100 text-emerald-600'}`}>
                {dlq.length ? <AlertIcon className="h-4 w-4" /> : <ActivityIcon className="h-4 w-4" />}
              </span>
              <div>
                <p className={`text-sm font-semibold ${dlq.length ? 'text-red-900' : 'text-emerald-900'}`}>
                  {dlq.length ? 'Failed runs need review' : 'Queue is healthy'}
                </p>
                <p className={`mt-1 text-xs leading-5 ${dlq.length ? 'text-red-700' : 'text-emerald-700'}`}>
                  {dlq.length
                    ? 'Retry a dead job or inspect its last error in the timeline.'
                    : 'No dead jobs right now. Scheduled work is flowing.'}
                </p>
                {dlq.length > 0 && (
                  <Link to="/dlq" className="mt-3 inline-flex items-center gap-1 text-xs font-semibold text-red-700 hover:text-red-600">
                    Open DLQ <ArrowRightIcon className="h-3.5 w-3.5" />
                  </Link>
                )}
              </div>
            </div>
          </section>
        </div>
      </div>
    </div>
  )
}

type Tone = 'indigo' | 'emerald' | 'sky' | 'red' | 'slate'

const toneStyles: Record<Tone, string> = {
  indigo: 'bg-indigo-50 text-indigo-600',
  emerald: 'bg-emerald-50 text-emerald-600',
  sky: 'bg-sky-50 text-sky-600',
  red: 'bg-red-50 text-red-600',
  slate: 'bg-slate-100 text-slate-500',
}

function Stat({
  label,
  value,
  hint,
  icon: Icon,
  tone,
  compact = false,
}: {
  label: string
  value: string | number
  hint: string
  icon: ComponentType<SVGProps<SVGSVGElement>>
  tone: Tone
  compact?: boolean
}) {
  return (
    <div className="card card-hover p-5">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-[11px] font-semibold uppercase tracking-[0.12em] text-slate-400">{label}</p>
          <p className={`mt-2 font-semibold tracking-tight text-slate-900 ${compact ? 'text-lg' : 'text-3xl'}`}>
            {value}
          </p>
        </div>
        <span className={`grid h-10 w-10 shrink-0 place-items-center rounded-xl ${toneStyles[tone]}`}>
          <Icon className="h-5 w-5" />
        </span>
      </div>
      <p className="mt-3 text-xs text-slate-500">{hint}</p>
    </div>
  )
}

function QuickAction({
  to,
  label,
  description,
  icon: Icon,
  danger = false,
}: {
  to: string
  label: string
  description: string
  icon: ComponentType<SVGProps<SVGSVGElement>>
  danger?: boolean
}) {
  return (
    <Link
      to={to}
      className="group flex items-center gap-3 rounded-xl border border-slate-200/80 bg-white p-3 transition hover:border-slate-300 hover:bg-slate-50"
    >
      <span className={`grid h-9 w-9 place-items-center rounded-lg ${danger ? 'bg-red-50 text-red-600' : 'bg-slate-100 text-slate-500'}`}>
        <Icon className="h-4 w-4" />
      </span>
      <span className="min-w-0 flex-1">
        <span className="block text-sm font-semibold text-slate-800">{label}</span>
        <span className="block truncate text-xs text-slate-500">{description}</span>
      </span>
      <ChevronRightIcon className="h-4 w-4 text-slate-300 transition group-hover:translate-x-0.5 group-hover:text-slate-500" />
    </Link>
  )
}
