import { api } from '@/api/client'
export type Account = { id: string; customerId: string; accountNumber: string; accountType: 'CHECKING' | 'SAVINGS'; balance: number; currency: string; status: 'ACTIVE' | 'FROZEN' | 'CLOSED'; updatedAt: string }
export type AccountPage = { content: Account[]; totalElements: number; totalPages: number; last: boolean }
export async function getAccounts(customerId: string, token: string, page: number, signal: AbortSignal) {
  const response = await api.get<{ data: AccountPage }>(`/accounts/customer/${customerId}`, { params: { page, size: 20 }, headers: { Authorization: `Bearer ${token}` }, signal })
  return response.data.data
}
