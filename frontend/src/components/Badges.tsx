import type { JobStatus, Priority, TaskStatus } from '../types'

const statusStyles: Record<string, string> = {
  active: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  paused: 'bg-amber-50 text-amber-700 ring-amber-200',
  deleted: 'bg-slate-100 text-slate-500 ring-slate-200',
  pending: 'bg-sky-50 text-sky-700 ring-sky-200',
  running: 'bg-indigo-50 text-indigo-700 ring-indigo-200',
  succeeded: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  dead: 'bg-red-50 text-red-700 ring-red-200',
}

const priorityStyles: Record<Priority, string> = {
  critical: 'bg-red-50 text-red-700 ring-red-200',
  high: 'bg-orange-50 text-orange-700 ring-orange-200',
  normal: 'bg-slate-50 text-slate-600 ring-slate-200',
  low: 'bg-slate-50 text-slate-500 ring-slate-200',
}

export function StatusBadge({ status }: { status: TaskStatus | JobStatus }) {
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-[11px] font-semibold capitalize ring-1 ring-inset ${statusStyles[status] ?? 'bg-slate-100 text-slate-700 ring-slate-200'}`}>
      <span className="h-1.5 w-1.5 rounded-full bg-current opacity-70" />
      {status}
    </span>
  )
}

export function PriorityBadge({ priority }: { priority: Priority }) {
  return (
    <span className={`inline-flex rounded-full px-2.5 py-1 text-[11px] font-semibold capitalize ring-1 ring-inset ${priorityStyles[priority]}`}>
      {priority}
    </span>
  )
}
