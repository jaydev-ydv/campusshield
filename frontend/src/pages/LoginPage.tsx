import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'

import { useAuth } from '../auth/useAuth'
import { firebaseErrorMessage } from '../auth/firebaseErrors'
import { AuthLayout } from '../components/layout/AppShell'
import { Alert } from '../components/ui/Alert'
import { Button } from '../components/ui/Button'
import { Input } from '../components/ui/Input'
import type { UserRole } from '../lib/api'
import { validateLogin, type LoginErrors } from '../lib/validation'

interface RoleLoginOption {
  role: UserRole
  title: string
  shortLabel: string
  description: string
}

const ROLE_LOGIN_OPTIONS: readonly RoleLoginOption[] = [
  {
    role: 'student',
    title: 'Student Login',
    shortLabel: 'Student',
    description: 'Report safety incidents or concerns, trigger SOS, and track your reports.',
  },
  {
    role: 'icc',
    title: 'ICC Login',
    shortLabel: 'ICC',
    description: 'Internal Complaints Committee — confidential case review and tracking.',
  },
  {
    role: 'security',
    title: 'Security Login',
    shortLabel: 'Security',
    description: 'Campus security — monitor active incidents, map coordinates, and dispatch.',
  },
  {
    role: 'admin',
    title: 'Admin Login',
    shortLabel: 'Admin',
    description: 'Campus safety administration — operational overview and oversight.',
  },
]

function RoleIcon({ role }: { role: UserRole }) {
  switch (role) {
    case 'student':
      return (
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          className="h-4 w-4 shrink-0"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.75"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M22 10L12 5 2 10l10 5 10-5z" />
          <path d="M6 12v5c0 1.657 2.686 3 6 3s6-1.343 6-3v-5" />
        </svg>
      )
    case 'icc':
      return (
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          className="h-4 w-4 shrink-0"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.75"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M12 3l7 3v5.5c0 4.2-2.9 7.9-7 9-4.1-1.1-7-4.8-7-9V6l7-3z" />
          <path d="M9.5 12.2l1.9 1.9 3.4-3.6" />
        </svg>
      )
    case 'security':
      return (
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          className="h-4 w-4 shrink-0"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.75"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <circle cx="12" cy="12" r="9" />
          <path d="M12 8v4l3 2" />
        </svg>
      )
    case 'admin':
      return (
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          className="h-4 w-4 shrink-0"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.75"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <rect x="3" y="4" width="18" height="14" rx="2" />
          <path d="M8 20h8M12 18v2" />
        </svg>
      )
  }
}

export function LoginPage() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  const [selectedRole, setSelectedRole] = useState<UserRole>('student')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<LoginErrors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const returnTo = (location.state as { from?: string } | null)?.from ?? '/dashboard'
  const activeOption =
    ROLE_LOGIN_OPTIONS.find((opt) => opt.role === selectedRole) ?? ROLE_LOGIN_OPTIONS[0]

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setFormError(null)

    const errors = validateLogin(email, password)
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) return

    setSubmitting(true)
    try {
      await signIn(email, password, selectedRole)
      navigate(returnTo, { replace: true })
    } catch (error) {
      setFormError(firebaseErrorMessage(error))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      title="Sign in"
      subtitle="Campus members only — select your portal to continue."
      footer={
        <div className="space-y-2">
          <p className="text-ink-500 text-xs leading-relaxed">
            No public sign-up. New student and staff credentials are added exclusively through
            Firebase Authentication.
          </p>
          <p>
            <Link to="/check-report" className="text-brand-700 font-medium hover:underline">
              Check an anonymous report
            </Link>
          </p>
        </div>
      }
    >
      {/* noValidate so our own messages are used rather than the browser's,
          which vary by vendor and are not announced consistently. */}
      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        <fieldset disabled={submitting}>
          <legend className="text-ink-700 mb-2 block text-sm font-medium">
            Select login portal
          </legend>
          <div className="grid grid-cols-2 gap-2.5">
            {ROLE_LOGIN_OPTIONS.map((option) => {
              const active = option.role === selectedRole
              return (
                <button
                  key={option.role}
                  type="button"
                  aria-pressed={active}
                  onClick={() => {
                    setSelectedRole(option.role)
                    setFormError(null)
                  }}
                  className={[
                    'flex items-center gap-2 rounded-xl border px-3 py-2.5 text-left text-sm font-medium shadow-xs transition-all duration-150',
                    active
                      ? 'border-brand-600 bg-brand-50 text-brand-900 ring-brand-600/30 ring-1'
                      : 'border-ink-200 text-ink-700 hover:border-ink-300 hover:bg-ink-50 bg-white',
                  ].join(' ')}
                >
                  <span className={active ? 'text-brand-700' : 'text-ink-400'}>
                    <RoleIcon role={option.role} />
                  </span>
                  <span className="truncate">{option.title}</span>
                </button>
              )
            })}
          </div>
          <p className="border-ink-200/80 bg-ink-50 text-ink-600 mt-2.5 rounded-lg border px-3 py-2 text-xs leading-relaxed">
            {activeOption.description}
          </p>
        </fieldset>

        {formError && (
          <Alert tone="error" title="Could not sign in">
            {formError}
          </Alert>
        )}

        <Input
          label="Email address"
          type="email"
          name="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          autoComplete="email"
          autoCapitalize="none"
          spellCheck={false}
          inputMode="email"
          required
          error={fieldErrors.email}
          disabled={submitting}
        />

        <Input
          label="Password"
          type={showPassword ? 'text' : 'password'}
          name="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          // Lets a password manager fill and save. Discouraging managers pushes
          // people toward passwords they can remember, which are worse.
          autoComplete="current-password"
          required
          error={fieldErrors.password}
          disabled={submitting}
          rightAdornment={
            <button
              type="button"
              onClick={() => setShowPassword((visible) => !visible)}
              disabled={submitting}
              aria-label={showPassword ? 'Hide typed characters' : 'Show typed characters'}
              aria-pressed={showPassword}
              title={showPassword ? 'Hide password' : 'Show password'}
              className="text-ink-500 hover:bg-ink-100 hover:text-ink-800 inline-flex h-8 w-8 items-center justify-center rounded-md transition-colors disabled:cursor-not-allowed disabled:opacity-50"
            >
              {showPassword ? (
                <svg
                  aria-hidden="true"
                  viewBox="0 0 24 24"
                  className="h-4 w-4"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.75"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                >
                  <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94" />
                  <path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19" />
                  <path d="M14.12 14.12a3 3 0 1 1-4.24-4.24" />
                  <path d="M1 1l22 22" />
                </svg>
              ) : (
                <svg
                  aria-hidden="true"
                  viewBox="0 0 24 24"
                  className="h-4 w-4"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.75"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                >
                  <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
                  <circle cx="12" cy="12" r="3" />
                </svg>
              )}
            </button>
          }
        />

        <Button
          type="submit"
          fullWidth
          size="lg"
          loading={submitting}
          loadingLabel="Signing in…"
        >
          Sign in as {activeOption.shortLabel}
        </Button>
      </form>

      <p className="text-ink-500 mt-5 text-xs leading-relaxed">
        Your password is handled by Firebase Authentication and is never seen or stored by
        CampusShield.
      </p>
    </AuthLayout>
  )
}
