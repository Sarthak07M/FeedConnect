import { useState } from 'react'
import { Link, Navigate, Outlet, Route, Routes, useNavigate } from 'react-router-dom'
import { AuthProvider } from './auth/AuthProvider'
import { useAuth } from './auth/useAuth'
import ProviderListingsPage from './food/ProviderListingsPage'
import RecipientManagementPage from './recipients/RecipientManagementPage'
import AdminVerificationPage from './profiles/AdminVerificationPage'
import AdminDashboardPage from './admin/AdminDashboardPage'
import ProfilePage from './profiles/ProfilePage'
import DeliveryWorkspacePage from './delivery/DeliveryWorkspacePage'
import AdminDeliveryAssignmentsPage from './delivery/AdminDeliveryAssignmentsPage'
import NotificationCenter from './notifications/NotificationCenter'

const roles = [
  { value: 'FOOD_PROVIDER', label: 'Food provider' },
  { value: 'ANIMAL_NGO', label: 'Animal NGO' },
  { value: 'INDIVIDUAL_FEEDER', label: 'Individual feeder' },
  { value: 'DELIVERY_PARTNER', label: 'Delivery partner' },
]

const rolePages = [
  { path: 'provider', label: 'Provider workspace', roles: ['FOOD_PROVIDER'] },
  {
    path: 'recipient',
    label: 'Recipient workspace',
    roles: ['ANIMAL_NGO', 'INDIVIDUAL_FEEDER'],
  },
  { path: 'delivery', label: 'Delivery workspace', roles: ['DELIVERY_PARTNER'] },
  { path: 'admin', label: 'Admin dashboard', roles: ['ADMIN'] },
  { path: 'admin/profiles', label: 'Profile verification', roles: ['ADMIN'] },
  { path: 'admin/deliveries', label: 'Delivery oversight', roles: ['ADMIN'] },
]

