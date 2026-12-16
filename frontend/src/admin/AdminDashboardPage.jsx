import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'

const pageSize = 10
const tabs = [
  { value: 'listings', label: 'Food listings' },
  { value: 'allocations', label: 'Allocations' },
  { value: 'deliveries', label: 'Deliveries' },
  { value: 'audit', label: 'Audit events' },
]

const statusOptions = {
  listings: ['DRAFT', 'ACTIVE', 'PARTIALLY_ALLOCATED', 'ALLOCATED', 'EXPIRED', 'WITHDRAWN'],
  allocations: ['RESERVED', 'CANCELLED', 'EXPIRED', 'DELIVERED'],
  deliveries: ['OPEN', 'ASSIGNED', 'REJECTED', 'PICKED_UP', 'DELIVERED', 'FAILED', 'CANCELLED'],
}

function MetricCard({ label, value }) {
  return (
    <article className="rounded-lg border border-slate-200 bg-white p-4">
      <h2 className="text-sm font-medium text-slate-600">{label}</h2>
      <p className="mt-2 text-2xl font-bold text-slate-950">{value}</p>
    </article>
  )
}

function Pagination({ data, onPageChange }) {
  if (!data) return null
  const pageCount = Math.max(1, data.totalPages)
  return (
    <nav aria-label="Results pagination" className="mt-4 flex items-center justify-between gap-3">
      <p className="text-sm text-slate-600">
        Page {data.page + 1} of {pageCount} · {data.totalElements} results
      </p>
      <div className="flex gap-2">
        <button
          className="rounded border border-slate-300 px-3 py-1.5 text-sm disabled:opacity-50"
          disabled={data.page <= 0}
          onClick={() => onPageChange(data.page - 1)}
          type="button"
        >
          Previous
        </button>
        <button
          className="rounded border border-slate-300 px-3 py-1.5 text-sm disabled:opacity-50"
          disabled={data.last || data.totalPages === 0}
          onClick={() => onPageChange(data.page + 1)}
          type="button"
        >
          Next
        </button>
      </div>
    </nav>
  )
}

function FilterForm({ tab, onApply }) {
  const [search, setSearch] = useState('')
  const [status, setStatus] = useState('')
  const [aggregateType, setAggregateType] = useState('')
  const [action, setAction] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')

  function submit(event) {
    event.preventDefault()
    onApply({
      search: search.trim(),
      status,
      aggregateType: aggregateType.trim(),
      action: action.trim(),
      from: from ? new Date(from).toISOString() : '',
      to: to ? new Date(to).toISOString() : '',
    })
  }

  return (
    <form className="mt-4 grid gap-3 rounded-lg bg-slate-50 p-4 sm:grid-cols-2 lg:grid-cols-4" onSubmit={submit}>
      {tab !== 'audit' ? (
        <>
          <label className="text-sm font-medium text-slate-700">
            Search title or ID
            <input
              className="mt-1 block w-full rounded border border-slate-300 px-3 py-2"
              maxLength={100}
              onChange={(event) => setSearch(event.target.value)}
              value={search}
            />
          </label>
          <label className="text-sm font-medium text-slate-700">
            Status
            <select
              className="mt-1 block w-full rounded border border-slate-300 bg-white px-3 py-2"
              onChange={(event) => setStatus(event.target.value)}
              value={status}
            >
              <option value="">All statuses</option>
              {statusOptions[tab].map((option) => <option key={option}>{option}</option>)}
            </select>
          </label>
        </>
      ) : (
        <>
          <label className="text-sm font-medium text-slate-700">
            Aggregate type
            <input
              className="mt-1 block w-full rounded border border-slate-300 px-3 py-2"
              maxLength={32}
              onChange={(event) => setAggregateType(event.target.value)}
              value={aggregateType}
            />
          </label>
          <label className="text-sm font-medium text-slate-700">
            Action
            <input
              className="mt-1 block w-full rounded border border-slate-300 px-3 py-2"
              maxLength={32}
              onChange={(event) => setAction(event.target.value)}
              value={action}
            />
          </label>
          <label className="text-sm font-medium text-slate-700">
            From (inclusive)
            <input
              className="mt-1 block w-full rounded border border-slate-300 px-3 py-2"
              onChange={(event) => setFrom(event.target.value)}
              type="datetime-local"
              value={from}
            />
          </label>
          <label className="text-sm font-medium text-slate-700">
            To (exclusive)
            <input
              className="mt-1 block w-full rounded border border-slate-300 px-3 py-2"
              onChange={(event) => setTo(event.target.value)}
              type="datetime-local"
              value={to}
            />
          </label>
        </>
      )}
      <button
        className="justify-self-start rounded bg-emerald-700 px-4 py-2 text-sm font-semibold text-white sm:col-span-2 lg:col-span-4"
        type="submit"
      >
        Apply filters
      </button>
    </form>
  )
}

