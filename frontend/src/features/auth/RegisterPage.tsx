import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router'
import { Button } from '../../components/ui/Button'
import { FormAlert } from '../../components/ui/FormAlert'
import { TextField } from '../../components/ui/TextField'
import { AuthLayout } from './AuthLayout'
import { registerSchema, type RegisterForm } from './schemas'
import { showServerErrors } from '../../components/forms/serverErrors'
import { useRegister } from './session'

const LABELS = {
  email: 'Email',
  username: 'Username',
  displayName: 'Display name',
  password: 'Password',
}

export function RegisterPage() {
  const registerAccount = useRegister()
  const [formError, setFormError] = useState<string>()
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<RegisterForm>({ resolver: zodResolver(registerSchema) })

  const onSubmit = handleSubmit((form) => {
    setFormError(undefined)
    // On success the guest guard leaves this page for home
    registerAccount.mutate(form, {
      onError: (error) => setFormError(showServerErrors(error, setError, LABELS)),
    })
  })

  return (
    <AuthLayout title="Create your account">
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
          label="Username"
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
          error={errors.username?.message}
          {...register('username')}
        />
        <TextField
          label="Display name"
          autoComplete="name"
          error={errors.displayName?.message}
          {...register('displayName')}
        />
        <TextField
          label="Password"
          type="password"
          autoComplete="new-password"
          error={errors.password?.message}
          {...register('password')}
        />
        <Button type="submit" className="w-full" disabled={registerAccount.isPending}>
          {registerAccount.isPending ? 'Creating account…' : 'Create account'}
        </Button>
      </form>
      <p className="mt-6 text-center text-sm text-fg-muted">
        Already have an account?{' '}
        <Link to="/login" className="font-semibold text-accent-strong hover:underline">
          Log in
        </Link>
      </p>
    </AuthLayout>
  )
}
