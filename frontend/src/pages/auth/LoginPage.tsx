import { Link, useNavigate } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { AuthField } from '@/components/forms/AuthField'
import { loginSchema, type LoginValues } from '@/features/auth/schemas'

import { login } from '@/features/auth/auth-api'
import { useAuth } from '@/features/auth/session'
import { apiError } from '@/api/client'

export function LoginPage() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  async function submit(values: LoginValues) {
    try { signIn(await login(values)); navigate('/dashboard', { replace: true }) }
    catch (error) { toast.error(apiError(error)) }
  }
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<LoginValues>({ resolver: zodResolver(loginSchema), defaultValues: { email: '', password: '' } })
  return (
    <div className="space-y-7">
      <header className="space-y-2"><h2 className="text-3xl font-semibold tracking-tight">Welcome back</h2><p className="text-muted-foreground">Sign in to your Finova account.</p></header>
      <form noValidate className="space-y-5" onSubmit={handleSubmit(submit)}>
        <AuthField id="email" label="Email address" type="email" autoComplete="email" placeholder="you@example.com" {...register('email')} error={errors.email?.message} />
        <AuthField id="password" label="Password" type="password" autoComplete="current-password" {...register('password')} error={errors.password?.message} />
        <Button type="submit" disabled={isSubmitting} className="h-11 w-full">Sign in</Button>
      </form>
      <p className="text-center text-sm text-muted-foreground">New to Finova? <Link className="font-semibold text-primary underline-offset-4 hover:underline" to="/register">Create an account</Link></p>
    </div>
  )
}
