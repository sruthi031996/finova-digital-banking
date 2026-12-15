import axios from 'axios'
export const api = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1', timeout: 15000 })
export function apiError(error: unknown): string {
  if (axios.isAxiosError(error)) return error.response?.data?.message || 'Unable to reach Finova. Please try again.'
  return 'Something went wrong. Please try again.'
}
