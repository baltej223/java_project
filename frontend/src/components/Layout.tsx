import type { ComponentType, SVGProps } from 'react'
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { clearSession, getTenant, getUsername } from '../api'
import {
  AlertIcon,
  GridIcon,
  ListIcon,
  LogoIcon,
  LogoutIcon,
  PlusIcon,
} from './Icons'

type NavItem = {
  to: string
  label: string
  icon: ComponentType<SVGProps<SVGSVGElement>>
}

const navItems: NavItem[] = [
  { to: '/', label: 'Overview', icon: GridIcon },
  { to: '/tasks', label: 'Tasks', icon: ListIcon },
  { to: '/dlq', label: 'Dead letter queue', icon: AlertIcon },
]

function pageTitle(pathname: string): string {
  if (pathname === '/') return 'Overview'
  if (pathname === '/tasks') return 'Tasks'
  if (pathname === '/tasks/new') return 'New task'
  if (pathname.endsWith('/edit')) return 'Edit task'
  if (pathname.startsWith('/tasks/')) return 'Task detail'
  if (pathname === '/dlq') return 'Dead letter queue'
  return 'Chroner'
}

function isActive(pathname: string, to: string): boolean {
  if (to === '/') return pathname === '/'
  if (to === '/tasks') {
    return pathname === '/tasks' || (pathname.startsWith('/tasks/') && !pathname.startsWith('/tasks/new'))
  }
  return pathname === to
}

export function Layout() {
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const tenant = getTenant()
  const username = getUsername()
  const title = pageTitle(pathname)

  function logout() {
    clearSession()
    navigate('/login', { replace: true })
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-slate-800/80 bg-slate-950 lg:flex">
        <div className="flex h-20 items-center gap-3 px-6">
          <span className="grid h-10 w-10 place-items-center rounded-2xl bg-gradient-to-br from-indigo-500 via-indigo-400 to-cyan-400 text-white shadow-lg shadow-indigo-950/50">
            <LogoIcon className="h-5 w-5" />
          </span>
          <span>
            <span className="block text-[15px] font-semibold tracking-tight text-white">Chroner</span>
            <span className="block text-[11px] text-slate-500">Job scheduler</span>
          </span>
        </div>

        <nav className="flex-1 space-y-1 px-3 py-4">
          <p className="px-3 pb-2 text-[10px] font-semibold uppercase tracking-[0.18em] text-slate-600">
            Workspace
          </p>
          {navItems.map((item) => {
            const Icon = item.icon
            const active = isActive(pathname, item.to)
            return (
              <Link
                key={item.to}
                to={item.to}
                className={`group flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition ${
                  active
                    ? 'bg-slate-800 text-white shadow-sm'
                    : 'text-slate-400 hover:bg-slate-900 hover:text-slate-100'
                }`}
              >
                <Icon className={`h-[18px] w-[18px] ${active ? 'text-indigo-300' : 'text-slate-500 group-hover:text-slate-300'}`} />
                {item.label}
              </Link>
            )
          })}
        </nav>

        <div className="border-t border-slate-800/80 p-3">
          <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-3">
            <div className="flex items-center gap-3">
              <div className="grid h-9 w-9 shrink-0 place-items-center rounded-full bg-gradient-to-br from-slate-700 to-slate-800 text-xs font-bold uppercase text-slate-200">
                {(username || 'U').slice(0, 1)}
              </div>
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-medium text-slate-100">{username || 'user'}</p>
                <p className="truncate text-[11px] text-slate-500">{tenant || 'tenant'}</p>
              </div>
              <button
                type="button"
                onClick={logout}
                title="Logout"
                aria-label="Logout"
                className="rounded-lg p-1.5 text-slate-500 transition hover:bg-slate-800 hover:text-slate-200"
              >
                <LogoutIcon className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>
      </aside>

      <header className="sticky top-0 z-20 border-b border-slate-800 bg-slate-950 text-white lg:hidden">
        <div className="flex items-center justify-between px-4 py-3">
          <Link to="/" className="flex items-center gap-2">
            <span className="grid h-8 w-8 place-items-center rounded-xl bg-gradient-to-br from-indigo-500 to-cyan-400">
              <LogoIcon className="h-4 w-4" />
            </span>
            <span className="text-sm font-semibold">Chroner</span>
          </Link>
          <div className="flex items-center gap-3">
            <span className="text-xs text-slate-400">{username}@{tenant}</span>
            <button type="button" onClick={logout} aria-label="Logout" className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800">
              <LogoutIcon className="h-4 w-4" />
            </button>
          </div>
        </div>
        <nav className="flex gap-1 overflow-x-auto px-3 pb-2">
          {navItems.map((item) => (
            <Link
              key={item.to}
              to={item.to}
              className={`whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-medium ${
                isActive(pathname, item.to) ? 'bg-slate-800 text-white' : 'text-slate-400'
              }`}
            >
              {item.label}
            </Link>
          ))}
        </nav>
      </header>

      <div className="lg:pl-64">
        <header className="sticky top-0 z-10 border-b border-slate-200/70 bg-slate-50/85 backdrop-blur">
          <div className="mx-auto flex max-w-6xl items-center justify-between gap-4 px-4 py-4 sm:px-6 lg:px-8">
            <div>
              <p className="eyebrow">Control room</p>
              <h1 className="mt-0.5 text-xl font-semibold tracking-tight text-slate-900 sm:text-2xl">{title}</h1>
            </div>
            <Link to="/tasks/new" className="btn-primary shrink-0">
              <PlusIcon className="h-4 w-4" />
              <span className="hidden sm:inline">New task</span>
            </Link>
          </div>
        </header>
        <main className="mx-auto max-w-6xl px-4 py-6 sm:px-6 sm:py-8 lg:px-8">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