function AuthPage({ registering }) {
  const { session, sessionError, login, register } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [role, setRole] = useState('INDIVIDUAL_FEEDER')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  if (session) {
    return <Navigate to="/app" replace />
  }

  async function submit(event) {
    event.preventDefault()
    setError('')
    setBusy(true)
    try {
      if (registering) {
        await register(email, password, role)
      } else {
        await login(email, password)
      }
      navigate('/app', { replace: true })
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-md flex-col justify-center px-6 py-12">
      <Link className="mb-8 text-sm font-semibold text-emerald-800" to="/">
        FeedConnect
      </Link>
      <h1 className="text-3xl font-bold tracking-tight text-slate-950">
        {registering ? 'Create your account' : 'Sign in'}
      </h1>
      <p className="mt-2 text-sm text-slate-600">
        {registering
          ? 'Choose the role that best describes how you will use FeedConnect.'
          : 'Sign in to continue to your FeedConnect workspace.'}
      </p>
      <form className="mt-8 space-y-5" onSubmit={submit}>
        <label className="block text-sm font-medium text-slate-700">
          Email
          <input
            autoComplete="email"
            className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
            maxLength={254}
            onChange={(event) => setEmail(event.target.value)}
            required
            type="email"
            value={email}
          />
        </label>
        <label className="block text-sm font-medium text-slate-700">
          Password
          <input
            autoComplete={registering ? 'new-password' : 'current-password'}
            className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
            maxLength={72}
            minLength={registering ? 12 : undefined}
            onChange={(event) => setPassword(event.target.value)}
            required
            type="password"
            value={password}
          />
          {registering && (
            <span className="mt-1 block text-xs font-normal text-slate-500">
              Use at least 12 characters.
            </span>
          )}
        </label>
        {registering && (
          <label className="block text-sm font-medium text-slate-700">
            Account role
            <select
              className="mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2"
              onChange={(event) => setRole(event.target.value)}
              value={role}
            >
              {roles.map((item) => (
                <option key={item.value} value={item.value}>
                  {item.label}
                </option>
              ))}
            </select>
          </label>
        )}
        {(error || sessionError) && (
          <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">
            {error || sessionError}
          </p>
        )}
        <button
          className="w-full rounded-md bg-emerald-700 px-4 py-2.5 font-semibold text-white hover:bg-emerald-800 disabled:opacity-60"
          disabled={busy}
          type="submit"
        >
          {busy ? 'Please wait...' : registering ? 'Create account' : 'Sign in'}
        </button>
      </form>
      <p className="mt-6 text-sm text-slate-600">
        {registering ? 'Already registered?' : 'New to FeedConnect?'}{' '}
        <Link
          className="font-semibold text-emerald-800 underline"
          to={registering ? '/login' : '/register'}
        >
          {registering ? 'Sign in' : 'Create an account'}
        </Link>
      </p>
    </main>
  )
}

function ProtectedRoute() {
  const { session } = useAuth()
  return session ? <Outlet /> : <Navigate to="/login" replace />
}

function RoleRoute({ allowedRoles }) {
  const { session } = useAuth()
  return allowedRoles.includes(session?.user.role)
    ? <Outlet />
    : <Navigate to="/app" replace />
}

function Dashboard() {
  const { session, logout } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const links = rolePages.filter((page) => page.roles.includes(session.user.role))

  async function signOut() {
    setError('')
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch (requestError) {
      setError(requestError.message)
    }
  }

  return (
    <main className="mx-auto min-h-screen max-w-5xl px-4 py-8 sm:px-6 sm:py-12">
      <header className="flex items-start justify-between gap-4">
        <div>
          <p className="text-sm font-semibold uppercase tracking-widest text-emerald-700">
            FeedConnect
          </p>
          <h1 className="mt-2 text-3xl font-bold tracking-tight text-slate-950">
            Welcome
          </h1>
        </div>
        <button
          className="rounded-md border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700"
          onClick={signOut}
          type="button"
        >
          Sign out
        </button>
      </header>
      <section className="mt-8 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="font-semibold text-slate-900">Your account</h2>
        <dl className="mt-3 grid gap-2 text-sm sm:grid-cols-2">
          <div>
            <dt className="text-slate-500">Email</dt>
            <dd className="font-medium text-slate-900">{session.user.email}</dd>
          </div>
          <div>
            <dt className="text-slate-500">Role</dt>
            <dd className="font-medium text-slate-900">{session.user.role}</dd>
          </div>
        </dl>
      </section>
      <section className="mt-5 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="font-semibold text-slate-900">Account profile</h2>
        <p className="mt-1 text-sm text-slate-600">Keep your contact and location details current.</p>
        <Link className="mt-3 inline-block font-semibold text-emerald-800 underline" to="/app/profile">
          View or edit profile
        </Link>
      </section>
      {error && (
        <p className="mt-4 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">
          {error}
        </p>
      )}
      <nav aria-label="Role navigation" className="mt-8 grid gap-3 sm:grid-cols-2">
        {links.map((page) => (
          <Link
            className="rounded-xl border border-emerald-200 bg-emerald-50 px-5 py-4 font-semibold text-emerald-950 transition hover:bg-emerald-100"
            key={page.path}
            to={`/app/${page.path}`}
          >
            {page.label}
          </Link>
        ))}
      </nav>
      <NotificationCenter />
    </main>
  )
}

function WorkspacePlaceholder({ title }) {
  return (
    <main className="mx-auto min-h-screen max-w-3xl px-6 py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <h1 className="mt-6 text-3xl font-bold text-slate-950">{title}</h1>
      <p className="mt-2 text-slate-600">This workspace will be implemented in a later phase.</p>
    </main>
  )
}

function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<AuthPage registering={false} />} />
      <Route path="/register" element={<AuthPage registering />} />
      <Route element={<ProtectedRoute />}>
        <Route path="/app" element={<Dashboard />} />
        <Route path="/app/profile" element={<ProfilePage />} />
        {rolePages.map((page) => (
          <Route element={<RoleRoute allowedRoles={page.roles} />} key={page.path}>
            <Route
              path={`/app/${page.path}`}
              element={page.path === 'admin'
                ? <AdminDashboardPage />
                : page.path === 'admin/profiles'
                  ? <AdminVerificationPage />
                : page.path === 'admin/deliveries'
                  ? <AdminDeliveryAssignmentsPage />
                : page.path === 'provider'
                  ? <ProviderListingsPage />
                  : page.path === 'recipient'
                    ? <RecipientManagementPage />
                    : page.path === 'delivery'
                      ? <DeliveryWorkspacePage />
                      : <WorkspacePlaceholder title={page.label} />}
            />
          </Route>
        ))}
      </Route>
      <Route path="*" element={<Navigate to="/app" replace />} />
    </Routes>
  )
}

function App() {
  return (
    <AuthProvider>
      <AppRoutes />
    </AuthProvider>
  )
}

export default App
