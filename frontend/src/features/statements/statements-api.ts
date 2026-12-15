import { api } from '@/api/client'
import type { History } from '@/features/transactions/transactions-api'
export type Statement = { accountId: string; accountNumber: string; currency: string; startDate: string; endDate: string; openingBalance: number; closingBalance: number; totalCredits: number; totalDebits: number; transactionCount: number; entries: History[]; generatedAt: string }
export async function getStatement(accountId: string, startDate: string, endDate: string, token: string, signal: AbortSignal) {
  return (await api.get<{data: Statement}>(`/transactions/account/${accountId}/statement`, {params: {startDate, endDate}, headers: {Authorization: `Bearer ${token}`}, signal})).data.data
}
