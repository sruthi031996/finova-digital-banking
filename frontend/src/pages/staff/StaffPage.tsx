import { useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { api, apiError } from '@/api/client'
import { useAuth, type Session } from '@/features/auth/session'
import { getAccounts, type Account } from '@/features/accounts/accounts-api'
import { history } from '@/features/transactions/transactions-api'
import { DashboardPage } from '@/pages/customer/DashboardPage'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'

type Customer = { id: string; firstName: string; lastName: string; email: string; status: string }
type Page<T> = { content: T[]; last: boolean }
type StaffAccount = Account & { version: number }
const isStaff = (session: Session) => session.user.roles.some(r => r === 'BANKER' || r === 'ADMIN')
const money = (n: number) => new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(n)
export function StaffOverview() {
  const { session } = useAuth()
  return session && isStaff(session) ? <Navigate to="/staff" replace /> : <DashboardPage />
}
export function StaffPage() {
  const { session } = useAuth()
  if (!session) return <Navigate to="/login" replace />
  if (!isStaff(session)) return <Navigate to="/dashboard" replace />
  return <Workspace session={session} />
}
function Workspace({ session }: { session: Session }) {
  const [search, setSearch] = useState('')
  const [term, setTerm] = useState('')
  const [page, setPage] = useState(0)
  const [customer, setCustomer] = useState<Customer | null>(null)
  const headers = { Authorization: `Bearer ${session.accessToken}` }
  const customers = useQuery({ queryKey: ['staff-customers', session.user.id, term, page], queryFn: async ({ signal }) => (await api.get<{ data: Page<Customer> }>(term ? '/customers/search' : '/customers', { headers, signal, params: { page, size: 20, ...(term ? { lastName: term } : {}) } })).data.data, retry: false })
  return <section className="mx-auto max-w-6xl space-y-6"><header><p className="text-sm text-muted-foreground">Finova / Staff</p><h1 className="text-3xl font-bold">Customer & account management</h1><p className="text-muted-foreground">{session.user.roles.join(', ')} · Simulated banking</p></header>
    <form className="flex flex-wrap gap-2" onSubmit={e => { e.preventDefault(); setTerm(search.trim()); setPage(0) }}><Input aria-label="Search by last name" placeholder="Search by last name" value={search} onChange={e => setSearch(e.target.value)} className="max-w-sm"/><Button type="submit">Search</Button><Button type="button" variant="outline" onClick={() => { setSearch(''); setTerm(''); setPage(0) }}>Clear</Button></form>
    {customers.isPending ? <p role="status">Loading customers…</p> : customers.isError ? <p role="alert">{apiError(customers.error)}</p> : <><div className="overflow-x-auto rounded-xl border bg-card"><table className="w-full text-left text-sm"><thead><tr className="border-b"><th className="p-3">Customer</th><th className="p-3">Email</th><th className="p-3">Status</th><th className="p-3">Action</th></tr></thead><tbody>{customers.data.content.map(c => <tr key={c.id} className="border-b"><td className="p-3">{c.firstName} {c.lastName}</td><td className="p-3">{c.email}</td><td className="p-3">{c.status}</td><td className="p-3"><Button variant="outline" onClick={() => setCustomer(c)}>Manage</Button></td></tr>)}</tbody></table>{!customers.data.content.length && <p className="p-4">No customers found.</p>}</div><div className="flex gap-2"><Button variant="outline" disabled={!page} onClick={() => setPage(p => p-1)}>Previous</Button><Button variant="outline" disabled={customers.data.last} onClick={() => setPage(p => p+1)}>Next</Button></div></>}
    {customer && <Accounts key={customer.id} customer={customer} session={session}/>}
  </section>
}
function Accounts({ customer, session }: { customer: Customer; session: Session }) {
  const qc = useQueryClient()
  const [type, setType] = useState<'CHECKING' | 'SAVINGS'>('CHECKING')
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState('')
  const [historyPage, setHistoryPage] = useState(0)
  const headers = { Authorization: `Bearer ${session.accessToken}` }
  const key = ['staff-accounts', session.user.id, customer.id]
  const accounts = useQuery({ queryKey: [...key, page], queryFn: ({ signal }) => getAccounts(customer.id, session.accessToken, page, signal), retry: false })
  const refresh = () => qc.invalidateQueries({ queryKey: key })
  const create = useMutation({ mutationFn: () => api.post('/accounts', { customerId: customer.id, accountType: type }, { headers }), onSuccess: async () => { toast.success('Account opened'); await refresh() }, onError: e => toast.error(apiError(e)) })
  const change = useMutation({ mutationFn: ({ account, status }: { account: StaffAccount; status: Account['status'] }) => api.patch(`/accounts/${account.id}/status`, { status, version: account.version }, { headers }), onSuccess: async () => { toast.success('Account status updated'); await refresh() }, onError: e => { toast.error(apiError(e)); void refresh() } })
  const entries = useQuery({ queryKey: ['staff-history', session.user.id, selected, historyPage], enabled: Boolean(selected), queryFn: ({ signal }) => history(selected, '', historyPage, session.accessToken, signal), retry: false })
  return <div className="space-y-4 rounded-xl border bg-card p-5"><h2 className="text-xl font-semibold">Accounts for {customer.firstName} {customer.lastName}</h2><p className="text-sm text-muted-foreground">{customer.email} · {customer.status}</p><form className="flex flex-wrap items-end gap-3" onSubmit={e => { e.preventDefault(); if (!create.isPending) create.mutate() }}><label className="grid gap-1 text-sm">Account type<select className="rounded-md border bg-background p-2" value={type} onChange={e => setType(e.target.value as typeof type)}><option value="CHECKING">Checking</option><option value="SAVINGS">Savings</option></select></label><Button disabled={create.isPending || customer.status !== 'ACTIVE'}>Open account</Button></form>
  {accounts.isPending ? <p>Loading accounts…</p> : accounts.isError ? <p role="alert">{apiError(accounts.error)}</p> : <><div className="grid gap-3 lg:grid-cols-2">{accounts.data.content.map(a => { const account = a as StaffAccount; return <div key={a.id} className="space-y-3 rounded-lg border p-4"><h3 className="font-semibold">{a.accountType} · •••• {a.accountNumber.slice(-4)}</h3><p>{money(a.balance)} · {a.status}</p><div className="flex flex-wrap gap-2"><Button variant="outline" onClick={() => { setSelected(a.id); setHistoryPage(0) }}>History</Button>{a.status !== 'CLOSED' && (['ACTIVE','FROZEN','CLOSED'] as const).filter(s => s !== a.status).map(status => <Button key={status} variant="outline" disabled={change.isPending || (status === 'CLOSED' && Number(a.balance) !== 0)} onClick={() => { if (window.confirm(`Change account status to ${status}?`)) change.mutate({ account, status }) }}>{status === 'ACTIVE' ? 'Activate' : status === 'FROZEN' ? 'Freeze' : 'Close'}</Button>)}</div></div> })}</div>{!accounts.data.content.length && <p>No accounts yet.</p>}<div className="flex gap-2"><Button variant="outline" disabled={!page} onClick={() => setPage(p => p-1)}>Previous</Button><Button variant="outline" disabled={accounts.data.last} onClick={() => setPage(p => p+1)}>Next</Button></div></>}
  {selected && <section className="space-y-3"><h3 className="font-semibold">Selected account history</h3>{entries.isPending ? <p>Loading history…</p> : entries.isError ? <p role="alert">{apiError(entries.error)}</p> : <><div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr><th>Reference</th><th>Type</th><th>Amount</th><th>Date</th></tr></thead><tbody>{entries.data.content.map(e => <tr className="border-t" key={e.entryId}><td className="py-2">{e.referenceNumber}</td><td>{e.transactionType} / {e.entryType}</td><td>{money(e.amount)}</td><td>{new Date(e.createdAt).toLocaleString()}</td></tr>)}</tbody></table></div>{!entries.data.content.length && <p>No transactions.</p>}<div className="flex gap-2"><Button variant="outline" disabled={!historyPage} onClick={() => setHistoryPage(p => p-1)}>Previous</Button><Button variant="outline" disabled={entries.data.last} onClick={() => setHistoryPage(p => p+1)}>Next</Button></div></>}</section>}
  </div>
}
