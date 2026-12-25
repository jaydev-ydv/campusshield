import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'

import { useAuth } from '../auth/useAuth'
import { useCatalog } from '../hooks/useCatalog'
import { AppShell } from '../components/layout/AppShell'
import { Alert } from '../components/ui/Alert'
import { Button } from '../components/ui/Button'
import { Card, StatCard } from '../components/ui/Card'
import { ErrorState } from '../components/ui/ErrorState'
import {
  DISPATCH_LABELS,
  ROLE_LABELS,
  STATUS_LABELS,
  type AccountIdentity,
  type IncidentSummary,
} from '../lib/api'
import { useEmergencyAudioAlert } from '../responder/emergencyAudio'

const POLL_INTERVAL_MS = 10_000

function relativeTime(iso: string): string {
  const minutes = Math.round((Date.now() - new Date(iso).getTime()) / 60000)
  if (minutes < 1) return 'just now'
  if (minutes < 60) return `${minutes} min ago`
  const hours = Math.round(minutes / 60)
  if (hours < 24) return `${hours} h ago`
  return `${Math.round(hours / 24)} d ago`
}

function AccountSummaryCard({ account }: { account: AccountIdentity | null }) {
  return (
    <Card as="section">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h2 className="text-ink-900 text-base font-semibold">Your account</h2>
        <Link to="/account" className="text-brand-700 text-sm font-medium hover:underline">
          Manage account
        </Link>
      </div>
      <dl className="mt-4 grid gap-4 sm:grid-cols-3">
        <div>
          <dt className="text-ink-500 text-xs font-medium tracking-wide uppercase">
            Signed in as
          </dt>
          <dd className="text-ink-900 mt-1 text-sm break-all">{account?.email ?? '—'}</dd>
        </div>
        <div>
          <dt className="text-ink-500 text-xs font-medium tracking-wide uppercase">Role</dt>
          <dd className="mt-1">
            <span className="bg-brand-50 text-brand-800 ring-brand-200 inline-block rounded-full px-2.5 py-0.5 text-sm font-medium ring-1 ring-inset">
              {account ? ROLE_LABELS[account.role] : '—'}
            </span>
          </dd>
        </div>
        <div>
          <dt className="text-ink-500 text-xs font-medium tracking-wide uppercase">Status</dt>
          <dd className="mt-1 flex items-center gap-2 text-sm">
            <span
              aria-hidden="true"
              className={`h-2 w-2 rounded-full ${
                account?.is_active ? 'bg-emerald-500' : 'bg-ink-300'
              }`}
            />
            <span className="text-ink-900">
              {account?.is_active ? 'Verified and active' : 'Inactive'}
            </span>
          </dd>
        </div>
      </dl>

      <p className="border-ink-100 text-ink-500 mt-4 border-t pt-4 text-xs leading-relaxed">
        Your role is set by your institution and read from the CampusShield database on every
        request. It is not something this browser can change.
        {account?.role === 'student' && ' Student names are not stored.'}
      </p>
    </Card>
  )
}

