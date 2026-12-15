import { Link, useNavigate } from 'react-router-dom'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { AuthField } from '@/components/forms/AuthField'
import { registerSchema, type RegisterValues } from '@/features/auth/schemas'

import { registerCustomer } from '@/features/auth/auth-api'
import { useAuth } from '@/features/auth/session'
import { apiError } from '@/api/client'

export function RegisterPage() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  async function submit(values: RegisterValues) {
    try { signIn(await registerCustomer(values)); navigate('/dashboard', { replace: true }) }
    catch (error) { toast.error(apiError(error)) }
  }
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<RegisterValues>({ resolver: zodResolver(registerSchema) })
  return (
    <div className="space-y-6">
      <header className="space-y-2"><h2 className="text-3xl font-semibold tracking-tight">Create your account</h2><p className="text-muted-foreground">Get started with Finova using fictional customer details.</p></header>
      <form noValidate className="space-y-4" onSubmit={handleSubmit(submit)}>
        <div className="grid gap-4 sm:grid-cols-2">
          <AuthField id="firstName" label="First name" autoComplete="given-name" {...register('firstName')} error={errors.firstName?.message} />
          <AuthField id="lastName" label="Last name" autoComplete="family-name" {...register('lastName')} error={errors.lastName?.message} />
        </div>
        <AuthField id="email" label="Email address" type="email" autoComplete="email" {...register('email')} error={errors.email?.message} />
        <AuthField id="phoneNumber" label="Phone number" type="tel" autoComplete="tel" placeholder="+14695550123" {...register('phoneNumber')} error={errors.phoneNumber?.message} />
        <AuthField id="dateOfBirth" label="Date of birth" type="date" {...register('dateOfBirth')} error={errors.dateOfBirth?.message} />
        <AuthField id="password" label="Password (at least 12 characters)" type="password" autoComplete="new-password" {...register('password')} error={errors.password?.message} />
        <AuthField id="confirmPassword" label="Confirm password" type="password" autoComplete="new-password" {...register('confirmPassword')} error={errors.confirmPassword?.message} />
        <Button type="submit" disabled={isSubmitting} className="h-11 w-full">Create account</Button>
      </form>
      <p className="text-center text-sm text-muted-foreground">Already registered? <Link className="font-semibold text-primary underline-offset-4 hover:underline" to="/login">Sign in</Link></p>
    </div>
  )
}
