import { Landmark, ShieldCheck, ArrowLeftRight, Wallet } from 'lucide-react'
import { Link, Outlet } from 'react-router-dom'

export function AuthLayout() {
  return (
    <main className="grid min-h-dvh lg:grid-cols-2">
      <aside className="hidden flex-col justify-between bg-[#102b46] p-12 text-white lg:flex xl:p-16">
        <Link to="/login" className="flex items-center gap-3 text-2xl font-semibold">
          <Landmark className="size-8 text-teal-300" /> Finova
        </Link>
        <div className="max-w-lg space-y-8">
          <p className="text-sm font-semibold uppercase tracking-widest text-teal-300">Digital banking</p>
          <h1 className="text-5xl font-semibold leading-tight tracking-tight">Your money. Your future. In your hands.</h1>
          <p className="text-lg text-slate-300">A simpler way to explore everyday banking.</p>
          <div className="space-y-5 text-slate-200">
            <p className="flex items-center gap-3"><Wallet className="size-5 text-teal-300" /> Manage your accounts</p>
            <p className="flex items-center gap-3"><ArrowLeftRight className="size-5 text-teal-300" /> Move money between your accounts</p>
            <p className="flex items-center gap-3"><ShieldCheck className="size-5 text-teal-300" /> Explore secure authentication</p>
          </div>
        </div>
        <p className="text-sm text-slate-300">Portfolio banking simulation · No real funds</p>
      </aside>
      <section className="flex flex-col items-center justify-center bg-background px-6 py-12 sm:px-12">
        <Link to="/login" className="mb-8 flex items-center gap-2 text-xl font-semibold lg:hidden"><Landmark className="size-6 text-primary" /> Finova</Link>
        <div className="w-full max-w-md"><Outlet /></div>
        <p className="mt-10 text-center text-xs text-muted-foreground">Finova Digital Banking · Educational simulation</p>
      </section>
    </main>
  )
}