function StudentDashboard() {
  const { locations, categories, loading, error, reload } = useCatalog()

  const incidentCount = categories?.filter((c) => c.kind === 'incident').length ?? 0
  const concernCount = categories?.filter((c) => c.kind === 'concern').length ?? 0

  return (
    <>
      <div>
        <h1 className="text-ink-900 text-2xl font-semibold tracking-tight sm:text-3xl">
          Your overview
        </h1>
        <p className="text-ink-600 mt-1.5 text-sm">
          Report safely. Help improve campus safety.
        </p>
      </div>

      {error != null && <ErrorState error={error} onRetry={reload} />}

      {/* Primary student action */}
      <Card as="section" className="border-brand-200 bg-brand-50/60 p-5 sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="min-w-0">
            <h2 className="text-ink-900 text-base font-semibold">
              Something happened, or something feels unsafe?
            </h2>
            <p className="text-ink-600 mt-1.5 text-sm leading-relaxed">
              You can report it with your account, or anonymously. It takes a couple of
              minutes.
            </p>
          </div>
          <div className="flex w-full shrink-0 sm:w-auto">
            <Link to="/report" className="w-full sm:w-auto">
              <Button size="lg" className="w-full sm:w-auto">
                Report a safety concern
              </Button>
            </Link>
          </div>
        </div>
      </Card>

      {/* Campus data */}
      <section aria-labelledby="campus-data">
        <h2 id="campus-data" className="text-ink-900 mb-3 text-base font-semibold">
          Campus reporting data
        </h2>
        <dl className="grid gap-4 sm:grid-cols-3">
          <StatCard
            label="Campus locations"
            value={locations?.length ?? 0}
            loading={loading}
            detail={
              locations && locations.length === 0
                ? 'None published yet — locations appear once their coordinates are verified.'
                : 'Available to select when reporting.'
            }
          />
          <StatCard
            label="Incident types"
            value={incidentCount}
            loading={loading}
            detail="Things that happened to you or that you witnessed."
          />
          <StatCard
            label="Safety concerns"
            value={concernCount}
            loading={loading}
            detail="Hazards like poor lighting or an isolated route."
          />
        </dl>
      </section>

      {!loading && locations?.length === 0 && (
        <Alert tone="info" title="Campus locations are not published yet">
          <p>
            Reporting opens once verified locations for the Rajanukunte campus have been added.
            Every report is anchored to a specific place so that patterns can be spotted and
            acted on, which means a location must have confirmed coordinates before it can be
            offered.
          </p>
        </Alert>
      )}

      <Card as="section" className="border-ink-200 bg-ink-50/60 p-5 sm:p-6">
        <h2 className="text-ink-900 text-base font-semibold">Coming next</h2>
        <p className="text-ink-600 mt-1.5 text-sm leading-relaxed">
          A campus safety map and the tools the university uses to spot repeated problems are
          still being built. Reporting works now.
        </p>
      </Card>
    </>
  )
}

