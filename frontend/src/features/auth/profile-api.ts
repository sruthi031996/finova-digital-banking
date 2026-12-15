import { api } from '@/api/client'
import type { User } from './session'

type Customer = { firstName: string; lastName: string; phoneNumber: string; dateOfBirth: string; status: string }
export async function getProfile(token: string, signal: AbortSignal) {
  const headers = { Authorization: `Bearer ${token}` }
  const user = (await api.get<{data: User}>('/auth/me', { headers, signal })).data.data
  const customer = user.customerId && user.roles.includes('CUSTOMER')
    ? (await api.get<{data: Customer}>(`/customers/${user.customerId}`, { headers, signal })).data.data : null
  return { user, customer }
}
export async function changePassword(token: string, currentPassword: string, newPassword: string) {
  await api.post('/auth/change-password', { currentPassword, newPassword }, { headers: { Authorization: `Bearer ${token}` } })
}
