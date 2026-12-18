import { NotificationBell } from '@/features/notifications/NotificationBell'
import { Landmark, LayoutDashboard, Wallet, LogOut, ArrowLeftRight, FileText, UserRound } from 'lucide-react'
import { Navigate, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '@/features/auth/session'
import { Button } from '@/components/ui/button'
export function DashboardLayout() {
  const { session, signOut } = useAuth()
  if (!session) return <Navigate to="/login" replace />
  const staff = session.user.roles.some(role => role === 'ADMIN' || role === 'BANKER')
  return <div className="min-h-screen md:grid md:grid-cols-[240px_1fr]">
    <aside className="flex flex-col gap-6 bg-[#102b46] p-5 text-white md:sticky md:top-0 md:h-screen">
      <div className="flex items-center gap-3 text-xl font-bold"><Landmark className="text-teal-300" /> Finova</div>
      <nav aria-label="Main navigation" className="flex flex-wrap gap-2 md:flex-col">
        <NavLink end to="/dashboard" className={({isActive}) => `flex items-center gap-3 rounded-lg p-3 text-sm ${isActive ? 'bg-white/15' : 'hover:bg-white/10'}`}><LayoutDashboard size={18}/> Overview</NavLink>
        {!staff && <NavLink to="/accounts" className={({isActive}) => `flex items-center gap-3 rounded-lg p-3 text-sm ${isActive ? 'bg-white/15' : 'hover:bg-white/10'}`}><Wallet size={18}/> Accounts</NavLink>}
      {!staff && <NavLink to="/transactions" className={({isActive}) => `flex items-center gap-3 rounded-lg p-3 text-sm ${isActive ? 'bg-white/15' : 'hover:bg-white/10'}`}><ArrowLeftRight size={18}/> Transactions</NavLink>}
        {!staff && <NavLink to="/statements" className={({isActive}) => `flex items-center gap-3 rounded-lg p-3 text-sm ${isActive ? 'bg-white/15' : 'hover:bg-white/10'}`}><FileText size={18}/> Statements</NavLink>}
        {staff && <NavLink to="/staff" className="rounded-lg p-3 text-sm hover:bg-white/10">Customers & accounts</NavLink>}
      <NavLink to="/profile" className={({isActive}) => `flex items-center gap-3 rounded-lg p-3 text-sm ${isActive ? 'bg-white/15' : 'hover:bg-white/10'}`}><UserRound size={18}/> Profile & security</NavLink>
      </nav>
      <div className="mt-auto space-y-3"><p className="break-all text-xs text-slate-300">{session.user.email}</p><Button variant="outline" className="w-full bg-white text-[#102b46]" onClick={() => void signOut()}><LogOut size={16}/> Sign out</Button><p className="text-xs text-slate-300">Educational simulation · No real funds</p></div>
    </aside>
    <main className="min-w-0 p-5 md:p-10">{!staff && <NotificationBell session={session} />}<Outlet /></main>
  </div>
}
