import { useCallback, useEffect, useState } from 'react'

import { useAuth } from '../auth/useAuth'

const POLL_INTERVAL_MS = 10_000

/**
 * The caller's unread notification count, refreshed on an interval.
 *
 * Polling is paused while the browser tab is hidden and resumes immediately
 * when focus returns, avoiding wasted API calls on background tabs.
 */
export function useUnreadCount(): { unreadCount: number; refresh: () => void } {
  const { api, status } = useAuth()
  const [unreadCount, setUnreadCount] = useState(0)
  const [nonce, setNonce] = useState(0)

  const refresh = useCallback(() => setNonce((n) => n + 1), [])

  useEffect(() => {
    if (status !== 'authenticated') return

    let cancelled = false

    function poll() {
      void api
        .notifications(1, 0)
        .then((result) => {
          if (!cancelled) setUnreadCount(result.unread_count)
        })
        .catch(() => {
          // Keep the last-known count on transient network blips.
        })
    }

    poll()
    const timer = window.setInterval(() => {
      if (typeof document === 'undefined' || document.visibilityState === 'visible') {
        poll()
      }
    }, POLL_INTERVAL_MS)

    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        poll()
      }
    }
    if (typeof document !== 'undefined') {
      document.addEventListener('visibilitychange', onVisibilityChange)
    }

    return () => {
      cancelled = true
      window.clearInterval(timer)
      if (typeof document !== 'undefined') {
        document.removeEventListener('visibilitychange', onVisibilityChange)
      }
    }
  }, [api, status, nonce])

  return { unreadCount: status === 'authenticated' ? unreadCount : 0, refresh }
}
