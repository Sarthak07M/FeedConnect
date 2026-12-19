import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { LocationMap } from '../maps/LocationMap'

const blankRequirement = {
  animalCategory: '',
  foodRequirement: '',
  capacity: '',
  capacityUnit: '',
  available: true,
  availabilityNotes: '',
}

export default function RecipientManagementPage() {
  const {
    getRecipientRequirements,
    saveRecipientRequirements,
    discoverFoodListings,
    createFoodRequest,
    getMyFoodRequests,
    cancelFoodRequest,
    issueDeliveryOtp,
    reportDeliveryUtilization,
  } = useAuth()
  const [requirements, setRequirements] = useState([])
  const [listings, setListings] = useState([])
  const [requests, setRequests] = useState([])
  const [quantities, setQuantities] = useState({})
  const [selectedRequirements, setSelectedRequirements] = useState({})
  const [deliveryCodes, setDeliveryCodes] = useState({})
  const [utilizationForms, setUtilizationForms] = useState({})
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const mapPoints = useMemo(
    () => listings.map((listing) => ({
      id: listing.id,
      label: listing.title,
      latitude: listing.pickupLatitude,
      longitude: listing.pickupLongitude,
    })),
    [listings],
  )

  const reload = useCallback(async () => {
    const [savedRequirements, discovery, requestPage] = await Promise.all([
      getRecipientRequirements(),
      discoverFoodListings(),
      getMyFoodRequests(),
    ])
    setRequirements(savedRequirements.map((item) => ({
      ...item,
      capacity: String(item.capacity),
      availabilityNotes: item.availabilityNotes ?? '',
    })))
    setListings(discovery.content)
    setRequests(requestPage.content)
  }, [discoverFoodListings, getMyFoodRequests, getRecipientRequirements])

  useEffect(() => {
    let active = true
    Promise.all([getRecipientRequirements(), discoverFoodListings(), getMyFoodRequests()])
      .then(([savedRequirements, discovery, requestPage]) => {
        if (!active) return
        setRequirements(savedRequirements.map((item) => ({
          ...item,
          capacity: String(item.capacity),
          availabilityNotes: item.availabilityNotes ?? '',
        })))
        setListings(discovery.content)
        setRequests(requestPage.content)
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
  }, [discoverFoodListings, getMyFoodRequests, getRecipientRequirements])

  function updateRequirement(index, field, value) {
    setRequirements((current) => current.map((item, itemIndex) =>
      itemIndex === index ? { ...item, [field]: value } : item))
  }

  function addRequirement() {
    setRequirements((current) => [...current, { ...blankRequirement }])
  }

  function removeRequirement(index) {
    setRequirements((current) => current.filter((_, itemIndex) => itemIndex !== index))
  }

  async function saveRequirements(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    setNotice('')
    try {
      const payload = requirements.map((item) => ({
        animalCategory: item.animalCategory,
        foodRequirement: item.foodRequirement,
        capacity: Number(item.capacity),
        capacityUnit: item.capacityUnit,
        available: item.available,
        availabilityNotes: item.availabilityNotes || null,
      }))
      const saved = await saveRecipientRequirements(payload)
      setRequirements(saved.map((item) => ({
        ...item,
        capacity: String(item.capacity),
        availabilityNotes: item.availabilityNotes ?? '',
      })))
      setNotice('Recipient requirements saved.')
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  async function requestFood(listing, requirementId) {
    setError('')
    setNotice('')
    try {
      const quantity = Number(quantities[listing.id] ?? 1)
      await createFoodRequest(listing.id, { requirementId, quantity })
      setNotice('Request submitted. Stock is not reserved until the provider accepts it.')
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  async function cancelRequest(requestId) {
    if (!window.confirm('Cancel this food request? Any reserved quantity will be released.')) return
    setError('')
    setNotice('')
    try {
      await cancelFoodRequest(requestId)
      setNotice('Request cancelled. Any reserved quantity was released.')
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  async function generateDeliveryCode(assignmentId) {
    setError('')
    setNotice('')
    try {
      const challenge = await issueDeliveryOtp(assignmentId)
      setDeliveryCodes((current) => ({ ...current, [assignmentId]: challenge.code }))
      setNotice(`Delivery code expires at ${new Date(challenge.expiresAt).toLocaleTimeString()}.`)
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  function utilizationForm(assignmentId, quantityDelivered) {
    return utilizationForms[assignmentId] ?? {
      status: 'UTILIZED',
      quantityUtilized: String(quantityDelivered ?? ''),
      notes: '',
    }
  }

  function updateUtilization(assignmentId, field, value, quantityDelivered) {
    setUtilizationForms((current) => ({
      ...current,
      [assignmentId]: {
        ...(current[assignmentId] ?? {
          status: 'UTILIZED',
          quantityUtilized: String(quantityDelivered ?? ''),
          notes: '',
        }),
        [field]: value,
      },
    }))
  }

  async function submitUtilization(assignmentId, quantityDelivered) {
    const form = utilizationForm(assignmentId, quantityDelivered)
    setError('')
    setNotice('')
    try {
      await reportDeliveryUtilization(assignmentId, {
        status: form.status,
        quantityUtilized: Number(form.quantityUtilized),
        notes: form.notes || null,
      })
      setNotice('Utilization report saved.')
      await reload()
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  function matchingRequirements(listing) {
    return requirements.filter((requirement) =>
      requirement.available
      && requirement.capacityUnit.toLowerCase() === listing.quantityUnit.toLowerCase()
      && listing.suitability.some((tag) =>
        tag.animalCategory === requirement.animalCategory
        && tag.foodRequirement === requirement.foodRequirement))
  }

  return (
    <main className="mx-auto max-w-4xl px-6 py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <h1 className="mt-6 text-3xl font-bold text-slate-950">Recipient needs and food discovery</h1>
      <p className="mt-2 text-sm text-slate-600">
        Category and food labels use exact normalized text matching. Units must match exactly;
        the platform does not convert or interpret veterinary suitability.
      </p>
      <p className="mt-3 rounded-md border border-amber-300 bg-amber-50 p-3 text-sm text-amber-950">
        Development-only provisional eligibility is not a safety assessment. Confirm suitability
        with qualified animal-welfare professionals before acting on a listing.
      </p>

      <form className="mt-6 space-y-4" onSubmit={saveRequirements}>
        <div className="flex items-center justify-between gap-3">
          <h2 className="text-xl font-semibold text-slate-900">Requirements and capacity</h2>
          <button className="rounded border border-slate-300 px-3 py-2 text-sm" onClick={addRequirement} type="button">
            Add requirement
          </button>
        </div>
        {requirements.map((item, index) => (
          <section className="grid gap-3 rounded-lg border border-slate-200 bg-white p-4 sm:grid-cols-2" key={item.id ?? `new-${index}`}>
            <Field label="Animal category label" value={item.animalCategory} onChange={(value) => updateRequirement(index, 'animalCategory', value)} required />
            <Field label="Food requirement label" value={item.foodRequirement} onChange={(value) => updateRequirement(index, 'foodRequirement', value)} required />
            <Field label="Available capacity" type="number" step="0.001" min="0.001" value={item.capacity} onChange={(value) => updateRequirement(index, 'capacity', value)} required />
            <Field label="Capacity unit (exact match)" value={item.capacityUnit} onChange={(value) => updateRequirement(index, 'capacityUnit', value)} required />
            <Field label="Availability notes" value={item.availabilityNotes} onChange={(value) => updateRequirement(index, 'availabilityNotes', value)} />
            <label className="flex items-center gap-2 text-sm text-slate-700">
              <input
                checked={item.available}
                onChange={(event) => updateRequirement(index, 'available', event.target.checked)}
                type="checkbox"
              />
              Available for matching
            </label>
            <button className="justify-self-start text-sm text-red-700 underline sm:col-span-2" onClick={() => removeRequirement(index)} type="button">
              Remove requirement
            </button>
          </section>
        ))}
        <button
          className="rounded-md bg-emerald-700 px-4 py-2 font-semibold text-white disabled:opacity-60"
          disabled={busy}
          type="submit"
        >
          {busy ? 'Saving...' : 'Save requirements'}
        </button>
      </form>

      {error && <p className="mt-4 text-sm text-red-800" role="alert">{error}</p>}
      {notice && <p className="mt-4 text-sm text-emerald-800" role="status">{notice}</p>}

      <section className="mt-9 space-y-4">
        <h2 className="text-xl font-semibold text-slate-900">Nearby discovery</h2>
        <LocationMap
          approximate
          points={mapPoints}
          title="Nearby food listings"
        />
        {loading && <p className="text-sm text-slate-600" role="status">Loading discovery results...</p>}
        {!loading && listings.length === 0 && <p className="text-sm text-slate-600">No matching listings are currently available.</p>}
        {listings.map((listing) => {
          const matches = matchingRequirements(listing)
          return (
            <article className="rounded-lg border border-slate-200 bg-white p-5" key={listing.id}>
              <h3 className="font-semibold text-slate-900">{listing.title}</h3>
              <p className="mt-1 text-sm text-slate-600">
                {listing.quantityRemaining} {listing.quantityUnit} available · {listing.pickupCity}
                {' · '}{listing.distanceKm.toFixed(1)} km · Pickup by {new Date(listing.pickupDeadline).toLocaleString()}
              </p>
              <p className="mt-2 text-sm text-slate-700">{listing.ingredients}</p>
              <p className="mt-1 text-xs text-amber-800">{listing.eligibilityStatus} — not a safety approval</p>
              {matches.length > 0 ? (
                <div className="mt-4 flex flex-wrap items-end gap-3">
                  <label className="block text-sm text-slate-700">
                    Matching requirement
                    <select
                      className="mt-1 block rounded-md border border-slate-300 bg-white px-3 py-2"
                      onChange={(event) => setSelectedRequirements((current) => ({
                        ...current,
                        [listing.id]: event.target.value,
                      }))}
                      value={selectedRequirements[listing.id] ?? matches[0].id}
                    >
                      {matches.map((requirement) => (
                        <option key={requirement.id} value={requirement.id}>
                          {requirement.animalCategory} / {requirement.foodRequirement}
                          {' · '}capacity {requirement.capacity} {requirement.capacityUnit}
                        </option>
                      ))}
                    </select>
                  </label>
                  <Field
                    label={`Request quantity (${listing.quantityUnit})`}
                    min="0.001"
                    step="0.001"
                    type="number"
                    value={quantities[listing.id] ?? '1'}
                    onChange={(value) => setQuantities((current) => ({ ...current, [listing.id]: value }))}
                  />
                  <button
                    className="rounded-md bg-emerald-700 px-4 py-2 font-semibold text-white"
                    onClick={() => requestFood(
                      listing,
                      selectedRequirements[listing.id] ?? matches[0].id,
                    )}
                    type="button"
                  >
                    Request food
                  </button>
                </div>
              ) : (
                <p className="mt-3 text-sm text-slate-500">No available requirement matches this listing.</p>
              )}
            </article>
          )
        })}
      </section>

      <section className="mt-9 space-y-3">
        <h2 className="text-xl font-semibold text-slate-900">Your food requests</h2>
        {requests.length === 0 && <p className="text-sm text-slate-600">No requests yet.</p>}
        {requests.map((item) => (
          <article className="rounded border border-slate-200 bg-white p-4 text-sm" key={item.id}>
            <p>
              {item.requestedQuantity} {item.quantityUnit} · {item.status}
              <span className="ml-2 text-xs text-slate-500">Listing {item.listingId}</span>
            </p>
            {item.allocationStatus && (
              <p className="mt-1 text-xs text-slate-600">
                Allocation {item.allocationStatus}
                {item.quantityReserved && ` · ${item.quantityReserved} ${item.quantityUnit} reserved`}
                {item.deliveryAssignmentStatus && ` · Delivery ${item.deliveryAssignmentStatus}`}
              </p>
            )}
            {item.deliveryAssignmentStatus === 'PICKED_UP' && (
              <div className="mt-2">
                <button
                  className="rounded border border-emerald-700 px-3 py-1.5 text-xs font-semibold text-emerald-800"
                  onClick={() => generateDeliveryCode(item.deliveryAssignmentId)}
                  type="button"
                >
                  Generate delivery verification code
                </button>
                {deliveryCodes[item.deliveryAssignmentId] && (
                  <p className="mt-2 text-sm font-semibold text-slate-900" role="status">
                    Share once with the assigned partner: {deliveryCodes[item.deliveryAssignmentId]}
                  </p>
                )}
              </div>
            )}
            {item.deliveryAssignmentStatus === 'DELIVERED' && !item.utilizationStatus && (
              <div className="mt-3 grid gap-2 sm:grid-cols-3">
                <label className="text-xs text-slate-600">
                  Outcome
                  <select
                    className="mt-1 block w-full rounded border border-slate-300 bg-white px-2 py-1.5 text-sm"
                    onChange={(event) => {
                      const status = event.target.value
                      updateUtilization(
                        item.deliveryAssignmentId,
                        'status',
                        status,
                        item.quantityDelivered,
                      )
                      if (status === 'UNSUITABLE') {
                        updateUtilization(
                          item.deliveryAssignmentId,
                          'quantityUtilized',
                          '0',
                          item.quantityDelivered,
                        )
                      } else if (status === 'UTILIZED') {
                        updateUtilization(
                          item.deliveryAssignmentId,
                          'quantityUtilized',
                          String(item.quantityDelivered ?? ''),
                          item.quantityDelivered,
                        )
                      }
                    }}
                    value={utilizationForm(item.deliveryAssignmentId, item.quantityDelivered).status}
                  >
                    <option value="UTILIZED">Utilized</option>
                    <option value="PARTIALLY_UTILIZED">Partially utilized</option>
                    <option value="UNSUITABLE">Unsuitable</option>
                  </select>
                </label>
                <label className="text-xs text-slate-600">
                  Quantity utilized ({item.quantityUnit})
                  <input
                    className="mt-1 block w-full rounded border border-slate-300 px-2 py-1.5 text-sm"
                    min="0"
                    onChange={(event) => updateUtilization(
                      item.deliveryAssignmentId,
                      'quantityUtilized',
                      event.target.value,
                      item.quantityDelivered,
                    )}
                    step="0.001"
                    type="number"
                    value={utilizationForm(item.deliveryAssignmentId, item.quantityDelivered).quantityUtilized}
                  />
                </label>
                <label className="text-xs text-slate-600">
                  Notes (required if unsuitable)
                  <input
                    className="mt-1 block w-full rounded border border-slate-300 px-2 py-1.5 text-sm"
                    maxLength={500}
                    onChange={(event) => updateUtilization(
                      item.deliveryAssignmentId,
                      'notes',
                      event.target.value,
                      item.quantityDelivered,
                    )}
                    value={utilizationForm(item.deliveryAssignmentId, item.quantityDelivered).notes}
                  />
                </label>
                <button
                  className="justify-self-start rounded bg-emerald-700 px-3 py-1.5 text-sm font-semibold text-white sm:col-span-3"
                  onClick={() => submitUtilization(item.deliveryAssignmentId, item.quantityDelivered)}
                  type="button"
                >
                  Save utilization report
                </button>
              </div>
            )}
            {item.utilizationStatus && (
              <p className="mt-2 text-xs text-slate-600">
                Utilization: {item.utilizationStatus} · {item.quantityUtilized} {item.quantityUnit}
              </p>
            )}
            {['REQUESTED', 'ACCEPTED'].includes(item.status) && (
              <button
                className="mt-2 rounded border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700"
                onClick={() => cancelRequest(item.id)}
                type="button"
              >
                Cancel request
              </button>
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
