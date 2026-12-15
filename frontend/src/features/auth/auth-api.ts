import { api } from '@/api/client'
import type { Session } from './session'
import type { LoginValues, RegisterValues } from './schemas'
type Envelope<T> = { success: boolean; message: string; data: T }
export async function login(values: LoginValues) {
  return (await api.post<Envelope<Session>>('/auth/login', values)).data.data
}
export async function registerCustomer(values: RegisterValues) {
  const { firstName, lastName, email, phoneNumber, dateOfBirth, password } = values
  return (await api.post<Envelope<Session>>('/auth/register', { firstName, lastName, email, phoneNumber, dateOfBirth, password })).data.data
}
