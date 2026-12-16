import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { LocationPicker } from '../maps/LocationMap'

const blankProvider = { organizationName: '', providerType: '' }
const blankRecipient = {
  organizationName: '',
  animalCategories: '',
  foodRequirements: '',
  capacity: '',
  capacityUnit: '',
  availability: '',
}
const blankDeliveryPartner = { partnerType: '', transportMode: '', availability: '' }

function editableProfile(profile, role) {
  return {
    contactName: profile.contactName ?? '',
    phoneNumber: profile.phoneNumber ?? '',
    addressLine1: profile.addressLine1 ?? '',
    addressLine2: profile.addressLine2 ?? '',
    city: profile.city ?? '',
    region: profile.region ?? '',
    postalCode: profile.postalCode ?? '',
    countryCode: profile.countryCode ?? '',
    latitude: profile.latitude ?? '',
    longitude: profile.longitude ?? '',
    provider: role === 'FOOD_PROVIDER'
      ? { ...blankProvider, ...profile.provider }
      : undefined,
    recipient: ['ANIMAL_NGO', 'INDIVIDUAL_FEEDER'].includes(role)
      ? { ...blankRecipient, ...profile.recipient }
      : undefined,
    deliveryPartner: role === 'DELIVERY_PARTNER'
      ? { ...blankDeliveryPartner, ...profile.deliveryPartner }
      : undefined,
  }
}

function Field({ label, value, onChange, required = false, type = 'text', step }) {
  return (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <input
        className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
        onChange={(event) => onChange(event.target.value)}
        required={required}
        step={step}
        type={type}
        value={value}
      />
    </label>
  )
}

function SelectField({ label, value, options, onChange }) {
  return (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <select
        className="mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2"
        onChange={(event) => onChange(event.target.value)}
        value={value}
      >
        <option value="">Not specified</option>
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
    </label>
  )
}

function TextAreaField({ label, value, onChange }) {
  return (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <textarea
        className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
        onChange={(event) => onChange(event.target.value)}
        rows={3}
        value={value}
      />
    </label>
  )
}

