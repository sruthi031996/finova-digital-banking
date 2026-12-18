import { useState } from 'react'
import { Bell } from 'lucide-react'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '@/api/client'
import { Button } from '@/components/ui/button'
import type { Session } from '@/features/auth/session'
type Inbox = { items: { id: string; title: string; message: string; read: boolean; createdAt: string }[]; unreadCount: number }
export function NotificationBell({ session }: { session: Session }) {
  const [open, setOpen] = useState(false)
  const client = useQueryClient()
  const key = ['notifications', session.user.id]
  const headers = { Authorization: `Bearer ${session.accessToken}` }
  const query = useQuery({ queryKey: key, queryFn: async () => (await api.get<{data: Inbox}>('/notifications', {headers})).data.data, refetchInterval: 15000, retry: false })
  const mark = useMutation({ mutationFn: (id: string) => api.patch(`/notifications/${id}/read`, null, {headers}), onSuccess: () => client.invalidateQueries({queryKey: key}) })
  return <section className="relative mb-4 flex justify-end">
    <Button variant="outline" aria-expanded={open} onClick={() => setOpen(!open)}><Bell size={18}/> Notifications ({query.data?.unreadCount ?? '–'})</Button>
    {open && <div className="absolute right-0 top-12 z-20 w-full max-w-sm rounded-lg border bg-white p-4 text-slate-900 shadow-lg">
      <h2 className="font-semibold">Recent notifications</h2>
      {query.isPending && <p>Loading…</p>}
      {query.isError && <p role="alert">Unable to load notifications.</p>}
      {query.data?.items.length === 0 && <p>No notifications yet.</p>}
      <div className="max-h-96 overflow-y-auto">{query.data?.items.map(item => <article key={item.id} className="border-b py-3"><p className="font-medium">{item.title}</p><p className="text-sm">{item.message}</p><p className="text-xs">{new Date(item.createdAt).toLocaleString()}</p>{!item.read && <Button size="sm" variant="ghost" disabled={mark.isPending} onClick={() => mark.mutate(item.id)}>Mark as read</Button>}</article>)}</div>
      {mark.isError && <p role="alert">Unable to mark notification as read.</p>}
    </div>}
  </section>
}
