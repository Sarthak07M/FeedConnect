import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { LocationMap } from '../maps/LocationMap'

export default function DeliveryWorkspacePage() {
  const {
    getMyDeliveryAvailability,
    updateDeliveryAvailability,
    getAvailableDeliveryAssignments,
    getMyDeliveryAssignments,
    acceptDeliveryAssignment,
    rejectDeliveryAssignment,
    markDeliveryPickedUp,
    markDeliveryComplete,
    markDeliveryFailed,
  } = useAuth()
  const [available, setAvailable] = useState(false)
  const [openAssignments, setOpenAssignments] = useState([])
  const [myAssignments, setMyAssignments] = useState([])
  const [reason, setReason] = useState('')
  const [pickupCodes, setPickupCodes] = useState({})
  const [deliveryForms, setDeliveryForms] = useState({})
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const mapPoints = useMemo(
    () => myAssignments.flatMap((assignment) => [
      {
        id: `${assignment.id}-pickup`,
        label: `Pickup · ${assignment.pickupCity}`,
        latitude: assignment.pickupLatitude,
        longitude: assignment.pickupLongitude,
      },
      {
        id: `${assignment.id}-destination`,
        label: `Destination · ${assignment.destinationCity ?? ''}`,
        latitude: assignment.destinationLatitude,
        longitude: assignment.destinationLongitude,
      },
    ]),
    [myAssignments],
  )

  const reload = useCallback(async () => {
    const availability = await getMyDeliveryAvailability()
    const [openPage, assignedPage] = await Promise.all([
      availability.available
        ? getAvailableDeliveryAssignments()
        : Promise.resolve({ content: [] }),
      getMyDeliveryAssignments(),
    ])
    setAvailable(availability.available)
    setOpenAssignments(openPage.content)
    setMyAssignments(assignedPage.content)
  }, [
    getAvailableDeliveryAssignments,
    getMyDeliveryAssignments,
    getMyDeliveryAvailability,
  ])

  useEffect(() => {
    let active = true
    getMyDeliveryAvailability()
      .then(async (availability) => {
        const [openPage, assignedPage] = await Promise.all([
          availability.available
            ? getAvailableDeliveryAssignments()
            : Promise.resolve({ content: [] }),
          getMyDeliveryAssignments(),
        ])
        if (!active) return
        setAvailable(availability.available)
        setOpenAssignments(openPage.content)
        setMyAssignments(assignedPage.content)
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
  }, [getAvailableDeliveryAssignments, getMyDeliveryAssignments, getMyDeliveryAvailability])

  async function runAction(action, successMessage) {
    setBusy(true)
    setError('')
    setNotice('')
    try {
      await action()
      setNotice(successMessage)
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  function assignmentActions(assignment) {
    if (assignment.status === 'ASSIGNED') {
      const pickupCode = pickupCodes[assignment.id] ?? ''
      return (
        <div className="mt-3 flex flex-wrap gap-2">
          <button
            className="rounded border border-slate-300 px-3 py-1.5 text-sm"
            disabled={busy || !reason.trim()}
            onClick={() => {
              if (window.confirm('Release this assignment for reassignment?')) {
                runAction(
                  () => rejectDeliveryAssignment(assignment.id, reason.trim()),
                  'Assignment released for reassignment.',
                )
              }
            }}
            type="button"
          >
            Reject assignment
          </button>
          <label className="basis-full text-sm text-slate-700">
            Pickup verification code
            <input
              autoComplete="one-time-code"
              className="mt-1 block w-full max-w-xs rounded border border-slate-300 px-3 py-2"
              inputMode="numeric"
              maxLength={6}
              onChange={(event) => setPickupCodes((current) => ({
                ...current,
                [assignment.id]: event.target.value,
              }))}
              pattern="[0-9]{6}"
              value={pickupCode}
            />
          </label>
          <button
            className="rounded bg-emerald-700 px-3 py-1.5 text-sm font-semibold text-white"
            disabled={busy || !/^[0-9]{6}$/.test(pickupCode)}
            onClick={() => runAction(
              () => markDeliveryPickedUp(assignment.id, pickupCode),
              'Pickup recorded.',
            )}
            type="button"
          >
            Record pickup
          </button>
          <button
            className="rounded border border-red-300 px-3 py-1.5 text-sm text-red-800"
            disabled={busy || !reason.trim()}
            onClick={() => {
              if (window.confirm('Mark this delivery as failed for administrator review?')) {
                runAction(
                  () => markDeliveryFailed(assignment.id, reason.trim()),
                  'Delivery marked failed for administrator review.',
                )
              }
            }}
            type="button"
          >
            Mark failed
          </button>
        </div>
      )
    }
    if (assignment.status === 'PICKED_UP') {
      const form = deliveryForms[assignment.id] ?? {
        code: '',
        quantityDelivered: String(assignment.quantityReserved),
        notes: '',
      }
      return (
        <div className="mt-3 flex flex-wrap gap-2">
          <label className="basis-full text-sm text-slate-700">
            Delivery verification code
            <input
              autoComplete="one-time-code"
              className="mt-1 block w-full max-w-xs rounded border border-slate-300 px-3 py-2"
              inputMode="numeric"
              maxLength={6}
              onChange={(event) => setDeliveryForms((current) => ({
                ...current,
                [assignment.id]: { ...form, code: event.target.value },
              }))}
              pattern="[0-9]{6}"
              value={form.code}
            />
          </label>
          <label className="text-sm text-slate-700">
            Quantity delivered ({assignment.quantityUnit})
            <input
              className="mt-1 block w-full rounded border border-slate-300 px-3 py-2"
              min="0.001"
              max={assignment.quantityReserved}
              onChange={(event) => setDeliveryForms((current) => ({
                ...current,
                [assignment.id]: { ...form, quantityDelivered: event.target.value },
              }))}
              step="0.001"
              type="number"
              value={form.quantityDelivered}
            />
          </label>
          <label className="basis-full text-sm text-slate-700">
            Delivery notes (optional)
            <input
              className="mt-1 block w-full max-w-xl rounded border border-slate-300 px-3 py-2"
              maxLength={500}
              onChange={(event) => setDeliveryForms((current) => ({
                ...current,
                [assignment.id]: { ...form, notes: event.target.value },
              }))}
              value={form.notes}
            />
          </label>
          <button
            className="rounded bg-emerald-700 px-3 py-1.5 text-sm font-semibold text-white"
            disabled={busy
              || !/^[0-9]{6}$/.test(form.code)
              || !form.quantityDelivered
              || Number(form.quantityDelivered) <= 0
              || Number(form.quantityDelivered) > Number(assignment.quantityReserved)}
            onClick={() => runAction(
              () => markDeliveryComplete(
                assignment.id,
                form.code,
                Number(form.quantityDelivered),
                form.notes,
              ),
              'Delivery recorded.',
            )}
            type="button"
          >
            Record delivery
          </button>
          <button
            className="rounded border border-red-300 px-3 py-1.5 text-sm text-red-800"
            disabled={busy || !reason.trim()}
            onClick={() => {
              if (window.confirm('Mark this delivery as failed for administrator review?')) {
                runAction(
                  () => markDeliveryFailed(assignment.id, reason.trim()),
                  'Delivery marked failed for administrator review.',
                )
              }
            }}
            type="button"
          >
            Mark failed
          </button>
        </div>
      )
    }
    return null
  }

  return (
    <main className="mx-auto max-w-4xl px-6 py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <h1 className="mt-6 text-3xl font-bold text-slate-950">Delivery partner workspace</h1>
      <p className="mt-2 text-sm text-slate-600">
        Your verified account is required to accept assignments. Exact pickup and destination
        addresses are shown only after you accept an assignment.
      </p>

      <section className="mt-6 flex items-center justify-between gap-4 rounded-lg border border-slate-200 bg-white p-4">
        <div>
          <h2 className="font-semibold text-slate-900">Availability</h2>
          <p className="text-sm text-slate-600">
            {available ? 'Available for assignments' : 'Not currently available'}
          </p>
        </div>
        <button
          className="rounded bg-emerald-700 px-4 py-2 font-semibold text-white disabled:opacity-60"
          disabled={busy}
          onClick={() => runAction(
            () => updateDeliveryAvailability(!available),
            `Availability set to ${!available ? 'available' : 'unavailable'}.`,
          )}
          type="button"
        >
          Set {available ? 'unavailable' : 'available'}
        </button>
      </section>

      <label className="mt-4 block text-sm text-slate-700">
        Rejection or failure reason
        <input
          className="mt-1 block w-full rounded border border-slate-300 px-3 py-2"
          maxLength={500}
          onChange={(event) => setReason(event.target.value)}
          value={reason}
        />
      </label>

      {error && <p className="mt-4 text-sm text-red-800" role="alert">{error}</p>}
      {notice && <p className="mt-4 text-sm text-emerald-800" role="status">{notice}</p>}

      <section className="mt-8 space-y-3">
        <h2 className="text-xl font-semibold text-slate-900">Available assignments</h2>
        {loading && <p className="text-sm text-slate-600" role="status">Loading assignments...</p>}
        {!loading && openAssignments.length === 0 && (
          <p className="text-sm text-slate-600">No open assignments are available.</p>
        )}
        {openAssignments.map((assignment) => (
          <article className="rounded-lg border border-slate-200 bg-white p-4" key={assignment.id}>
            <p className="font-semibold text-slate-900">{assignment.status} delivery</p>
            <p className="mt-1 text-sm text-slate-600">
              Pickup: {assignment.pickupCity} · Destination: {assignment.destinationCity ?? 'Not provided'}
              {' · '}Pickup by {new Date(assignment.pickupDeadline).toLocaleString()}
            </p>
            <button
              className="mt-3 rounded bg-emerald-700 px-3 py-1.5 text-sm font-semibold text-white disabled:opacity-60"
              disabled={busy}
              onClick={() => {
                if (window.confirm('Accept this delivery assignment? Exact pickup and destination details will then be available to your account.')) {
                  runAction(
                    () => acceptDeliveryAssignment(assignment.id),
                    'Assignment accepted. Pickup and destination details are now available.',
                  )
                }
              }}
              type="button"
            >
              Accept assignment
            </button>
          </article>
        ))}
      </section>

      <section className="mt-8 space-y-3">
        <h2 className="text-xl font-semibold text-slate-900">Your assignments</h2>
        <LocationMap points={mapPoints} title="Assigned pickup and delivery locations" />
        {!loading && myAssignments.length === 0 && (
          <p className="text-sm text-slate-600">You have no current or recent assignments.</p>
        )}
        {myAssignments.map((assignment) => (
          <article className="rounded-lg border border-slate-200 bg-white p-4" key={assignment.id}>
            <p className="font-semibold text-slate-900">{assignment.status}</p>
            <p className="mt-1 text-sm text-slate-700">
              Pickup: {assignment.pickupAddress ?? assignment.pickupCity}
            </p>
            <p className="mt-1 text-sm text-slate-700">
              Destination: {assignment.destinationAddress ?? assignment.destinationCity ?? 'Not provided'}
            </p>
            <p className="mt-1 text-sm text-slate-700">
              Quantity reserved: {assignment.quantityReserved} {assignment.quantityUnit}
            </p>
            <p className="mt-1 text-xs text-slate-500">
              Pickup deadline {new Date(assignment.pickupDeadline).toLocaleString()}
            </p>
            {assignmentActions(assignment)}
          </article>
        ))}
      </section>
    </main>
  )
}
