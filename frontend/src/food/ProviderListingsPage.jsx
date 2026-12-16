import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

const blankForm = {
  title: '',
  description: '',
  ingredients: '',
  quantity: '',
  quantityUnit: '',
  preparedAt: '',
  storageConditions: '',
  pickupDeadline: '',
  ingredientsDisclosed: false,
  storageDetailsDisclosed: false,
  suitability: '',
}

function localDateTime(value) {
  const date = new Date(value)
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000)
    .toISOString()
    .slice(0, 16)
}

function formFromListing(listing) {
  return {
    title: listing.title,
    description: listing.description ?? '',
    ingredients: listing.ingredients,
    quantity: String(listing.quantityTotal),
    quantityUnit: listing.quantityUnit,
    preparedAt: localDateTime(listing.preparedAt),
    storageConditions: listing.storageConditions,
    pickupDeadline: localDateTime(listing.pickupDeadline),
    ingredientsDisclosed: listing.ingredientsDisclosed,
    storageDetailsDisclosed: listing.storageDetailsDisclosed,
    suitability: listing.suitability
      .map((item) => `${item.animalCategory} | ${item.foodRequirement}`)
      .join('\n'),
  }
}

export default function ProviderListingsPage() {
  const {
    getMyFoodListings,
    getProviderFoodRequests,
    getFoodMatchCandidates,
    createFoodListing,
    updateFoodListing,
    publishFoodListing,
    withdrawFoodListing,
    acceptFoodRequest,
    rejectFoodRequest,
    issuePickupOtp,
  } = useAuth()
  const [listings, setListings] = useState([])
  const [requests, setRequests] = useState([])
  const [matches, setMatches] = useState({})
  const [rejectionReasons, setRejectionReasons] = useState({})
  const [pickupCodes, setPickupCodes] = useState({})
  const [loading, setLoading] = useState(true)
  const [form, setForm] = useState(blankForm)
  const [editingId, setEditingId] = useState(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)

  const reload = useCallback(async () => {
    const [result, requestPage] = await Promise.all([
      getMyFoodListings(),
      getProviderFoodRequests(),
    ])
    setListings(result.content)
    setRequests(requestPage.content)
    setMatches({})
  }, [getMyFoodListings, getProviderFoodRequests])

  useEffect(() => {
    let active = true
    Promise.all([getMyFoodListings(), getProviderFoodRequests()])
      .then(([result, requestPage]) => {
        if (active) {
          setListings(result.content)
          setRequests(requestPage.content)
        }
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
  }, [getMyFoodListings, getProviderFoodRequests])

  function setField(name, value) {
    setForm((current) => ({ ...current, [name]: value }))
  }

  async function submit(event) {
    event.preventDefault()
    const suitability = form.suitability
      .split(/\r?\n/)
      .filter((line) => line.trim())
      .map((line) => {
        const separator = line.indexOf('|')
        return separator < 0
          ? null
          : {
            animalCategory: line.slice(0, separator).trim(),
            foodRequirement: line.slice(separator + 1).trim(),
          }
      })
    if (!suitability.length || suitability.some((item) =>
      !item || !item.animalCategory || !item.foodRequirement)) {
      setError('Enter each suitability label as “animal category | food requirement”.')
      return
    }
    setBusy(true)
    setError('')
    setNotice('')
    const payload = {
      title: form.title,
      description: form.description || null,
      ingredients: form.ingredients,
      quantity: Number(form.quantity),
      quantityUnit: form.quantityUnit,
      preparedAt: new Date(form.preparedAt).toISOString(),
      storageConditions: form.storageConditions,
      pickupDeadline: new Date(form.pickupDeadline).toISOString(),
      ingredientsDisclosed: form.ingredientsDisclosed,
      storageDetailsDisclosed: form.storageDetailsDisclosed,
      suitability,
    }
    try {
      if (editingId) {
        await updateFoodListing(editingId, payload)
        setNotice('Draft updated.')
      } else {
        await createFoodListing(payload)
        setNotice('Draft created.')
      }
      setEditingId(null)
      setForm(blankForm)
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  async function runAction(action, successMessage) {
    setError('')
    setNotice('')
    try {
      await action()
      setNotice(successMessage)
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  async function loadMatches(listingId) {
    setError('')
    try {
      const result = await getFoodMatchCandidates(listingId)
      setMatches((current) => ({ ...current, [listingId]: result.content }))
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  async function generatePickupCode(assignmentId) {
    setError('')
    setNotice('')
    try {
      const challenge = await issuePickupOtp(assignmentId)
      setPickupCodes((current) => ({ ...current, [assignmentId]: challenge.code }))
      setNotice(`Pickup code expires at ${new Date(challenge.expiresAt).toLocaleTimeString()}.`)
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  function editDraft(listing) {
    setEditingId(listing.id)
    setForm(formFromListing(listing))
    setNotice('')
    setError('')
  }

  return (
    <main className="mx-auto max-w-4xl px-6 py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <h1 className="mt-6 text-3xl font-bold text-slate-950">Food listings</h1>
      <p className="mt-2 text-sm text-slate-600">
        Listing categories are discovery labels, not a veterinary safety assessment.
      </p>
      <p className="mt-3 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-950">
        Development-only provisional checklist. It checks disclosure declarations only and does not
        establish that food is safe for animals. Publishing stays disabled outside the development
        profile until a qualified-reviewed policy is approved.
      </p>

      <form className="mt-6 grid gap-4 rounded-lg border border-slate-200 bg-white p-5 sm:grid-cols-2" onSubmit={submit}>
        <h2 className="font-semibold sm:col-span-2">{editingId ? 'Edit draft' : 'Create a draft'}</h2>
        <Field label="Title" value={form.title} onChange={(value) => setField('title', value)} required />
        <Field label="Quantity" type="number" step="0.001" min="0.001" value={form.quantity} onChange={(value) => setField('quantity', value)} required />
        <Field label="Unit (exact unit matching only)" value={form.quantityUnit} onChange={(value) => setField('quantityUnit', value)} required />
        <Field label="Prepared at" type="datetime-local" value={form.preparedAt} onChange={(value) => setField('preparedAt', value)} required />
        <Field label="Pickup deadline" type="datetime-local" value={form.pickupDeadline} onChange={(value) => setField('pickupDeadline', value)} required />
        <TextArea
          label="Suitability discovery labels (one animal category | food requirement pair per line)"
          value={form.suitability}
          onChange={(value) => setField('suitability', value)}
          required
        />
        <TextArea label="Description" value={form.description} onChange={(value) => setField('description', value)} />
        <TextArea label="Ingredients" value={form.ingredients} onChange={(value) => setField('ingredients', value)} required />
        <TextArea label="Storage conditions" value={form.storageConditions} onChange={(value) => setField('storageConditions', value)} required />
        <label className="flex items-start gap-2 text-sm text-slate-700">
          <input
            checked={form.ingredientsDisclosed}
            className="mt-1"
            onChange={(event) => setField('ingredientsDisclosed', event.target.checked)}
            type="checkbox"
          />
          Ingredients are fully disclosed to the best of my knowledge.
        </label>
        <label className="flex items-start gap-2 text-sm text-slate-700">
          <input
            checked={form.storageDetailsDisclosed}
            className="mt-1"
            onChange={(event) => setField('storageDetailsDisclosed', event.target.checked)}
            type="checkbox"
          />
          Storage details are accurately disclosed to the best of my knowledge.
        </label>
        <div className="flex gap-3 sm:col-span-2">
          <button
            className="rounded-md bg-emerald-700 px-4 py-2 font-semibold text-white disabled:opacity-60"
            disabled={busy}
            type="submit"
          >
            {busy ? 'Saving...' : editingId ? 'Save draft' : 'Create draft'}
          </button>
          {editingId && (
            <button
              className="rounded-md border border-slate-300 px-4 py-2 font-semibold text-slate-700"
              onClick={() => { setEditingId(null); setForm(blankForm) }}
              type="button"
            >
              Cancel edit
            </button>
          )}
        </div>
      </form>

      {error && <p className="mt-4 text-sm text-red-800" role="alert">{error}</p>}
      {notice && <p className="mt-4 text-sm text-emerald-800" role="status">{notice}</p>}

      <section className="mt-8 space-y-4">
        <h2 className="text-xl font-semibold text-slate-900">Your listings</h2>
        {loading && <p className="text-sm text-slate-600" role="status">Loading your listings...</p>}
        {!loading && listings.length === 0 && <p className="text-sm text-slate-600">No listings yet.</p>}
        {listings.map((listing) => (
          <article className="rounded-lg border border-slate-200 bg-white p-5" key={listing.id}>
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <h3 className="font-semibold text-slate-900">{listing.title}</h3>
                <p className="mt-1 text-sm text-slate-600">
                  {listing.quantityRemaining} / {listing.quantityTotal} {listing.quantityUnit} remaining
                  {' · '}Pickup by {new Date(listing.pickupDeadline).toLocaleString()}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {listing.status} · {listing.eligibilityStatus}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                {listing.status === 'DRAFT' && (
                  <>
                    <button className="rounded border border-slate-300 px-3 py-1 text-sm" onClick={() => editDraft(listing)} type="button">
                      Edit
                    </button>
                    <button
                      className="rounded bg-emerald-700 px-3 py-1 text-sm font-semibold text-white"
                      onClick={() => runAction(
                        () => publishFoodListing(listing.id),
                        'Listing published.',
                      )}
                      type="button"
                    >
                      Publish
                    </button>
                  </>
                )}
                {['ACTIVE', 'PARTIALLY_ALLOCATED'].includes(listing.status) && (
                  <button
                    className="rounded border border-slate-300 px-3 py-1 text-sm"
                    onClick={() => {
                      if (window.confirm('Withdraw this listing from recipient discovery?')) {
                        runAction(
                          () => withdrawFoodListing(listing.id),
                          'Listing withdrawn.',
                        )
                      }
                    }}
                    type="button"
                  >
                    Withdraw
                  </button>
                )}
              </div>
            </div>
            <p className="mt-3 text-sm text-slate-700">{listing.ingredients}</p>
            <p className="mt-1 text-xs text-slate-500">{listing.pickupAddress}</p>
            {['ACTIVE', 'PARTIALLY_ALLOCATED'].includes(listing.status) && (
              <div className="mt-3">
                <button
                  className="text-sm font-semibold text-emerald-800 underline"
                  onClick={() => loadMatches(listing.id)}
                  type="button"
                >
                  Find matching recipients
                </button>
                {matches[listing.id] && (
                  <ul className="mt-2 space-y-2 text-sm text-slate-700">
                    {matches[listing.id].length === 0 && (
                      <li>No verified, available recipients currently match.</li>
                    )}
                    {matches[listing.id].map((candidate) => (
                      <li className="rounded border border-slate-200 p-3" key={candidate.requirementId}>
                        {candidate.animalCategory} / {candidate.foodRequirement}
                        {' · '}capacity {candidate.capacityRemaining} {candidate.capacityUnit}
                        {' · '}{candidate.distanceKm.toFixed(1)} km
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            )}
          </article>
        ))}
      </section>
      <section className="mt-9 space-y-3">
        <h2 className="text-xl font-semibold text-slate-900">Incoming recipient requests</h2>
        {requests.length === 0 && <p className="text-sm text-slate-600">No recipient requests yet.</p>}
        {requests.map((item) => (
          <article className="rounded border border-slate-200 bg-white p-4 text-sm" key={item.id}>
            <p>
              {item.requestedQuantity} {item.quantityUnit} · {item.status}
              <span className="ml-2 text-xs text-slate-500">
                Recipient {item.recipientId} · listing {item.listingId}
              </span>
            </p>
            {item.status === 'REQUESTED' && (
              <div className="mt-3 flex flex-wrap items-end gap-2">
                <button
                  className="rounded bg-emerald-700 px-3 py-1.5 font-semibold text-white"
                  onClick={() => {
                    if (window.confirm('Accept this request and reserve the requested quantity?')) {
                      runAction(
                        () => acceptFoodRequest(item.id),
                        'Request accepted and quantity reserved.',
                      )
                    }
                  }}
                  type="button"
                >
                  Accept and reserve
                </button>
                <label className="min-w-52 flex-1 text-xs text-slate-600">
                  Rejection reason
                  <input
                    className="mt-1 block w-full rounded border border-slate-300 px-2 py-1.5 text-sm"
                    maxLength={500}
                    onChange={(event) => setRejectionReasons((current) => ({
                      ...current,
                      [item.id]: event.target.value,
                    }))}
                    value={rejectionReasons[item.id] ?? ''}
                  />
                </label>
                <button
                  className="rounded border border-slate-300 px-3 py-1.5 font-semibold text-slate-700"
                  disabled={!rejectionReasons[item.id]?.trim()}
                  onClick={() => runAction(
                    () => rejectFoodRequest(item.id, rejectionReasons[item.id].trim()),
                    'Request rejected.',
                  )}
                  type="button"
                >
                  Reject
                </button>
              </div>
            )}
            {item.allocationStatus && (
              <p className="mt-2 text-xs text-slate-600">
                Allocation {item.allocationStatus}
                {item.quantityReserved && ` · ${item.quantityReserved} ${item.quantityUnit} reserved`}
                {item.deliveryAssignmentStatus && ` · Delivery ${item.deliveryAssignmentStatus}`}
              </p>
            )}
            {item.deliveryAssignmentStatus === 'ASSIGNED' && (
              <div className="mt-3">
                <button
                  className="rounded border border-emerald-700 px-3 py-1.5 text-xs font-semibold text-emerald-800"
                  onClick={() => generatePickupCode(item.deliveryAssignmentId)}
                  type="button"
                >
                  Generate pickup verification code
                </button>
                {pickupCodes[item.deliveryAssignmentId] && (
                  <p className="mt-2 text-sm font-semibold text-slate-900" role="status">
                    Share once with the assigned partner: {pickupCodes[item.deliveryAssignmentId]}
                  </p>
                )}
              </div>
            )}
          </article>
        ))}
      </section>
    </main>
  )
}

function Field({ label, value, onChange, type = 'text', step, min, required = false }) {
  return (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <input
        className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
        min={min}
        onChange={(event) => onChange(event.target.value)}
        required={required}
        step={step}
        type={type}
        value={value}
      />
    </label>
  )
}

function TextArea({ label, value, onChange, required = false }) {
  return (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <textarea
        className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
        onChange={(event) => onChange(event.target.value)}
        required={required}
        rows={3}
        value={value}
      />
    </label>
  )
}