function Results({ tab, data }) {
  if (!data?.content.length) {
    return <p className="mt-4 text-sm text-slate-600">No results match these filters.</p>
  }
  return (
    <div className="mt-4 space-y-3">
      {data.content.map((item) => (
        <article className="overflow-x-auto rounded-lg border border-slate-200 bg-white p-4" key={item.id}>
          {tab === 'listings' && (
            <>
              <p className="font-semibold">{item.title} · {item.status}</p>
              <p className="mt-1 text-sm text-slate-600">
                {item.quantityRemaining} / {item.quantityTotal} {item.quantityUnit} remaining
                {' · '}eligibility {item.eligibilityStatus}
              </p>
              <p className="mt-1 break-all text-xs text-slate-500">
                Listing {item.id} · Provider {item.providerId} · Pickup by {new Date(item.pickupDeadline).toLocaleString()}
              </p>
            </>
          )}
          {tab === 'allocations' && (
            <>
              <p className="font-semibold">{item.listingTitle} · {item.status}</p>
              <p className="mt-1 text-sm text-slate-600">
                {item.quantityReserved} {item.quantityUnit} reserved
              </p>
              <p className="mt-1 break-all text-xs text-slate-500">
                Allocation {item.id} · Listing {item.listingId} · Recipient {item.recipientId}
              </p>
            </>
          )}
          {tab === 'deliveries' && (
            <>
              <p className="font-semibold">{item.status} · {item.quantityReserved} {item.quantityUnit}</p>
              <p className="mt-1 break-all text-xs text-slate-500">
                Assignment {item.id} · Listing {item.listingId} · Recipient {item.recipientId}
                {item.partnerId ? ` · Partner ${item.partnerId}` : ''}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Pickup deadline {new Date(item.pickupDeadline).toLocaleString()}
              </p>
            </>
          )}
          {tab === 'audit' && (
            <>
              <p className="font-semibold">{item.aggregateType} · {item.action}</p>
              <p className="mt-1 text-sm text-slate-600">
                {item.previousStatus || '—'} → {item.newStatus || '—'} · {new Date(item.occurredAt).toLocaleString()}
              </p>
              <p className="mt-1 break-all text-xs text-slate-500">
                Event {item.id} · Aggregate {item.aggregateId} · Actor {item.actorUserId || 'System'}
              </p>
            </>
          )}
        </article>
      ))}
    </div>
  )
}