export default function ProfilePage() {
  const { session, getMyProfile, saveMyProfile } = useAuth()
  const role = session.user.role
  const [profile, setProfile] = useState(null)
  const [form, setForm] = useState(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let active = true
    getMyProfile()
      .then((result) => {
        if (active) {
          setProfile(result)
          setForm(editableProfile(result, role))
        }
      })
      .catch((requestError) => {
        if (active) setError(requestError.message)
      })
    return () => {
      active = false
    }
  }, [getMyProfile, role])

  function updateField(field, value) {
    setForm((current) => ({ ...current, [field]: value }))
  }

  function updateSection(section, field, value) {
    setForm((current) => ({
      ...current,
      [section]: { ...current[section], [field]: value },
    }))
  }

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    setNotice('')
    const payload = {
      ...form,
      latitude: form.latitude === '' ? null : Number(form.latitude),
      longitude: form.longitude === '' ? null : Number(form.longitude),
    }
    if (payload.provider) payload.provider.providerType ||= null
    if (payload.recipient) {
      payload.recipient.organizationName ||= null
      payload.recipient.capacity =
        payload.recipient.capacity === '' ? null : Number(payload.recipient.capacity)
    }
    if (payload.deliveryPartner) payload.deliveryPartner.partnerType ||= null

    try {
      const saved = await saveMyProfile(payload)
      setProfile(saved)
      setForm(editableProfile(saved, role))
      setNotice('Profile saved.')
    } catch (requestError) {
      setError(requestError.message)
    } finally {
      setBusy(false)
    }
  }

  if (!form) {
    return (
      <main className="mx-auto max-w-3xl px-6 py-12">
        <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
          Back to account
        </Link>
        {error ? <p className="mt-6 text-red-800" role="alert">{error}</p> : <p className="mt-6">Loading profile...</p>}
      </main>
    )
  }

  return (
    <main className="mx-auto max-w-3xl px-6 py-12">
      <Link className="text-sm font-semibold text-emerald-800 underline" to="/app">
        Back to account
      </Link>
      <h1 className="mt-6 text-3xl font-bold text-slate-950">Your profile</h1>
      <section className="mt-5 rounded-lg border border-slate-200 bg-white p-5">
        <p><strong>Completion:</strong> {profile.profileComplete ? 'Complete' : 'Incomplete'}</p>
        <p className="mt-1"><strong>Verification:</strong> {profile.verificationStatus}</p>
        {profile.verificationNotes && (
          <p className="mt-2 text-sm text-slate-600">{profile.verificationNotes}</p>
        )}
      </section>
      <form className="mt-6 space-y-6" onSubmit={submit}>
        <section className="grid gap-4 rounded-lg border border-slate-200 bg-white p-5 sm:grid-cols-2">
          <h2 className="font-semibold sm:col-span-2">Contact and location</h2>
          <Field label="Contact name" value={form.contactName} onChange={(value) => updateField('contactName', value)} />
          <Field label="Phone number" value={form.phoneNumber} onChange={(value) => updateField('phoneNumber', value)} />
          <Field label="Address line 1" value={form.addressLine1} onChange={(value) => updateField('addressLine1', value)} />
          <Field label="Address line 2" value={form.addressLine2} onChange={(value) => updateField('addressLine2', value)} />
          <Field label="City" value={form.city} onChange={(value) => updateField('city', value)} />
          <Field label="State / region" value={form.region} onChange={(value) => updateField('region', value)} />
          <Field label="Postal code" value={form.postalCode} onChange={(value) => updateField('postalCode', value)} />
          <Field label="Country code (ISO 3166-1 alpha-2)" value={form.countryCode} onChange={(value) => updateField('countryCode', value)} />
          <LocationPicker
            latitude={form.latitude}
            longitude={form.longitude}
            onChange={(coordinates) => setForm((current) => ({ ...current, ...coordinates }))}
            label="Profile map location (optional)"
          />
        </section>

        {role === 'FOOD_PROVIDER' && (
          <section className="grid gap-4 rounded-lg border border-slate-200 bg-white p-5 sm:grid-cols-2">
            <h2 className="font-semibold sm:col-span-2">Provider details</h2>
            <Field label="Organization name" value={form.provider.organizationName} onChange={(value) => updateSection('provider', 'organizationName', value)} />
            <SelectField
              label="Provider type"
              value={form.provider.providerType}
              onChange={(value) => updateSection('provider', 'providerType', value)}
              options={[
                { value: 'HOSTEL', label: 'Hostel' },
                { value: 'PG', label: 'PG' },
                { value: 'MESS', label: 'Mess' },
                { value: 'RESTAURANT', label: 'Restaurant' },
                { value: 'CANTEEN', label: 'Canteen' },
              ]}
            />
          </section>
        )}

        {['ANIMAL_NGO', 'INDIVIDUAL_FEEDER'].includes(role) && (
          <section className="grid gap-4 rounded-lg border border-slate-200 bg-white p-5 sm:grid-cols-2">
            <h2 className="font-semibold sm:col-span-2">Recipient needs and capacity</h2>
            {role === 'ANIMAL_NGO' && (
              <Field label="Organization / shelter name" value={form.recipient.organizationName} onChange={(value) => updateSection('recipient', 'organizationName', value)} />
            )}
            <TextAreaField label="Animal categories" value={form.recipient.animalCategories} onChange={(value) => updateSection('recipient', 'animalCategories', value)} />
            <TextAreaField label="Food requirements" value={form.recipient.foodRequirements} onChange={(value) => updateSection('recipient', 'foodRequirements', value)} />
            <Field label="Capacity" type="number" step="0.001" value={form.recipient.capacity} onChange={(value) => updateSection('recipient', 'capacity', value)} />
            <Field label="Capacity unit" value={form.recipient.capacityUnit} onChange={(value) => updateSection('recipient', 'capacityUnit', value)} />
            <TextAreaField label="Availability" value={form.recipient.availability} onChange={(value) => updateSection('recipient', 'availability', value)} />
          </section>
        )}

        {role === 'DELIVERY_PARTNER' && (
          <section className="grid gap-4 rounded-lg border border-slate-200 bg-white p-5 sm:grid-cols-2">
            <h2 className="font-semibold sm:col-span-2">Delivery partner details</h2>
            <SelectField
              label="Partner type"
              value={form.deliveryPartner.partnerType}
              onChange={(value) => updateSection('deliveryPartner', 'partnerType', value)}
              options={[
                { value: 'VOLUNTEER', label: 'Volunteer' },
                { value: 'PROFESSIONAL', label: 'Professional partner' },
              ]}
            />
            <Field label="Transport mode" value={form.deliveryPartner.transportMode} onChange={(value) => updateSection('deliveryPartner', 'transportMode', value)} />
            <TextAreaField label="Availability" value={form.deliveryPartner.availability} onChange={(value) => updateSection('deliveryPartner', 'availability', value)} />
          </section>
        )}

        {error && <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error}</p>}
        {notice && <p className="rounded-md bg-emerald-50 px-3 py-2 text-sm text-emerald-800" role="status">{notice}</p>}
        <button
          className="rounded-md bg-emerald-700 px-4 py-2.5 font-semibold text-white hover:bg-emerald-800 disabled:opacity-60"
          disabled={busy}
          type="submit"
        >
          {busy ? 'Saving...' : 'Save profile'}
        </button>
      </form>
    </main>
  )
}
