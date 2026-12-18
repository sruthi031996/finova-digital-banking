import { useRef, useState, type FormEvent } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Navigate } from 'react-router-dom'
import { toast } from 'sonner'
import { useAuth } from '@/features/auth/session'
import { getAccounts } from '@/features/accounts/accounts-api'
import { history, moveMoney, type Kind, type Movement } from '@/features/transactions/transactions-api'
import { apiError } from '@/api/client'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Card, CardContent } from '@/components/ui/card'
const control = 'w-full rounded-md border bg-background p-2 text-sm'
const money = (value: number, currency = 'USD') => new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(value)
export function TransactionsPage() {
  const { session } = useAuth()
  const qc = useQueryClient()
  const [kind, setKind] = useState<Kind>('DEPOSIT')
  const [account, setAccount] = useState('')
  const [destination, setDestination] = useState('')
  const [amount, setAmount] = useState('')
  const [description, setDescription] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState<{ movement: Movement; key: string } | null>(null)
  const lock = useRef(false)
  const [historyAccount, setHistoryAccount] = useState('')
  const [filter, setFilter] = useState('')
  const [page, setPage] = useState(0)
  const allowed = Boolean(session?.user.customerId && session.user.roles.includes('CUSTOMER') && !session.user.roles.some(r => r === 'ADMIN' || r === 'BANKER'))
  const accounts = useQuery({ queryKey: ['accounts', session?.user.id, session?.user.customerId, 'all'], enabled: allowed, retry: false, queryFn: async ({signal}) => {
    const first = await getAccounts(session!.user.customerId!, session!.accessToken, 0, signal)
    const result = [...first.content]
    for (let i = 1; i < first.totalPages; i++) result.push(...(await getAccounts(session!.user.customerId!, session!.accessToken, i, signal)).content)
    return result
  } })
  const records = useQuery({ queryKey: ['history', session?.user.id, historyAccount, filter, page], enabled: allowed && !!historyAccount, retry: false, queryFn: ({signal}) => history(historyAccount, filter, page, session!.accessToken, signal) })
  if (!session) return <Navigate to="/login" replace />
  if (!allowed) return <Navigate to="/dashboard" replace />
  const active = (accounts.data ?? []).filter(a => a.status === 'ACTIVE')
  async function submit(e: FormEvent) {
    e.preventDefault()
    if (lock.current || !session) return
    setError('')
    if (!attempt && (!active.some(a => a.id === account) || !/^\d{1,17}(\.\d{1,2})?$/.test(amount) || Number(amount) <= 0 || (kind === 'TRANSFER' && (destination === account || !active.some(a => a.id === destination))))) { setError('Choose valid active accounts and enter a positive amount with at most two decimal places.'); return }
    const request = attempt ?? { movement: { kind, accountId: account, destinationAccountId: destination, amount, description }, key: crypto.randomUUID() }
    lock.current = true; setBusy(true); setAttempt(request)
    try {
      const result = await moveMoney(request.movement, request.key, session.accessToken)
      setAttempt(null); setAmount(''); setDescription(''); toast.success(`Transaction completed: ${result.referenceNumber}`)
      await Promise.all([qc.invalidateQueries({queryKey: ['accounts']}), qc.invalidateQueries({queryKey: ['history']})])
    } catch (err) { setError(`${apiError(err)} Retry uses the same request and idempotency key.`) }
    finally { lock.current = false; setBusy(false) }
  }
  return <section className="mx-auto max-w-6xl space-y-6">
    <header><p className="text-sm text-muted-foreground">Finova / Transactions</p><h1 className="text-3xl font-bold">Move money</h1><p className="text-muted-foreground">Simulated funds only. Transfers are between your own accounts.</p></header>
    {accounts.isPending && <p role="status">Loading accounts…</p>}{accounts.isError && <p role="alert">{apiError(accounts.error)}</p>}
    <Card><CardContent className="p-6"><form onSubmit={submit} className="space-y-4 max-w-xl">
      <fieldset disabled={busy || !!attempt} className="space-y-4">
        <label className="block space-y-1">Operation<select className={control} value={kind} onChange={e => {setKind(e.target.value as Kind); setDestination('')}}><option value="DEPOSIT">Deposit</option><option value="WITHDRAWAL">Withdrawal</option><option value="TRANSFER">Transfer</option></select></label>
        <label className="block space-y-1">{kind === 'TRANSFER' ? 'From account' : 'Account'}<select aria-label={kind === 'TRANSFER' ? 'From account' : 'Account'} className={control} required value={account} onChange={e => {setAccount(e.target.value); setDestination('')}}><option value="">Select account</option>{active.map(a => <option key={a.id} value={a.id}>{a.accountType} •••• {a.accountNumber.slice(-4)} — {money(a.balance)}</option>)}</select></label>
        {kind === 'TRANSFER' && <label className="block space-y-1">To account<select className={control} required value={destination} onChange={e => setDestination(e.target.value)}><option value="">Select destination</option>{active.filter(a => a.id !== account).map(a => <option key={a.id} value={a.id}>{a.accountType} •••• {a.accountNumber.slice(-4)}</option>)}</select></label>}
        <label className="block space-y-1">Amount (USD)<Input required inputMode="decimal" value={amount} onChange={e => setAmount(e.target.value)} placeholder="0.00" /></label>
        <label className="block space-y-1">Description (optional)<Input maxLength={255} value={description} onChange={e => setDescription(e.target.value)} /></label>
      </fieldset>
      {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
      <Button type="submit" disabled={busy || (!attempt && active.length === 0)}>{busy ? 'Processing…' : attempt ? 'Retry same transaction' : 'Submit transaction'}</Button>
      {attempt && !busy && <div className="space-y-2"><p className="text-sm text-muted-foreground">Check your history before abandoning a request whose outcome is unknown. Retrying the same request is safer.</p><Button type="button" variant="outline" onClick={() => {if(window.confirm('Have you checked transaction history? Abandon this retry?')) {setAttempt(null);setError('');setAmount('')}}}>Abandon retry</Button></div>}
      {!active.length && accounts.isSuccess && <p>No active accounts. Ask a banker to open an account.</p>}
    </form></CardContent></Card>
    <Card><CardContent className="space-y-4 p-6"><h2 className="text-xl font-semibold">Transaction history</h2><div className="grid gap-3 sm:grid-cols-2"><label>Account<select aria-label="History account" className={control} value={historyAccount} onChange={e => {setHistoryAccount(e.target.value);setPage(0)}}><option value="">Select account</option>{(accounts.data ?? []).map(a => <option key={a.id} value={a.id}>{a.accountType} •••• {a.accountNumber.slice(-4)}</option>)}</select></label><label>Type<select className={control} value={filter} onChange={e => {setFilter(e.target.value);setPage(0)}}><option value="">All types</option><option>DEPOSIT</option><option>WITHDRAWAL</option><option>TRANSFER</option></select></label></div>
    {!historyAccount ? <p>Select an account to view its history.</p> : records.isPending ? <p role="status">Loading history…</p> : records.isError ? <p role="alert">{apiError(records.error)}</p> : <><div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b"><th className="p-2">Date</th><th className="p-2">Reference / type</th><th className="p-2">Amount</th><th className="p-2">Balance after</th></tr></thead><tbody>{records.data.content.map(r => <tr key={r.entryId} className="border-b"><td className="p-2">{new Date(r.createdAt).toLocaleString()}</td><td className="p-2">{r.referenceNumber}<br/>{r.transactionType}</td><td className="p-2">{r.entryType === 'DEBIT' ? '−' : '+'}{money(r.amount,r.currency)}</td><td className="p-2">{money(r.balanceAfter,r.currency)}</td></tr>)}</tbody></table></div>{!records.data.content.length && <p>No transactions found.</p>}<div className="flex items-center gap-3"><Button variant="outline" disabled={!page} onClick={() => setPage(p=>p-1)}>Previous</Button><span>Page {page+1}</span><Button variant="outline" disabled={records.data.last} onClick={() => setPage(p=>p+1)}>Next</Button></div></>}
    </CardContent></Card>
  </section>
}
