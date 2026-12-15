import { useState, type FormEvent } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Navigate } from 'react-router-dom'
import { useAuth } from '@/features/auth/session'
import { getAccounts } from '@/features/accounts/accounts-api'
import { getStatement, type Statement } from '@/features/statements/statements-api'
import { apiError } from '@/api/client'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
const money = (n: number, currency: string) => new Intl.NumberFormat('en-US', {style:'currency', currency}).format(n)
const day = (d: Date) => d.toISOString().slice(0,10)
const cell = (value: unknown) => { const s = String(value ?? ''); return '"' + (/^[\s]*[=+\-@\t\r]/.test(s) ? "'" + s : s).replaceAll('"','""') + '"' }
function download(s: Statement) {
  const rows = [['Account', s.accountNumber], ['Currency',s.currency], ['Start UTC',s.startDate], ['End UTC (exclusive)',s.endDate], ['Opening balance',s.openingBalance], ['Closing balance',s.closingBalance], ['Credits',s.totalCredits], ['Debits',s.totalDebits], [], ['Date UTC','Reference','Type','Direction','Amount','Balance after'], ...s.entries.map(e=>[e.createdAt,e.referenceNumber,e.transactionType,e.entryType,e.amount,e.balanceAfter])]
  const url = URL.createObjectURL(new Blob([rows.map(r=>r.map(cell).join(',')).join('\r\n')],{type:'text/csv;charset=utf-8'}))
  const a = document.createElement('a'); a.href=url; a.download='finova-statement.csv'; a.click(); setTimeout(()=>URL.revokeObjectURL(url),1000)
}
export function StatementsPage() {
  const {session} = useAuth()
  const allowed = Boolean(session?.user.customerId && session.user.roles.includes('CUSTOMER') && !session.user.roles.some(r=>r==='BANKER'||r==='ADMIN'))
  const [account,setAccount]=useState('')
  const [start,setStart]=useState(()=>day(new Date(Date.now()-30*86400000)))
  const [end,setEnd]=useState(()=>day(new Date()))
  const [error,setError]=useState('')
  const [request,setRequest]=useState<{account:string;start:string;end:string;run:number}|null>(null)
  const accounts=useQuery({queryKey:['accounts',session?.user.id,session?.user.customerId,'all'],enabled:allowed,retry:false,queryFn:async({signal})=>{const first=await getAccounts(session!.user.customerId!,session!.accessToken,0,signal);const result=[...first.content];for(let i=1;i<first.totalPages;i++)result.push(...(await getAccounts(session!.user.customerId!,session!.accessToken,i,signal)).content);return result}})
  const statement=useQuery({queryKey:['statement',session?.user.id,request],enabled:allowed&&!!request,retry:false,queryFn:({signal})=>getStatement(request!.account,request!.start,request!.end,session!.accessToken,signal)})
  if(!session)return <Navigate to="/login" replace />
  if(!allowed)return <Navigate to="/dashboard" replace />
  function submit(e:FormEvent){e.preventDefault();setError('');const a=Date.parse(start+'T00:00:00Z'),b=Date.parse(end+'T00:00:00Z')+86400000;if(!accounts.data?.some(x=>x.id===account)||!Number.isFinite(a)||!Number.isFinite(b)||b<=a||b-a>366*86400000){setRequest(null);setError('Choose an account and a valid date range of at most 366 days.');return}setRequest({account,start:new Date(a).toISOString(),end:new Date(b).toISOString(),run:Date.now()})}
  const s=statement.data
  return <section className="mx-auto max-w-6xl space-y-6"><header><p className="text-sm text-muted-foreground">Finova / Statements</p><h1 className="text-3xl font-bold">Account statements</h1><p className="text-muted-foreground">Review and export your simulated banking activity.</p></header>
  <form onSubmit={submit} className="space-y-4 rounded-xl border bg-card p-5 print:hidden"><label className="block text-sm">Account<select required value={account} onChange={e=>setAccount(e.target.value)} className="mt-1 block w-full rounded-md border bg-background p-2"><option value="">Select account</option>{accounts.data?.map(a=><option key={a.id} value={a.id}>{a.accountType} •••• {a.accountNumber.slice(-4)}</option>)}</select></label>{accounts.isPending&&<p>Loading accounts…</p>}{accounts.isError&&<p role="alert">{apiError(accounts.error)}</p>}{accounts.data?.length===0&&<p>No accounts yet. Contact your banker.</p>}<div className="grid gap-4 sm:grid-cols-2"><label>Start date (UTC)<Input required type="date" value={start} onChange={e=>setStart(e.target.value)}/></label><label>End date (inclusive, UTC)<Input required type="date" value={end} onChange={e=>setEnd(e.target.value)}/></label></div>{error&&<p role="alert" className="text-destructive">{error}</p>}<Button disabled={statement.isFetching||!accounts.data?.length}>Generate statement</Button></form>
  {statement.isFetching&&<p role="status">Generating statement…</p>}{statement.isError&&<p role="alert" className="text-destructive">{apiError(statement.error)}</p>}
  {s&&!statement.isFetching&&!statement.isError&&<article className="space-y-5 rounded-xl border bg-card p-5"><div className="flex flex-wrap justify-between gap-3"><div><h2 className="text-xl font-bold">Account •••• {s.accountNumber.slice(-4)}</h2><p className="text-sm text-muted-foreground">{s.startDate} to {s.endDate} (exclusive)</p></div><div className="flex gap-2 print:hidden"><Button variant="outline" onClick={()=>download(s)}>Download CSV</Button><Button variant="outline" onClick={()=>window.print()}>Print / PDF</Button></div></div><div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">{[['Opening balance',s.openingBalance],['Closing balance',s.closingBalance],['Total credits',s.totalCredits],['Total debits',s.totalDebits]].map(([label,value])=><div key={label} className="rounded-lg border p-4"><p className="text-sm text-muted-foreground">{label}</p><p className="text-xl font-bold">{money(Number(value),s.currency)}</p></div>)}</div><h3 className="font-semibold">Transactions ({s.transactionCount})</h3><div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr>{['Date (UTC)','Reference','Type','Direction','Amount','Balance after'].map(h=><th key={h} className="p-2">{h}</th>)}</tr></thead><tbody>{s.entries.map(e=><tr key={e.entryId} className="border-t"><td className="p-2">{e.createdAt.slice(0,10)}</td><td className="p-2">{e.referenceNumber}</td><td className="p-2">{e.transactionType}</td><td className="p-2">{e.entryType}</td><td className="p-2">{money(e.amount,s.currency)}</td><td className="p-2">{money(e.balanceAfter,s.currency)}</td></tr>)}</tbody></table>{!s.entries.length&&<p className="p-3">No transactions in this period.</p>}</div><p className="text-xs text-muted-foreground">Educational simulation · No real funds</p></article>}
  </section>
}
