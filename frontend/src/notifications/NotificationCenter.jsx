import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '../auth/useAuth'

export default function NotificationCenter() {
  const { getNotifications, getUnreadNotificationCount, markNotificationRead } = useAuth()
  const [notifications, setNotifications] = useState([])
  const [unreadCount, setUnreadCount] = useState(0)
  const [loading, setLoading] = useState(true)
  const [busyId, setBusyId] = useState('')
  const [error, setError] = useState('')

  const refresh = useCallback(async () => {
    try {
      const [page, count] = await Promise.all([
        getNotifications(),
        getUnreadNotificationCount(),
      ])
      setNotifications(page.content)
      setUnreadCount(count.unreadCount)
      setError('')
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setLoading(false)
    }
  }, [getNotifications, getUnreadNotificationCount])

  useEffect(() => {
    const initialLoad = window.setTimeout(refresh, 0)
    const timer = window.setInterval(refresh, 30_000)
    return () => {
      window.clearTimeout(initialLoad)
      window.clearInterval(timer)
    }
  }, [refresh])

  async function markRead(notificationId) {
    setBusyId(notificationId)
    setError('')
    try {
      await markNotificationRead(notificationId)
      await refresh()
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusyId('')
    }
  }

  return (
    <section
      aria-labelledby="notification-center-title"
      className="mt-8 rounded-xl border border-slate-200 bg-white p-5 shadow-sm"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold text-slate-900" id="notification-center-title">
          Notifications
        </h2>
        <span className="rounded-full bg-emerald-50 px-3 py-1 text-sm font-semibold text-emerald-900">
          {unreadCount} unread
        </span>
      </div>
      {error && <p className="mt-3 text-sm text-red-800" role="alert">{error}</p>}
      {loading ? (
        <p className="mt-4 text-sm text-slate-600" role="status">Loading notifications...</p>
      ) : notifications.length === 0 ? (
        <p className="mt-4 text-sm text-slate-600">No notifications yet.</p>
      ) : (
        <ul className="mt-4 divide-y divide-slate-100">
          {notifications.map((notification) => (
            <li className="flex flex-wrap items-start justify-between gap-3 py-3" key={notification.id}>
              <div>
                <p className="font-medium text-slate-900">
                  {notification.title}
                  {!notification.readAt && (
                    <span className="ml-2 inline-block h-2 w-2 rounded-full bg-emerald-600" aria-label="Unread" />
                  )}
                </p>
                <p className="mt-1 text-sm text-slate-600">{notification.message}</p>
                <time className="mt-1 block text-xs text-slate-500" dateTime={notification.createdAt}>
                  {new Date(notification.createdAt).toLocaleString()}
                </time>
              </div>
              {!notification.readAt && (
                <button
                  className="rounded border border-slate-300 px-3 py-1.5 text-sm font-semibold text-slate-700 disabled:opacity-60"
                  disabled={busyId === notification.id}
                  onClick={() => markRead(notification.id)}
                  type="button"
                >
                  {busyId === notification.id ? 'Saving...' : 'Mark read'}
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
