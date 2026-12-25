import { useCallback, useEffect, useState } from 'react'

import { useAuth } from '../auth/useAuth'
import type { CampusLocation, ReportCategory } from '../lib/api'

interface CatalogSnapshot {
  locations: CampusLocation[] | null
  categories: ReportCategory[] | null
  error: unknown
  expiresAt: number
}

interface CatalogResult extends CatalogSnapshot {
  /** Which fetch produced this, so staleness is derivable rather than tracked. */
  nonce: number
}

interface CatalogState {
  locations: CampusLocation[] | null
  categories: ReportCategory[] | null
  loading: boolean
  error: unknown
  reload: () => void
}

const CATALOG_TTL_MS = 5 * 60 * 1000
const catalogCache = new WeakMap<object, CatalogSnapshot>()
const inFlightCatalog = new WeakMap<object, Promise<CatalogSnapshot>>()

function fetchCatalog(api: ReturnType<typeof useAuth>['api']): Promise<CatalogSnapshot> {
  const existing = inFlightCatalog.get(api)
  if (existing) return existing

  const promise = Promise.allSettled([api.locations(), api.categories()])
    .then(([locationResult, categoryResult]) => {
      const error =
        locationResult.status === 'rejected'
          ? locationResult.reason
          : categoryResult.status === 'rejected'
            ? categoryResult.reason
            : null

      const snapshot: CatalogSnapshot = {
        locations: locationResult.status === 'fulfilled' ? locationResult.value : null,
        categories: categoryResult.status === 'fulfilled' ? categoryResult.value : null,
        error,
        expiresAt: Date.now() + CATALOG_TTL_MS,
      }
      if (error === null) {
        catalogCache.set(api, snapshot)
      }
      return snapshot
    })
    .finally(() => {
      inFlightCatalog.delete(api)
    })

  inFlightCatalog.set(api, promise)
  return promise
}

/**
 * Loads the campus location and report category vocabularies.
 *
 * Uses an in-memory cache keyed by the `api` client instance (5-minute TTL)
 * and deduplicates concurrent requests so navigating between `/dashboard`,
 * `/report`, and `/incidents` does not repeat catalog queries.
 */
export function useCatalog(): CatalogState {
  const { api, status } = useAuth()
  const [nonce, setNonce] = useState(0)
  const [result, setResult] = useState<CatalogResult | null>(() => {
    if (status !== 'authenticated') return null
    const cached = catalogCache.get(api)
    return cached ? { ...cached, nonce: 0 } : null
  })

  const reload = useCallback(() => {
    catalogCache.delete(api)
    inFlightCatalog.delete(api)
    setNonce((n) => n + 1)
  }, [api])

  useEffect(() => {
    if (status !== 'authenticated') return

    const cached = catalogCache.get(api)
    if (nonce === 0 && cached && Date.now() < cached.expiresAt) {
      return
    }

    let cancelled = false
    void fetchCatalog(api).then((snapshot) => {
      if (cancelled) return
      setResult({ ...snapshot, nonce })
    })

    return () => {
      cancelled = true
    }
  }, [api, status, nonce])

  const loading = status === 'authenticated' && result?.nonce !== nonce

  return {
    locations: result?.locations ?? null,
    categories: result?.categories ?? null,
    loading,
    error: result?.error ?? null,
    reload,
  }
}
