import { api } from '@/api/client'
export type Kind = 'DEPOSIT' | 'WITHDRAWAL' | 'TRANSFER'
export type Movement = { kind: Kind; accountId: string; destinationAccountId: string; amount: string; description: string }
export type History = { entryId: string; referenceNumber: string; transactionType: Kind; entryType: 'DEBIT' | 'CREDIT'; amount: number; balanceAfter: number; currency: string; createdAt: string; description: string | null }
export async function moveMoney(m: Movement, key: string, token: string) {
  const common = { amount: m.amount, description: m.description || null }
  const body = m.kind === 'TRANSFER' ? { ...common, sourceAccountId: m.accountId, destinationAccountId: m.destinationAccountId } : { ...common, accountId: m.accountId }
  const endpoint = { DEPOSIT: 'deposit', WITHDRAWAL: 'withdraw', TRANSFER: 'transfer' }[m.kind]
  return (await api.post<{ data: { referenceNumber: string } }>(`/transactions/${endpoint}`, body, { headers: { Authorization: `Bearer ${token}`, 'Idempotency-Key': key } })).data.data
}
export async function history(account: string, kind: string, page: number, token: string, signal: AbortSignal) {
  return (await api.get<{ data: { content: History[]; last: boolean; totalPages: number } }>(`/transactions/account/${account}`, { params: { page, size: 20, ...(kind ? { transactionType: kind } : {}) }, headers: { Authorization: `Bearer ${token}` }, signal })).data.data
}
