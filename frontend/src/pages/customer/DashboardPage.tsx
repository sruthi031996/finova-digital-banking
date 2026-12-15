import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Navigate, Link } from 'react-router-dom'
import { Wallet, CreditCard, ArrowRight, RefreshCw } from 'lucide-react'
import { useAuth } from '@/features/auth/session'
import { getAccounts } from '@/features/accounts/accounts-api'
import { apiError } from '@/api/client'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
const money = (amount: number, currency = 'USD') => new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(amount)
export function DashboardPage({ accountsOnly = false }: { accountsOnly?: boolean }) {
  const { session } = useAuth()
  const [page, setPage] = useState(0)
  const customerId = session?.user.customerId
  const staff = session?.user.roles.some(role => role === 'ADMIN' || role === 'BANKER')
  const query = useQuery({ queryKey: ['accounts', session?.user.id, customerId, page], enabled: Boolean(customerId && session && !staff), queryFn: ({ signal }) => getAccounts(customerId!, session!.accessToken, page, signal), retry: false })
  if (!session) return <Navigate to="/login" replace />
  if (staff) return accountsOnly ? <Navigate to="/dashboard" replace /> : <section className="space-y-4"><h1 className="text-3xl font-bold">Staff overview</h1><p>{session.user.email}</p><p>Role: {session.user.roles.join(', ')}</p><p className="text-muted-foreground">Customer and account administration will be added in the staff module.</p></section>
  if (!customerId) return <p role="alert">No customer profile is linked to this user.</p>
  const accounts = query.data?.content ?? []
  return <section className="mx-auto max-w-6xl space-y-7">
    <header className="flex flex-wrap items-center justify-between gap-3"><div><p className="text-sm text-muted-foreground">Finova / {accountsOnly ? 'Accounts' : 'Overview'}</p><h1 className="mt-2 text-3xl font-bold">{accountsOnly ? 'Your accounts' : 'Welcome back'}</h1><p className="text-muted-foreground">{session.user.email}</p></div><Button variant="outline" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={16}/> Refresh</Button></header>
    {query.isPending ? <p role="status">Loading accounts…</p> : query.isError ? <div role="alert" className="rounded-xl border p-5 text-red-700">{apiError(query.error)} <Button variant="outline" onClick={() => void query.refetch()}>Try again</Button></div> : <>
      {!accountsOnly && <div className="grid gap-4 sm:grid-cols-2"><Card className="bg-[#102b46] text-white"><CardContent className="space-y-3 p-6"><Wallet className="text-teal-300"/><p className="text-sm text-slate-200">{query.data.totalPages > 1 ? 'Balance on this page' : 'Total account balance'}</p><p className="text-3xl font-bold">{money(accounts.reduce((sum, account) => sum + Number(account.balance), 0))}</p></CardContent></Card><Card><CardContent className="space-y-3 p-6"><CreditCard/><p className="text-sm text-muted-foreground">Total accounts</p><p className="text-3xl font-bold">{query.data.totalElements}</p></CardContent></Card></div>}
      <div className="flex items-center justify-between"><h2 className="text-xl font-semibold">Bank accounts</h2>{!accountsOnly && <Link to="/accounts" className="flex items-center gap-1 text-sm text-teal-700">View accounts <ArrowRight size={16}/></Link>}</div>
      {accounts.length === 0 ? <Card><CardContent className="space-y-2 p-8 text-center"><Wallet className="mx-auto text-muted-foreground"/><h3 className="font-semibold">No accounts yet</h3><p className="text-sm text-muted-foreground">A banker or administrator must open an account for you.</p></CardContent></Card> : <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">{accounts.map(account => <Card key={account.id}><CardContent className="space-y-4 p-6"><div className="flex items-center justify-between"><CreditCard className="text-teal-700"/><Badge variant="outline">{account.status}</Badge></div><div><h3 className="font-semibold">{account.accountType === 'CHECKING' ? 'Checking' : 'Savings'}</h3><p className="text-sm text-muted-foreground">•••• {account.accountNumber.slice(-4)}</p></div><p className="text-2xl font-bold">{money(Number(account.balance), account.currency)}</p></CardContent></Card>)}</div>}
      {query.data.totalPages > 1 && <div className="flex items-center gap-3"><Button variant="outline" disabled={page === 0} onClick={() => setPage(p => p-1)}>Previous</Button><span>Page {page+1} of {query.data.totalPages}</span><Button variant="outline" disabled={query.data.last} onClick={() => setPage(p => p+1)}>Next</Button></div>}
    </>}
  </section>
}
