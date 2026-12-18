import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router'
import { Button } from '../../components/ui/Button'
import { FormAlert } from '../../components/ui/FormAlert'
import { TextField } from '../../components/ui/TextField'
import { AuthLayout } from './AuthLayout'
import { loginSchema, type LoginForm } from './schemas'
import { showServerErrors } from '../../components/forms/serverErrors'
import { useLogin } from './session'

export function LoginPage() {
  const login = useLogin()
  const [formError, setFormError] = useState<string>()
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<LoginForm>({ resolver: zodResolver(loginSchema) })

  const onSubmit = handleSubmit((form) => {
    setFormError(undefined)
    // On success the guest guard leaves this page, back to the page that asked for a session
    login.mutate(form, {
      onError: (error) =>
        setFormError(showServerErrors(error, setError, { email: 'Email', password: 'Password' })),
    })
  })

  return (
    <AuthLayout title="Log in">
      <form onSubmit={onSubmit} noValidate className="space-y-4">
        {formError && <FormAlert message={formError} />}
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          error={errors.email?.message}
          {...register('email')}
        />
        <TextField
          label="Password"
          type="password"
          autoComplete="current-password"
          error={errors.password?.message}
          {...register('password')}
        />
        <Button type="submit" className="w-full" disabled={login.isPending}>
          {login.isPending ? 'Logging in…' : 'Log in'}
        </Button>
      </form>
      <p className="mt-6 text-center text-sm text-fg-muted">
        New here?{' '}
        <Link to="/register" className="font-semibold text-accent-strong hover:underline">
          Create an account
        </Link>
      </p>
    </AuthLayout>
  )
}
