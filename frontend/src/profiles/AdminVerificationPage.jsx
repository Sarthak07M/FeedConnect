import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

export default function AdminVerificationPage() {
  const {
    session,
    getPendingProfiles,
    getAdminProfile,
    reviewProfile,
    updateAccountStatus,
  } = useAuth()
  const [queue, setQueue] = useState([])
  const [selected, setSelected] = useState(null)
  const [lookupId, setLookupId] = useState('')
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')
  const [queueLoading, setQueueLoading] = useState(true)
  const [busy, setBusy] = useState(false)

  async function loadQueue() {
    const result = await getPendingProfiles()
    setQueue(result.content)
  }

  useEffect(() => {
    let active = true
    getPendingProfiles()
      .then((result) => {
        if (active) setQueue(result.content)
      })
      .catch((requestError) => {
        if (active) setError(requestError.message)
      })
      .finally(() => {
        if (active) setQueueLoading(false)
      })
    return () => {
      active = false
    }
  }, [getPendingProfiles])

  async function selectProfile(userId) {
    setError('')
    try {
      setSelected(await getAdminProfile(userId))
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  async function lookupProfile(event) {
    event.preventDefault()
    await selectProfile(lookupId.trim())
  }

  async function decide(status) {
    if (!selected) return
    setBusy(true)
    setError('')
    try {
      const updated = await reviewProfile(selected.userId, {
        status,
        reason: reason || null,
      })
      setSelected(updated)
      setReason('')
      await loadQueue()
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  async function toggleAccountStatus() {
    if (!selected) return
    const status = selected.accountStatus === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
    setBusy(true)
    setError('')
    try {
      await updateAccountStatus(selected.userId, {
        status,
        reason: reason || 'Administrative account status update',
      })
      setSelected(await getAdminProfile(selected.userId))
      setReason('')
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="mx-auto max-w-5xl px-6 py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <h1 className="mt-6 text-3xl font-bold text-slate-950">Profile administration</h1>
      <p className="mt-2 text-slate-600">Review submitted profiles and account status.</p>
      {error && <p className="mt-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error}</p>}
      <div className="mt-6 grid gap-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.3fr)]">
        <section className="rounded-lg border border-slate-200 bg-white p-5">
          <h2 className="font-semibold">Pending verification</h2>
          {queueLoading ? (
            <p className="mt-3 text-sm text-slate-600" role="status">Loading pending profiles...</p>
          ) : queue.length === 0 ? (
            <p className="mt-3 text-sm text-slate-600">No pending profiles.</p>
          ) : (
            <ul className="mt-3 divide-y divide-slate-200">
              {queue.map((item) => (
                <li className="py-3" key={item.userId}>
                  <button
                    className="text-left text-sm text-emerald-800 underline"
                    onClick={() => selectProfile(item.userId)}
                    type="button"
                  >
                    {item.email}
                  </button>
                  <p className="text-xs text-slate-500">{item.role} · {item.profileComplete ? 'Complete' : 'Incomplete'}</p>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section className="rounded-lg border border-slate-200 bg-white p-5">
          <h2 className="font-semibold">Selected profile</h2>
          <form className="mt-3 flex gap-2" onSubmit={lookupProfile}>
            <label className="sr-only" htmlFor="profile-user-id">User ID</label>
            <input
              className="min-w-0 flex-1 rounded-md border border-slate-300 px-3 py-2 text-sm"
              id="profile-user-id"
              onChange={(event) => setLookupId(event.target.value)}
              placeholder="Load profile by user ID"
              value={lookupId}
            />
            <button className="rounded-md border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700" type="submit">
              Load
            </button>
          </form>
          {!selected ? (
            <p className="mt-3 text-sm text-slate-600">Select a profile to review.</p>
          ) : (
            <>
              <dl className="mt-3 grid gap-2 text-sm sm:grid-cols-2">
                <div><dt className="text-slate-500">Email</dt><dd>{selected.email}</dd></div>
                <div><dt className="text-slate-500">User ID</dt><dd className="break-all">{selected.userId}</dd></div>
                <div><dt className="text-slate-500">Role</dt><dd>{selected.role}</dd></div>
                <div><dt className="text-slate-500">Contact</dt><dd>{selected.contactName || 'Not provided'}</dd></div>
                <div><dt className="text-slate-500">Phone</dt><dd>{selected.phoneNumber || 'Not provided'}</dd></div>
                <div><dt className="text-slate-500">Address</dt><dd>{[selected.addressLine1, selected.city, selected.region, selected.postalCode].filter(Boolean).join(', ') || 'Not provided'}</dd></div>
                <div><dt className="text-slate-500">Verification</dt><dd>{selected.verificationStatus}</dd></div>
                <div><dt className="text-slate-500">Account</dt><dd>{selected.accountStatus}</dd></div>
                {selected.provider && <div><dt className="text-slate-500">Provider</dt><dd>{selected.provider.organizationName || 'Not provided'} · {selected.provider.providerType || 'Not specified'}</dd></div>}
                {selected.recipient && <div><dt className="text-slate-500">Recipient needs</dt><dd>{selected.recipient.animalCategories || 'Not provided'} · {selected.recipient.foodRequirements || 'Not provided'}</dd></div>}
                {selected.deliveryPartner && <div><dt className="text-slate-500">Partner</dt><dd>{selected.deliveryPartner.partnerType || 'Not specified'} · {selected.deliveryPartner.transportMode || 'Not specified'}</dd></div>}
              </dl>
              <label className="mt-4 block text-sm font-medium text-slate-700">
                Review / status reason
                <textarea
                  className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
                  onChange={(event) => setReason(event.target.value)}
                  rows={3}
                  value={reason}
                />
              </label>
              {selected.verificationStatus === 'PENDING' && (
                <div className="mt-4 flex flex-wrap gap-3">
                  <button className="rounded-md bg-emerald-700 px-3 py-2 text-sm font-semibold text-white disabled:opacity-60" disabled={busy || !selected.profileComplete} onClick={() => decide('VERIFIED')} type="button">Verify</button>
                  <button className="rounded-md border border-red-300 px-3 py-2 text-sm font-semibold text-red-800 disabled:opacity-60" disabled={busy || !reason.trim()} onClick={() => decide('REJECTED')} type="button">Reject</button>
                </div>
              )}
              {selected.userId !== session.user.id && (
                <button
                  className="mt-4 rounded-md border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 disabled:opacity-60"
                  disabled={busy}
                  onClick={toggleAccountStatus}
                  type="button"
                >
                  {selected.accountStatus === 'ACTIVE' ? 'Deactivate account' : 'Activate account'}
                </button>
              )}
            </>
          )}
        </section>
      </div>
    </main>
  )
}
