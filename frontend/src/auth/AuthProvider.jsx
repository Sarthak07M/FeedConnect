import { useEffect, useMemo, useState } from 'react'
import { AuthContext } from './authContext'

const apiBaseUrl = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

async function request(path, body, accessToken, method = 'POST') {
  const response = await fetch(`${apiBaseUrl}${path}`, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
    },
    ...(body ? { body: JSON.stringify(body) } : {}),
  })
  const payload = response.status === 204 ? {} : await response.json()
  if (!response.ok) {
    throw new Error(payload.message ?? 'The request could not be completed.')
  }
  return payload
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(null)
  const [sessionError, setSessionError] = useState('')

  useEffect(() => {
    if (!session) {
      return undefined
    }

    const expiresIn = Date.parse(session.accessTokenExpiresAt) - Date.now()
    const refreshDelay = Math.max(0, expiresIn - 60_000)
    const timer = window.setTimeout(async () => {
      try {
        const result = await request('/api/v1/auth/refresh', {
          refreshToken: session.refreshToken,
        })
        setSession({ ...result, user: session.user })
      } catch {
        setSessionError('Your session expired. Please sign in again.')
        setSession(null)
      }
    }, refreshDelay)

    return () => window.clearTimeout(timer)
  }, [session])

  const value = useMemo(
    () => ({
      session,
      sessionError,
      login: async (email, password) => {
        const result = await request('/api/v1/auth/login', { email, password })
        const user = await request('/api/v1/users/me', null, result.accessToken, 'GET')
        const authenticatedSession = { ...result, user }
        setSessionError('')
        setSession(authenticatedSession)
        return authenticatedSession
      },
      register: async (email, password, role) => {
        const result = await request('/api/v1/auth/register', { email, password, role })
        const user = await request('/api/v1/users/me', null, result.accessToken, 'GET')
        const authenticatedSession = { ...result, user }
        setSessionError('')
        setSession(authenticatedSession)
        return authenticatedSession
      },
      refresh: async () => {
        if (!session?.refreshToken) {
          throw new Error('Sign in again to continue.')
        }
        const result = await request('/api/v1/auth/refresh', {
          refreshToken: session.refreshToken,
        })
        const refreshedSession = { ...result, user: session.user }
        setSession(refreshedSession)
        return refreshedSession
      },
      logout: async () => {
        if (session?.refreshToken) {
          await request('/api/v1/auth/logout', { refreshToken: session.refreshToken })
        }
        setSession(null)
        setSessionError('')
      },
      getMyProfile: async () =>
        request('/api/v1/users/me/profile', null, session?.accessToken, 'GET'),
      saveMyProfile: async (profile) =>
        request('/api/v1/users/me/profile', profile, session?.accessToken, 'PUT'),
      getNotifications: async (page = 0, size = 10) =>
        request(
          `/api/v1/notifications?page=${page}&size=${size}`,
          null,
          session?.accessToken,
          'GET',
        ),
      getUnreadNotificationCount: async () =>
        request('/api/v1/notifications/unread-count', null, session?.accessToken, 'GET'),
      markNotificationRead: async (notificationId) =>
        request(
          `/api/v1/notifications/${notificationId}/read`,
          {},
          session?.accessToken,
          'PATCH',
        ),
      getPendingProfiles: async (page = 0, size = 20) =>
        request(
          `/api/v1/admin/profiles/pending?page=${page}&size=${size}`,
          null,
          session?.accessToken,
          'GET',
        ),
      getAdminProfile: async (userId) =>
        request(`/api/v1/admin/users/${userId}/profile`, null, session?.accessToken, 'GET'),
      reviewProfile: async (userId, decision) =>
        request(
          `/api/v1/admin/users/${userId}/verification`,
          decision,
          session?.accessToken,
          'PATCH',
        ),
      updateAccountStatus: async (userId, update) =>
        request(`/api/v1/admin/users/${userId}/status`, update, session?.accessToken, 'PATCH'),
      getAdminDashboardSummary: async () =>
        request('/api/v1/admin/dashboard', null, session?.accessToken, 'GET'),
      getAdminFoodListings: async (page = 0, size = 10, filters = {}) => {
        const query = new URLSearchParams({ page: String(page), size: String(size) })
        if (filters.status) query.set('status', filters.status)
        if (filters.search) query.set('search', filters.search)
        return request(
          `/api/v1/admin/food-listings?${query}`,
          null,
          session?.accessToken,
          'GET',
        )
      },
      getAdminAllocations: async (page = 0, size = 10, filters = {}) => {
        const query = new URLSearchParams({ page: String(page), size: String(size) })
        if (filters.status) query.set('status', filters.status)
        if (filters.search) query.set('search', filters.search)
        return request(
          `/api/v1/admin/allocations?${query}`,
          null,
          session?.accessToken,
          'GET',
        )
      },
      getAdminAuditEvents: async (page = 0, size = 10, filters = {}) => {
        const query = new URLSearchParams({ page: String(page), size: String(size) })
        for (const field of ['aggregateType', 'action', 'from', 'to']) {
          if (filters[field]) query.set(field === 'aggregateType' ? 'aggregateType' : field, filters[field])
        }
        return request(
          `/api/v1/admin/audit-events?${query}`,
          null,
          session?.accessToken,
          'GET',
        )
      },
      getMyFoodListings: async (page = 0, size = 20) =>
        request(`/api/v1/food-listings/mine?page=${page}&size=${size}`, null, session?.accessToken, 'GET'),
      createFoodListing: async (listing) =>
        request('/api/v1/food-listings', listing, session?.accessToken),
      updateFoodListing: async (listingId, listing) =>
        request(`/api/v1/food-listings/${listingId}`, listing, session?.accessToken, 'PUT'),
      publishFoodListing: async (listingId) =>
        request(`/api/v1/food-listings/${listingId}/publish`, {}, session?.accessToken),
      withdrawFoodListing: async (listingId) =>
        request(`/api/v1/food-listings/${listingId}/withdraw`, {}, session?.accessToken),
      getRecipientRequirements: async () =>
        request('/api/v1/recipients/me/requirements', null, session?.accessToken, 'GET'),
      saveRecipientRequirements: async (requirements) =>
        request('/api/v1/recipients/me/requirements', { requirements }, session?.accessToken, 'PUT'),
      discoverFoodListings: async (page = 0, size = 20) =>
        request(`/api/v1/food-listings/discover?page=${page}&size=${size}`, null, session?.accessToken, 'GET'),
      createFoodRequest: async (listingId, foodRequest) =>
        request(`/api/v1/food-listings/${listingId}/requests`, foodRequest, session?.accessToken),
      getMyFoodRequests: async (page = 0, size = 20) =>
        request(`/api/v1/recipients/me/requests?page=${page}&size=${size}`, null, session?.accessToken, 'GET'),
      getProviderFoodRequests: async (page = 0, size = 20) =>
        request(`/api/v1/providers/me/requests?page=${page}&size=${size}`, null, session?.accessToken, 'GET'),
      getFoodMatchCandidates: async (listingId, page = 0, size = 20) =>
        request(
          `/api/v1/food-listings/${listingId}/matches?page=${page}&size=${size}`,
          null,
          session?.accessToken,
          'GET',
        ),
      acceptFoodRequest: async (requestId) =>
        request(`/api/v1/food-requests/${requestId}/accept`, {}, session?.accessToken),
      rejectFoodRequest: async (requestId, reason) =>
        request(
          `/api/v1/food-requests/${requestId}/reject`,
          { reason },
          session?.accessToken,
        ),
      cancelFoodRequest: async (requestId) =>
        request(`/api/v1/food-requests/${requestId}/cancel`, {}, session?.accessToken),
      getMyDeliveryAvailability: async () =>
        request('/api/v1/delivery-partners/me/availability', null, session?.accessToken, 'GET'),
      updateDeliveryAvailability: async (available) =>
        request(
          '/api/v1/delivery-partners/me/availability',
          { available },
          session?.accessToken,
          'PUT',
        ),
      getAvailableDeliveryAssignments: async (page = 0, size = 20) =>
        request(
          `/api/v1/delivery-partners/me/assignments/available?page=${page}&size=${size}`,
          null,
          session?.accessToken,
          'GET',
        ),
      getMyDeliveryAssignments: async (page = 0, size = 20) =>
        request(
          `/api/v1/delivery-partners/me/assignments?page=${page}&size=${size}`,
          null,
          session?.accessToken,
          'GET',
        ),
      acceptDeliveryAssignment: async (assignmentId) =>
        request(`/api/v1/delivery-assignments/${assignmentId}/accept`, {}, session?.accessToken),
      rejectDeliveryAssignment: async (assignmentId, reason) =>
        request(
          `/api/v1/delivery-assignments/${assignmentId}/reject`,
          { reason },
          session?.accessToken,
        ),
      issuePickupOtp: async (assignmentId) =>
        request(`/api/v1/delivery-assignments/${assignmentId}/pickup-otp`, {}, session?.accessToken),
      issueDeliveryOtp: async (assignmentId) =>
        request(`/api/v1/delivery-assignments/${assignmentId}/delivery-otp`, {}, session?.accessToken),
      markDeliveryPickedUp: async (assignmentId, code) =>
        request(
          `/api/v1/delivery-assignments/${assignmentId}/pickup`,
          { code },
          session?.accessToken,
        ),
      markDeliveryComplete: async (assignmentId, code, quantityDelivered, notes) =>
        request(
          `/api/v1/delivery-assignments/${assignmentId}/delivery`,
          { code, quantityDelivered, notes: notes || null },
          session?.accessToken,
        ),
      markDeliveryFailed: async (assignmentId, reason) =>
        request(
          `/api/v1/delivery-assignments/${assignmentId}/fail`,
          { reason },
          session?.accessToken,
        ),
      getAdminDeliveryAssignments: async (page = 0, size = 20, filters = {}) => {
        const query = new URLSearchParams({ page: String(page), size: String(size) })
        if (filters.status) query.set('status', filters.status)
        if (filters.search) query.set('search', filters.search)
        return request(
          `/api/v1/admin/delivery-assignments?${query}`,
          null,
          session?.accessToken,
          'GET',
        )
      },
      reassignDeliveryAssignment: async (assignmentId, reason) =>
        request(
          `/api/v1/admin/delivery-assignments/${assignmentId}/reassign`,
          { reason },
          session?.accessToken,
        ),
      reportDeliveryUtilization: async (assignmentId, report) =>
        request(
          `/api/v1/delivery-assignments/${assignmentId}/utilization`,
          report,
          session?.accessToken,
        ),
    }),
    [session, sessionError],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
