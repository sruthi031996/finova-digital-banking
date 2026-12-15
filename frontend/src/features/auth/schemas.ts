import { z } from 'zod'

export const loginSchema = z.object({
  email: z.string().trim().email('Enter a valid email address').max(255),
  password: z.string().min(1, 'Enter your password').refine(v => new TextEncoder().encode(v).length <= 72, 'Password must be at most 72 UTF-8 bytes'),
})

export const registerSchema = z.object({
  firstName: z.string().trim().min(1, 'Enter your first name').max(100),
  lastName: z.string().trim().min(1, 'Enter your last name').max(100),
  email: z.string().trim().email('Enter a valid email address').max(255),
  phoneNumber: z.string().regex(/^\+[1-9]\d{7,14}$/, 'Use international format, e.g. +14695550123'),
  dateOfBirth: z.string().refine(value => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false
    const date = new Date(`${value}T00:00:00Z`)
    if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== value) return false
    const today = new Date()
    const cutoff = new Date(Date.UTC(today.getUTCFullYear() - 18, today.getUTCMonth(), today.getUTCDate()))
    return date <= cutoff
  }, 'You must be at least 18 years old'),
  password: z.string().min(12, 'Use at least 12 characters').refine(v => new TextEncoder().encode(v).length <= 72, 'Password must be at most 72 UTF-8 bytes'),
  confirmPassword: z.string(),
}).refine(v => v.password === v.confirmPassword, { path: ['confirmPassword'], message: 'Passwords do not match' })

export type LoginValues = z.infer<typeof loginSchema>
export type RegisterValues = z.infer<typeof registerSchema>
