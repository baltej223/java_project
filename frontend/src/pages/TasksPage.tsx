import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { Task, TaskStatus } from '../types'
import { formatDate } from '../format'
import { PriorityBadge, StatusBadge } from '../components/Badges'
import {
  PauseIcon,
  PencilIcon,
  PlayIcon,
  PlusIcon,
  SearchIcon,
  TrashIcon,
} from '../components/Icons'

type StatusFilter = 'all' | TaskStatus

export function TasksPage() {
  const [tasks, setTasks] = useState<Task[]>([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState('')
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState<StatusFilter>('all')

  async function load() {
    setLoading(true)
    setError('')
    try {
      setTasks(await api.listTasks())
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not load tasks')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [])

  const filtered = useMemo(() => {
    const query = search.trim().toLowerCase()
    return tasks.filter((task) => {
      const matchesStatus = status === 'all' || task.status === status
      const matchesQuery =
        !query ||
        task.name.toLowerCase().includes(query) ||
        task.request.url.toLowerCase().includes(query) ||
        task.id.toLowerCase().includes(query)
      return matchesStatus && matchesQuery
    })
  }, [tasks, search, status])

  async function pause(task: Task) {
    setBusy(task.id)
    try {
      await api.pauseTask(task.id)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not pause task')
    } finally {
      setBusy('')
    }
  }

  async function resume(task: Task) {
    setBusy(task.id)
    try {
      await api.resumeTask(task.id)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not resume task')
    } finally {
      setBusy('')
    }
  }

  async function remove(task: Task) {
    if (!window.confirm(`Delete “${task.name}”? History is kept.`)) {
      return
    }
    setBusy(task.id)
    try {
      await api.deleteTask(task.id)
      await load()
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not delete task')
    } finally {
      setBusy('')
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="eyebrow">{tasks.length} configured</p>
          <h2 className="mt-1 text-2xl font-semibold tracking-tight text-slate-900">Scheduled endpoints</h2>
          <p className="mt-1 text-sm text-slate-500">Create, pause, edit, or delete a task.</p>
        </div>
        <Link to="/tasks/new" className="btn-primary self-start">
          <PlusIcon className="h-4 w-4" />
          Create task
        </Link>
      </div>

      {error && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          {error}
        </div>
      )}

      <div className="card p-3">
        <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
          <label className="relative flex-1">
            <span className="sr-only">Search tasks</span>
            <SearchIcon className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              className="input pl-9"
              placeholder="Search by name, URL, or id"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </label>
          <select
            className="input sm:w-44"
            value={status}
            onChange={(event) => setStatus(event.target.value === 'all' ? 'all' : event.target.value as TaskStatus)}
            aria-label="Filter by status"
          >
            <option value="all">All statuses</option>
            <option value="active">Active</option>
            <option value="paused">Paused</option>
          </select>
        </div>
      </div>

      <section className="card overflow-hidden">
        {loading ? (
          <div className="space-y-3 p-5">
            {[0, 1, 2, 3].map((item) => (
              <div key={item} className="h-12 animate-pulse rounded-xl bg-slate-100" />
            ))}
          </div>
        ) : filtered.length === 0 ? (
          <div className="flex flex-col items-center justify-center px-6 py-16 text-center">
            <span className="grid h-12 w-12 place-items-center rounded-2xl bg-slate-100 text-slate-400">
              <SearchIcon className="h-6 w-6" />
            </span>
            <p className="mt-4 text-sm font-semibold text-slate-800">
              {tasks.length === 0 ? 'No tasks yet' : 'No matching tasks'}
            </p>
            <p className="mt-1 max-w-sm text-sm text-slate-500">
              {tasks.length === 0
                ? 'Create your first task to schedule an HTTP call.'
                : 'Try a different search or status filter.'}
            </p>
            {tasks.length === 0 && (
              <Link to="/tasks/new" className="btn-primary mt-5">
                <PlusIcon className="h-4 w-4" />
                Create task
              </Link>
            )}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr>
                  <th className="table-head">Task</th>
                  <th className="table-head">Status</th>
                  <th className="table-head">Priority</th>
                  <th className="table-head">Schedule</th>
                  <th className="table-head">Next run</th>
                  <th className="table-head text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((task) => (
                  <tr key={task.id} className="group hover:bg-slate-50/70">
                    <td className="table-cell">
                      <div className="flex items-center gap-3">
                        <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-slate-100 text-xs font-bold uppercase text-slate-500">
                          {task.name.slice(0, 1)}
                        </span>
                        <div className="min-w-0">
                          <Link to={`/tasks/${task.id}`} className="block truncate font-semibold text-slate-900 hover:text-indigo-600">
                            {task.name}
                          </Link>
                          <p className="truncate text-xs text-slate-400">{task.request.url}</p>
                        </div>
                      </div>
                    </td>
                    <td className="table-cell"><StatusBadge status={task.status} /></td>
                    <td className="table-cell"><PriorityBadge priority={task.priority} /></td>
                    <td className="table-cell text-slate-600">
                      {task.trigger_type !== 'cron' ? (
                        <span className="rounded-md bg-slate-100 px-2 py-0.5 text-xs font-medium capitalize text-slate-600">
                          {task.trigger_type.replace('_', ' ')}
                        </span>
                      ) : task.cron ? (
                        <span className="font-mono text-xs">{task.cron}<span className="ml-1 font-sans text-slate-400">{task.timezone}</span></span>
                      ) : task.at ? (
                        `once · ${formatDate(task.at)}`
                      ) : (
                        'now'
                      )}
                    </td>
                    <td className="table-cell text-slate-500">{formatDate(task.next_run_at)}</td>
                    <td className="table-cell">
                      <div className="flex items-center justify-end gap-1">
                        <Link
                          to={`/tasks/${task.id}/edit`}
                          className="rounded-lg p-2 text-slate-400 transition hover:bg-indigo-50 hover:text-indigo-600"
                          title="Edit"
                          aria-label={`Edit ${task.name}`}
                        >
                          <PencilIcon className="h-4 w-4" />
                        </Link>
                        {task.status === 'active' ? (
                          <button
                            type="button"
                            className="rounded-lg p-2 text-slate-400 transition hover:bg-amber-50 hover:text-amber-600"
                            disabled={busy === task.id}
                            onClick={() => void pause(task)}
                            title="Pause"
                            aria-label={`Pause ${task.name}`}
                          >
                            <PauseIcon className="h-4 w-4" />
                          </button>
                        ) : (
                          <button
                            type="button"
                            className="rounded-lg p-2 text-slate-400 transition hover:bg-emerald-50 hover:text-emerald-600"
                            disabled={busy === task.id}
                            onClick={() => void resume(task)}
                            title="Resume"
                            aria-label={`Resume ${task.name}`}
                          >
                            <PlayIcon className="h-4 w-4" />
                          </button>
                        )}
                        <button
                          type="button"
                          className="rounded-lg p-2 text-slate-400 transition hover:bg-red-50 hover:text-red-600"
                          disabled={busy === task.id}
                          onClick={() => void remove(task)}
                          title="Delete"
                          aria-label={`Delete ${task.name}`}
                        >
                          <TrashIcon className="h-4 w-4" />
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