function StaffDashboard({ role }: { role: 'security' | 'icc' | 'admin' }) {
  const { api } = useAuth()
  const [incidents, setIncidents] = useState<IncidentSummary[] | null>(null)
  const [recentFallback, setRecentFallback] = useState<IncidentSummary[] | null>(null)
  const [total, setTotal] = useState<number>(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<unknown>(null)
  const [reloadNonce, setReloadNonce] = useState(0)

  const { audioStatus, enableAudio, playTestSound, toggleMute, playEmergencyAlert } =
    useEmergencyAudioAlert()

  const seenIncidentRefs = useRef<Set<string>>(new Set())
  const isInitialLoad = useRef<boolean>(true)
  const [newEmergencyAlert, setNewEmergencyAlert] = useState<{
    count: number
    refs: string[]
  } | null>(null)

  const reload = useCallback(() => {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }, [])

  useEffect(() => {
    let cancelled = false

    const fetchIncidents = () => {
      void api
        .incidents(100, 0)
        .then((page) => {
          if (cancelled) return
          setIncidents(page.items)
          setTotal(page.pagination.total)
          setError(null)
          setLoading(false)

          if (page.pagination.total > page.items.length) {
            void api
              .incidents(5, 0, undefined, 'recent')
              .then((recentPage) => {
                if (!cancelled) setRecentFallback(recentPage.items)
              })
              .catch(() => undefined)
          } else {
            setRecentFallback(null)
          }

          if (isInitialLoad.current) {
            for (const item of page.items) {
              seenIncidentRefs.current.add(item.public_ref)
            }
            isInitialLoad.current = false
          } else {
            const brandNew = page.items.filter(
              (item) => !seenIncidentRefs.current.has(item.public_ref),
            )
            for (const item of brandNew) {
              seenIncidentRefs.current.add(item.public_ref)
            }

            const newEmergencies = brandNew.filter(
              (item) =>
                item.is_emergency ||
                item.category?.code === 'SOS_EMERGENCY' ||
                item.category?.code === 'EMERGENCY_SOS',
            )

            if (newEmergencies.length > 0) {
              setNewEmergencyAlert({
                count: newEmergencies.length,
                refs: newEmergencies.map((e) => e.public_ref),
              })
              void playEmergencyAlert()
            }
          }
        })
        .catch((cause) => {
          if (cancelled) return
          setError(cause)
          setIncidents([])
          setLoading(false)
        })
    }

    fetchIncidents()

    const intervalId = setInterval(() => {
      if (typeof document === 'undefined' || document.visibilityState === 'visible') {
        fetchIncidents()
      }
    }, POLL_INTERVAL_MS)

    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        fetchIncidents()
      }
    }
    if (typeof document !== 'undefined') {
      document.addEventListener('visibilitychange', onVisibilityChange)
    }

    return () => {
      cancelled = true
      clearInterval(intervalId)
      if (typeof document !== 'undefined') {
        document.removeEventListener('visibilitychange', onVisibilityChange)
      }
    }
  }, [api, playEmergencyAlert, reloadNonce])

  const roleMeta = useMemo(() => {
    switch (role) {
      case 'security':
        return {
          title: 'Security Overview',
          subtitle: 'Monitor, triage, and respond to campus safety incidents.',
          stat1: {
            label: 'Active incidents',
            value: total,
            detail: 'Total open incidents routed to campus security.',
          },
          stat2: {
            label: 'Emergency alerts',
            value: incidents?.filter((i) => i.is_emergency).length ?? 0,
            detail: 'Immediate emergencies requiring active monitoring.',
          },
          stat3: {
            label: 'Pending dispatch',
            value:
              incidents?.filter(
                (i) => i.dispatch?.state === 'pending' || (i.is_emergency && !i.dispatch),
              ).length ?? 0,
            detail: 'Incidents requiring immediate dispatch or acknowledgement.',
          },
          stat4: {
            label: 'Assigned cases',
            value: incidents?.filter((i) => i.is_assigned).length ?? 0,
            detail: 'Incidents currently claimed by response staff.',
          },
        }
      case 'icc':
        return {
          title: 'ICC Overview',
          subtitle:
            'Review and manage confidential cases routed to the Internal Complaints Committee.',
          stat1: {
            label: 'Active cases',
            value: total,
            detail: 'Total confidential cases under committee jurisdiction.',
          },
          stat2: {
            label: 'Under review',
            value: incidents?.filter((i) => i.status === 'under_review').length ?? 0,
            detail: 'Cases actively undergoing formal inquiry or review.',
          },
          stat3: {
            label: 'Assigned cases',
            value: incidents?.filter((i) => i.is_assigned).length ?? 0,
            detail: 'Cases assigned to an ICC committee member.',
          },
          stat4: {
            label: 'Action taken',
            value: incidents?.filter((i) => i.status === 'action_taken').length ?? 0,
            detail: 'Cases with initial protective or administrative actions.',
          },
        }
      case 'admin':
      default:
        return {
          title: 'Admin Overview',
          subtitle: 'Campus safety operations, incident metrics, and operational oversight.',
          stat1: {
            label: 'Active incidents',
            value: total,
            detail: 'Total active cases across campus jurisdiction.',
          },
          stat2: {
            label: 'Emergency incidents',
            value: incidents?.filter((i) => i.is_emergency).length ?? 0,
            detail: 'Active emergency alerts across campus.',
          },
          stat3: {
            label: 'Cases under review',
            value: incidents?.filter((i) => i.status === 'under_review').length ?? 0,
            detail: 'Cases currently in committee or investigation review.',
          },
          stat4: {
            label: 'Triaged cases',
            value: incidents?.filter((i) => i.status === 'triaged').length ?? 0,
            detail: 'Incidents triaged and prepared for operational handling.',
          },
        }
    }
  }, [role, total, incidents])

  const recentIncidents = useMemo(() => {
    const source = recentFallback ?? incidents ?? []
    return [...source]
      .sort((a, b) => new Date(b.submitted_at).getTime() - new Date(a.submitted_at).getTime())
      .slice(0, 5)
  }, [incidents, recentFallback])

  return (
    <>
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-ink-900 text-2xl font-semibold tracking-tight sm:text-3xl">
            {roleMeta.title}
          </h1>
          <p className="text-ink-600 mt-1.5 text-sm">{roleMeta.subtitle}</p>
        </div>

        {/* Sound alert control */}
        <div className="flex shrink-0 items-center gap-2" data-testid="sound-alerts-control">
          {audioStatus === 'uninitialized' && (
            <button
              type="button"
              onClick={() => void enableAudio()}
              className="inline-flex min-h-9 items-center gap-1.5 rounded-lg border border-amber-300 bg-amber-50 px-3 py-1.5 text-xs font-medium text-amber-900 shadow-xs transition-colors hover:bg-amber-100"
              data-testid="enable-sound-button"
              aria-label="Enable sound alerts for new emergency SOS"
            >
              <svg
                aria-hidden="true"
                viewBox="0 0 24 24"
                className="h-3.5 w-3.5 shrink-0"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.75"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                <path d="M11 5L6 9H2v6h4l5 4V5z" />
                <path d="M15.54 8.46a5 5 0 0 1 0 7.07" />
              </svg>
              Enable sound alerts
            </button>
          )}

          {audioStatus === 'enabled' && (
            <div className="flex items-center gap-2">
              <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-xs font-medium text-emerald-800">
                <span className="h-2 w-2 rounded-full bg-emerald-500 animate-pulse" />
                Sound alerts ON
              </span>
              <button
                type="button"
                onClick={() => void playTestSound()}
                className="rounded-lg border border-ink-300 bg-white px-2.5 py-1 text-xs font-medium text-ink-700 transition-colors hover:bg-ink-50 shadow-xs"
                data-testid="test-sound-button"
                aria-label="Test sound alert"
                title="Play a test beep to verify volume"
              >
                Test sound
              </button>
              <button
                type="button"
                onClick={toggleMute}
                className="rounded-lg border border-ink-300 bg-white px-2.5 py-1 text-xs font-medium text-ink-700 transition-colors hover:bg-ink-50 shadow-xs"
                data-testid="mute-sound-button"
                aria-label="Mute sound alerts"
              >
                Mute
              </button>
            </div>
          )}

          {audioStatus === 'muted' && (
            <div className="flex items-center gap-2">
              <span className="inline-flex items-center gap-1.5 rounded-full border border-ink-200 bg-ink-100 px-2.5 py-1 text-xs font-medium text-ink-600">
                <span className="h-2 w-2 rounded-full bg-ink-400" />
                Sound alerts MUTED
              </span>
              <button
                type="button"
                onClick={toggleMute}
                className="rounded-lg border border-ink-300 bg-white px-2.5 py-1 text-xs font-medium text-ink-700 transition-colors hover:bg-ink-50 shadow-xs"
                data-testid="unmute-sound-button"
                aria-label="Unmute sound alerts"
              >
                Unmute
              </button>
            </div>
          )}

          {audioStatus === 'blocked' && (
            <div className="flex items-center gap-2">
              <span className="inline-flex items-center gap-1 rounded-full border border-amber-200 bg-amber-50 px-2.5 py-1 text-xs font-medium text-amber-800">
                Audio blocked by browser
              </span>
              <button
                type="button"
                onClick={() => void enableAudio()}
                className="inline-flex min-h-9 items-center gap-1.5 rounded-lg border border-amber-300 bg-white px-2.5 py-1.5 text-xs font-medium text-amber-900 shadow-xs transition-colors hover:bg-amber-50"
                data-testid="enable-sound-button"
                aria-label="Enable sound alerts for new emergency SOS"
              >
                <svg
                  aria-hidden="true"
                  viewBox="0 0 24 24"
                  className="h-3.5 w-3.5 shrink-0"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.75"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                >
                  <path d="M11 5L6 9H2v6h4l5 4V5z" />
                  <path d="M15.54 8.46a5 5 0 0 1 0 7.07" />
                </svg>
                Enable sound alerts
              </button>
            </div>
          )}

          {audioStatus === 'unsupported' && (
            <span
              className="text-ink-400 text-xs"
              title="Web Audio is not supported in this browser"
            >
              Audio alerts unsupported
            </span>
          )}
        </div>
      </div>

      {newEmergencyAlert && (
        <div
          data-testid="new-emergency-alert"
          role="alert"
          className="flex flex-col justify-between gap-3 rounded-xl border border-red-300 bg-red-50 p-4 shadow-sm sm:flex-row sm:items-center"
        >
          <div className="flex items-start gap-3 sm:items-center">
            <span className="mt-1 flex h-3 w-3 shrink-0 rounded-full bg-red-600 animate-ping sm:mt-0" />
            <div>
              <p className="text-sm font-semibold text-red-900">
                {newEmergencyAlert.count}{' '}
                {newEmergencyAlert.count === 1
                  ? 'new emergency incident'
                  : 'new emergency incidents'}{' '}
                reported
              </p>
              <p className="mt-0.5 text-xs text-red-700">
                Immediate response required. Ref: {newEmergencyAlert.refs.join(', ')}
              </p>
            </div>
          </div>
          <div className="flex shrink-0 items-center gap-2">
            <Link to="/incidents">
              <Button size="sm">Go to Incident Queue</Button>
            </Link>
            <button
              type="button"
              onClick={() => setNewEmergencyAlert(null)}
              className="rounded-lg px-2 py-1 text-xs font-semibold text-red-700 transition-colors hover:bg-red-100"
              aria-label="Dismiss new emergency alert banner"
            >
              Dismiss
            </button>
          </div>
        </div>
      )}

      {error != null && <ErrorState error={error} onRetry={reload} />}

      {/* Primary operational action banner */}
      <Card as="section" className="border-brand-200 bg-brand-50/60 p-5 sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="min-w-0">
            <h2 className="text-ink-900 text-base font-semibold">Incident Queue & Action</h2>
            <p className="text-ink-600 mt-1 text-sm leading-relaxed">
              Review live incident reports, inspect mapped campus locations, manage dispatches,
              and update case lifecycles.
            </p>
          </div>
          <div className="flex w-full shrink-0 sm:w-auto">
            <Link to="/incidents" className="w-full sm:w-auto">
              <Button size="lg" className="w-full sm:w-auto">
                Take action toward incidents
              </Button>
            </Link>
          </div>
        </div>
      </Card>

      {/* Operational Metrics Cards */}
      <section aria-labelledby="operational-metrics">
        <h2 id="operational-metrics" className="text-ink-900 mb-3 text-base font-semibold">
          Operational metrics
        </h2>
        <dl className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard
            label={roleMeta.stat1.label}
            value={roleMeta.stat1.value}
            loading={loading}
            detail={roleMeta.stat1.detail}
          />
          <StatCard
            label={roleMeta.stat2.label}
            value={roleMeta.stat2.value}
            loading={loading}
            detail={roleMeta.stat2.detail}
          />
          <StatCard
            label={roleMeta.stat3.label}
            value={roleMeta.stat3.value}
            loading={loading}
            detail={roleMeta.stat3.detail}
          />
          <StatCard
            label={roleMeta.stat4.label}
            value={roleMeta.stat4.value}
            loading={loading}
            detail={roleMeta.stat4.detail}
          />
        </dl>
      </section>

      {/* Recent & Priority Incidents Preview */}
      <section aria-labelledby="recent-incidents">
        <div className="mb-3 flex items-center justify-between">
          <h2 id="recent-incidents" className="text-ink-900 text-base font-semibold">
            Recent / Priority incidents
          </h2>
          <Link to="/incidents" className="text-brand-700 text-sm font-medium hover:underline">
            View full queue →
          </Link>
        </div>

        {loading ? (
          <div className="text-ink-500 py-8 text-center text-sm">Loading open incidents…</div>
        ) : recentIncidents.length === 0 ? (
          <Card className="p-6 text-center">
            <p className="text-ink-700 text-sm font-medium">No open incidents in your queue</p>
            <p className="text-ink-500 mt-1 text-xs">
              All routed incidents have been resolved or closed.
            </p>
          </Card>
        ) : (
          <div className="divide-ink-200 border-ink-200 overflow-hidden rounded-xl border bg-white divide-y">
            {recentIncidents.map((incident) => (
              <div
                key={incident.public_ref}
                className="hover:bg-ink-50/50 flex flex-col justify-between gap-3 p-4 transition-colors sm:flex-row sm:items-center"
              >
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-ink-900 font-mono text-xs font-semibold">
                      #{incident.public_ref}
                    </span>
                    <span className="bg-ink-100 text-ink-700 rounded-full px-2 py-0.5 text-xs font-medium">
                      {incident.category?.label ?? 'Uncategorised'}
                    </span>
                    <span className="bg-brand-50 text-brand-800 rounded-full px-2 py-0.5 text-xs font-medium">
                      {STATUS_LABELS[incident.status]}
                    </span>
                    {incident.is_emergency && (
                      <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-900">
                        Emergency
                      </span>
                    )}
                    {incident.dispatch && (
                      <span className="rounded-full bg-blue-50 px-2 py-0.5 text-xs font-medium text-blue-800">
                        {DISPATCH_LABELS[incident.dispatch.state]}
                      </span>
                    )}
                  </div>
                  <div className="text-ink-500 mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs">
                    <span className="inline-flex items-center gap-1">
                      <svg
                        aria-hidden="true"
                        viewBox="0 0 24 24"
                        className="text-ink-400 h-3.5 w-3.5 shrink-0"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="1.75"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                      >
                        <path d="M12 21s-6-5.686-6-10a6 6 0 1 1 12 0c0 4.314-6 10-6 10z" />
                        <circle cx="12" cy="11" r="2" />
                      </svg>
                      {incident.location.name}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <svg
                        aria-hidden="true"
                        viewBox="0 0 24 24"
                        className="text-ink-400 h-3.5 w-3.5 shrink-0"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="1.75"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                      >
                        <circle cx="12" cy="12" r="9" />
                        <path d="M12 7v5l3 2" />
                      </svg>
                      {relativeTime(incident.submitted_at)}
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <span
                        aria-hidden="true"
                        className={`h-1.5 w-1.5 rounded-full ${
                          incident.is_assigned ? 'bg-emerald-500' : 'bg-ink-300'
                        }`}
                      />
                      {incident.is_assigned ? 'Assigned' : 'Unassigned'}
                    </span>
                  </div>
                </div>
                <div className="shrink-0">
                  <Link to="/incidents" state={{ selectedRef: incident.public_ref }}>
                    <Button variant="secondary" size="sm">
                      View incident
                    </Button>
                  </Link>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </>
  )
}

export function DashboardPage() {
  const { account } = useAuth()
  const isStudent = !account || account.role === 'student'

  return (
    <AppShell>
      <div className="space-y-6">
        {isStudent ? (
          <StudentDashboard />
        ) : (
          <StaffDashboard role={account.role as 'security' | 'icc' | 'admin'} />
        )}

        <AccountSummaryCard account={account} />
      </div>
    </AppShell>
  )
}
