import { useRef, useState, type FormEvent } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Navigate } from 'react-router-dom'
import { toast } from 'sonner'
import { useAuth } from '@/features/auth/session'
import { getProfile, changePassword } from '@/features/auth/profile-api'
import { apiError } from '@/api/client'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'

export function ProfilePage() {
  const { session, signOut } = useAuth()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const submitting = useRef(false)
  const profile = useQuery({ queryKey: ['profile', session?.user.id], enabled: !!session, retry: false, queryFn: ({signal}) => getProfile(session!.accessToken, signal) })
  if (!session) return <Navigate to="/login" replace />
  const token = session.accessToken
  async function submit(e: FormEvent) {
    e.preventDefault()
    if (submitting.current) return
    setError('')
    if (!current.trim() || new TextEncoder().encode(current).length > 72) { setError('Enter a valid current password.'); return }
    if (!next.trim() || next.length < 12 || new TextEncoder().encode(next).length > 72) { setError('New password must contain at least 12 characters and at most 72 UTF-8 bytes.'); return }
    if (next === current) { setError('Choose a different password.'); return }
    if (next !== confirm) { setError('Passwords do not match.'); return }
    submitting.current = true; setBusy(true)
    try {
      await changePassword(token, current, next)
      setCurrent(''); setNext(''); setConfirm('')
      toast.success('Password changed. Please sign in again.')
      await signOut()
    } catch (err) { setError(apiError(err)) }
    finally { submitting.current = false; setBusy(false) }
  }
  const user = profile.data?.user
  const customer = profile.data?.customer
  return <section className="mx-auto max-w-5xl space-y-6">
    <header><p className="text-sm text-muted-foreground">Finova / Profile</p><h1 className="text-3xl font-bold">Profile &amp; security</h1><p className="text-muted-foreground">Manage your identity and password.</p></header>
    <article className="rounded-xl border bg-card p-5 space-y-4"><h2 className="text-xl font-semibold">My profile</h2>
      {profile.isPending && <p role="status">Loading profile…</p>}
      {profile.isError && <div role="alert">{apiError(profile.error)} <Button variant="outline" onClick={() => void profile.refetch()}>Retry</Button></div>}
      {user && <dl className="grid gap-4 sm:grid-cols-2">{[['Email',user.email],['Roles',user.roles.join(', ')],['User status',user.enabled?'Enabled':'Disabled'],['Member since',new Date(user.createdAt).toLocaleDateString()],...(customer?[['Name',`${customer.firstName} ${customer.lastName}`],['Phone',customer.phoneNumber],['Date of birth',customer.dateOfBirth],['Customer status',customer.status]]:[])].map(([label,value])=><div key={label}><dt className="text-sm text-muted-foreground">{label}</dt><dd className="break-words font-medium">{value}</dd></div>)}</dl>}
    </article>
    <form onSubmit={submit} className="rounded-xl border bg-card p-5 space-y-4"><h2 className="text-xl font-semibold">Change password</h2><p className="text-sm text-muted-foreground">Use a unique password of at least 12 characters. Changing it requires signing in again.</p>
      <label className="block space-y-1">Current password<Input type="password" autoComplete="current-password" required maxLength={72} value={current} disabled={busy} onChange={e=>setCurrent(e.target.value)}/></label>
      <label className="block space-y-1">New password<Input type="password" autoComplete="new-password" required minLength={12} maxLength={72} value={next} disabled={busy} onChange={e=>setNext(e.target.value)}/></label>
      <label className="block space-y-1">Confirm new password<Input type="password" autoComplete="new-password" required value={confirm} maxLength={72} disabled={busy} onChange={e=>setConfirm(e.target.value)}/></label>
      {error && <p role="alert" className="text-destructive">{error}</p>}
      <Button type="submit" disabled={busy}>{busy?'Updating password…':'Change password'}</Button>
    </form>
  </section>
}
