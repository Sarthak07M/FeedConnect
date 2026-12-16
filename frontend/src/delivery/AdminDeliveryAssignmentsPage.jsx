import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

export default function AdminDeliveryAssignmentsPage() {
  const { getAdminDeliveryAssignments, reassignDeliveryAssignment } = useAuth()
  const [assignments, setAssignments] = useState([])
  const [reasons, setReasons] = useState({})
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const reload = useCallback(async () => {
    const result = await getAdminDeliveryAssignments()
    setAssignments(result.content)
  }, [getAdminDeliveryAssignments])

  useEffect(() => {
    let active = true
    getAdminDeliveryAssignments()
      .then((result) => {
        if (active) setAssignments(result.content)
      })
      .catch((requestError) => {
        if (active) setError(requestError.message)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [getAdminDeliveryAssignments])

  async function reassign(assignment) {
    setError('')
    setNotice('')
    try {
      await reassignDeliveryAssignment(assignment.id, reasons[assignment.id].trim())
      setNotice('Assignment returned to the open queue.')
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  return (
    <main className="mx-auto max-w-4xl px-6 py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <h1 className="mt-6 text-3xl font-bold text-slate-950">Delivery assignment oversight</h1>
      <p className="mt-2 text-sm text-slate-600">
        Reassignment is limited to deliveries that have not recorded pickup.
      </p>
      {error && <p className="mt-4 text-sm text-red-800" role="alert">{error}</p>}
      {notice && <p className="mt-4 text-sm text-emerald-800" role="status">{notice}</p>}
      <section className="mt-6 space-y-3">
        {loading && <p className="text-sm text-slate-600" role="status">Loading assignments...</p>}
        {assignments.map((assignment) => (
          <article className="rounded-lg border border-slate-200 bg-white p-4" key={assignment.id}>
            <p className="font-semibold text-slate-900">{assignment.status}</p>
            <p className="mt-1 text-sm text-slate-600">
              Listing {assignment.listingId} · recipient {assignment.recipientId}
              {assignment.partnerId && ` · partner ${assignment.partnerId}`}
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Pickup deadline {new Date(assignment.pickupDeadline).toLocaleString()}
            </p>
            {['ASSIGNED', 'REJECTED', 'FAILED'].includes(assignment.status)
              && !assignment.pickedUpAt && (
                <div className="mt-3 flex flex-wrap gap-2">
                  <input
                    aria-label="Reassignment reason"
                    className="min-w-52 flex-1 rounded border border-slate-300 px-3 py-1.5 text-sm"
                    maxLength={500}
                    onChange={(event) => setReasons((current) => ({
                      ...current,
                      [assignment.id]: event.target.value,
                    }))}
                    value={reasons[assignment.id] ?? ''}
                  />
                  <button
                    className="rounded bg-emerald-700 px-3 py-1.5 text-sm font-semibold text-white disabled:opacity-60"
                    disabled={!reasons[assignment.id]?.trim()}
                    onClick={() => {
                      if (window.confirm('Return this assignment to the open queue?')) {
                        reassign(assignment)
                      }
                    }}
                    type="button"
                  >
                    Reassign
                  </button>
                </div>
              )}
          </article>
        ))}
        {!loading && assignments.length === 0 && (
          <p className="text-sm text-slate-600">No delivery assignments have been created.</p>
        )}
      </section>
    </main>
  )
}