export default function AdminDashboardPage() {
  const {
    getAdminDashboardSummary,
    getAdminFoodListings,
    getAdminAllocations,
    getAdminDeliveryAssignments,
    getAdminAuditEvents,
  } = useAuth()
  const [summary, setSummary] = useState(null)
  const [summaryError, setSummaryError] = useState('')
  const [tab, setTab] = useState('listings')
  const [filters, setFilters] = useState({})
  const [page, setPage] = useState(0)
  const [results, setResults] = useState(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let active = true
    getAdminDashboardSummary()
      .then((result) => {
        if (active) setSummary(result)
      })
      .catch((requestError) => {
        if (active) setSummaryError(requestError.message)
      })
    return () => {
      active = false
    }
  }, [getAdminDashboardSummary])

  useEffect(() => {
    let active = true
    const request = tab === 'listings'
      ? getAdminFoodListings(page, pageSize, filters)
      : tab === 'allocations'
        ? getAdminAllocations(page, pageSize, filters)
        : tab === 'deliveries'
          ? getAdminDeliveryAssignments(page, pageSize, filters)
          : getAdminAuditEvents(page, pageSize, filters)
    request
      .then((result) => {
        if (active) setResults(result)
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
  }, [
    filters,
    getAdminAllocations,
    getAdminAuditEvents,
    getAdminDeliveryAssignments,
    getAdminFoodListings,
    page,
    tab,
  ])

  function selectTab(value) {
    setTab(value)
    setFilters({})
    setPage(0)
    setError('')
    setLoading(true)
  }

  return (
    <main className="mx-auto min-h-screen max-w-6xl px-4 py-8 sm:px-6 sm:py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <header className="mt-5 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold text-slate-950">Admin dashboard</h1>
          <p className="mt-2 text-slate-600">Monitor platform activity and persisted workflow outcomes.</p>
        </div>
        <nav aria-label="Admin tools" className="flex flex-wrap gap-3 text-sm font-semibold">
          <Link className="text-emerald-800 underline" to="/app/admin/profiles">Profile verification</Link>
          <Link className="text-emerald-800 underline" to="/app/admin/deliveries">Delivery oversight</Link>
        </nav>
      </header>

      {summaryError && <p className="mt-4 text-sm text-red-800" role="alert">{summaryError}</p>}
      {!summary && !summaryError && <p className="mt-5 text-sm text-slate-600" role="status">Loading dashboard metrics...</p>}
      {summary && (
        <>
          <section aria-label="Platform statistics" className="mt-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <MetricCard label="Active users" value={summary.activeUsers} />
            <MetricCard label="Profiles awaiting review" value={summary.pendingProfiles} />
            <MetricCard label="Active listings" value={summary.activeListings} />
            <MetricCard label="Expired listings" value={summary.expiredListings} />
            <MetricCard label="Reserved allocations" value={summary.reservedAllocations} />
            <MetricCard label="Open deliveries" value={summary.openDeliveries} />
            <MetricCard label="In-progress deliveries" value={summary.inProgressDeliveries} />
          </section>
          <section className="mt-6 overflow-x-auto rounded-lg border border-slate-200 bg-white p-4">
            <h2 className="text-lg font-semibold">Quantity impact by unit</h2>
            <p className="mt-1 text-sm text-slate-600">
              Donated counts accepted allocations not cancelled or expired. Expired includes unallocated
              remainder and reservations that expired; units are never combined.
            </p>
            <table className="mt-4 min-w-full text-left text-sm">
              <thead className="border-b border-slate-200 text-slate-600">
                <tr>
                  <th className="px-3 py-2">Unit</th>
                  <th className="px-3 py-2">Donated</th>
                  <th className="px-3 py-2">Delivered</th>
                  <th className="px-3 py-2">Utilized</th>
                  <th className="px-3 py-2">Expired</th>
                </tr>
              </thead>
              <tbody>
                {summary.quantities.map((item) => (
                  <tr className="border-b border-slate-100 last:border-0" key={item.unit}>
                    <td className="px-3 py-2 font-medium">{item.unit}</td>
                    <td className="px-3 py-2">{item.donated}</td>
                    <td className="px-3 py-2">{item.delivered}</td>
                    <td className="px-3 py-2">{item.utilized}</td>
                    <td className="px-3 py-2">{item.expired}</td>
                  </tr>
                ))}
                {summary.quantities.length === 0 && (
                  <tr><td className="px-3 py-3 text-slate-600" colSpan="5">No quantity outcomes recorded.</td></tr>
                )}
              </tbody>
            </table>
          </section>
        </>
      )}

      <section className="mt-8">
        <div aria-label="Admin monitoring sections" className="flex flex-wrap gap-2" role="tablist">
          {tabs.map((item) => (
            <button
              aria-selected={tab === item.value}
              className={`rounded-md px-3 py-2 text-sm font-semibold ${tab === item.value ? 'bg-emerald-700 text-white' : 'border border-slate-300 text-slate-700'}`}
              key={item.value}
              onClick={() => selectTab(item.value)}
              role="tab"
              type="button"
            >
              {item.label}
            </button>
          ))}
        </div>
        <div className="mt-4 rounded-lg border border-slate-200 bg-white p-4 sm:p-5">
          <h2 className="text-xl font-semibold text-slate-950">
            {tabs.find((item) => item.value === tab)?.label}
          </h2>
          <FilterForm
            key={tab}
            onApply={(nextFilters) => {
              setFilters(nextFilters)
              setPage(0)
              setError('')
              setLoading(true)
            }}
            tab={tab}
          />
          {error && <p className="mt-4 text-sm text-red-800" role="alert">{error}</p>}
          {loading && <p className="mt-4 text-sm text-slate-600" role="status">Loading results...</p>}
          {!loading && !error && <Results data={results} tab={tab} />}
          {!loading && !error && (
            <Pagination
              data={results}
              onPageChange={(nextPage) => {
                setPage(nextPage)
                setError('')
                setLoading(true)
              }}
            />
          )}
        </div>
      </section>
    </main>
  )
}
