'use client'

import { useState } from 'react'
import { useParams, useRouter } from 'next/navigation'
import { useQuery } from '@tanstack/react-query'
import Image from 'next/image'
import Link from 'next/link'
import {
  Star, MapPin, Video, Clock, IndianRupee,
  GraduationCap, Languages, Phone, CheckCircle2,
  Calendar, ChevronLeft, ChevronRight,
} from 'lucide-react'
import Navbar from '@/components/layout/Navbar'
import { doctorApi } from '@/lib/api/services'
import { format, addDays } from 'date-fns'
import { clsx } from 'clsx'
import type { TimeSlot } from '@/lib/types'

export default function DoctorProfilePage() {
  const { id }   = useParams<{ id: string }>()
  const router   = useRouter()
  const doctorId = parseInt(id)

  const [selectedDate,  setSelectedDate ] = useState(new Date())
  const [selectedSlot,  setSelectedSlot ] = useState<TimeSlot | null>(null)
  const [consultType,   setConsultType  ] = useState<'ONLINE' | 'OFFLINE'>('OFFLINE')

  // Date range for slot picker — next 7 days
  const dateRange = Array.from({ length: 7 }, (_, i) => addDays(new Date(), i))

  const { data: doctorData, isLoading: loadingDoctor } = useQuery({
    queryKey: ['doctor', doctorId],
    queryFn:  () => doctorApi.getById(doctorId),
    enabled:  !!doctorId,
  })

  const { data: slotsData, isLoading: loadingSlots } = useQuery({
    queryKey: ['slots', doctorId, format(selectedDate, 'yyyy-MM-dd')],
    queryFn:  () => doctorApi.getSlots(doctorId, format(selectedDate, 'yyyy-MM-dd')),
    enabled:  !!doctorId,
  })

  const doctor = doctorData?.data?.data
  const slots  = slotsData?.data?.data ?? []

  const handleBookSlot = () => {
    if (!selectedSlot) return
    router.push(`/doctors/${doctorId}/book?slotId=${selectedSlot.id}&date=${format(selectedDate,'yyyy-MM-dd')}&type=${consultType}`)
  }

  if (loadingDoctor) return <DoctorProfileSkeleton />
  if (!doctor)       return <div>Doctor not found</div>

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <Link href="/search" className="inline-flex items-center gap-1 text-sm text-slate-500 hover:text-slate-700 mb-6">
          <ChevronLeft size={14} /> Back to search
        </Link>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">

          {/* ─── Left: Profile details ──────────────────────── */}
          <div className="lg:col-span-2 space-y-6">

            {/* Header card */}
            <div className="card p-6">
              <div className="flex gap-5">
                {/* Photo */}
                <div className="w-28 h-28 rounded-2xl bg-primary-50 overflow-hidden flex-shrink-0">
                  {doctor.profilePictureUrl ? (
                    <Image src={doctor.profilePictureUrl} alt={doctor.name}
                      width={112} height={112} className="object-cover w-full h-full" />
                  ) : (
                    <div className="w-full h-full flex items-center justify-center text-4xl font-bold text-primary-300">
                      {doctor.name.charAt(0)}
                    </div>
                  )}
                </div>

                <div className="flex-1">
                  <div className="flex items-start justify-between">
                    <div>
                      <h1 className="text-2xl font-bold text-slate-900">Dr. {doctor.name}</h1>
                      <p className="text-primary-600 font-medium mt-0.5">{doctor.specialization}</p>
                      {doctor.subSpecialization && (
                        <p className="text-sm text-slate-500">{doctor.subSpecialization}</p>
                      )}
                    </div>
                    <div className="flex flex-col items-end gap-1">
                      <div className="flex items-center gap-1 bg-amber-50 border border-amber-100 rounded-xl px-3 py-1.5">
                        <Star size={14} className="text-amber-400 fill-amber-400" />
                        <span className="font-bold text-amber-700">{doctor.rating.toFixed(1)}</span>
                      </div>
                      <span className="text-xs text-slate-400">{doctor.totalReviews} reviews</span>
                    </div>
                  </div>

                  <div className="flex flex-wrap gap-3 mt-4">
                    <div className="flex items-center gap-1.5 text-sm text-slate-600">
                      <GraduationCap size={14} className="text-slate-400" />
                      {doctor.experienceYears} years experience
                    </div>
                    {doctor.clinics?.length > 0 && (
                      <div className="flex items-center gap-1.5 text-sm text-slate-600">
                        <MapPin size={14} className="text-slate-400" />
                        {doctor.clinics[0].city}
                      </div>
                    )}
                    {doctor.languagesSpoken && (
                      <div className="flex items-center gap-1.5 text-sm text-slate-600">
                        <Languages size={14} className="text-slate-400" />
                        {doctor.languagesSpoken}
                      </div>
                    )}
                  </div>

                  {/* Verification badge */}
                  {doctor.mciNumber && (
                    <div className="flex items-center gap-1.5 mt-3 text-xs text-emerald-600 bg-emerald-50 w-fit px-2.5 py-1 rounded-full">
                      <CheckCircle2 size={12} className="fill-emerald-600 text-white" />
                      MCI Verified · {doctor.mciNumber}
                    </div>
                  )}
                </div>
              </div>
            </div>

            {/* About */}
            {doctor.bio && (
              <div className="card p-6">
                <h2 className="font-semibold text-slate-900 mb-3">About</h2>
                <p className="text-sm text-slate-600 leading-relaxed">{doctor.bio}</p>
              </div>
            )}

            {/* Education */}
            <div className="card p-6">
              <h2 className="font-semibold text-slate-900 mb-3">Qualifications</h2>
              <p className="text-sm text-slate-700">{doctor.qualification}</p>
            </div>

            {/* Clinics */}
            {doctor.clinics?.length > 0 && (
              <div className="card p-6">
                <h2 className="font-semibold text-slate-900 mb-4">Clinic Locations</h2>
                <div className="space-y-4">
                  {doctor.clinics.map(clinic => (
                    <div key={clinic.id} className="flex gap-3">
                      <div className="w-10 h-10 rounded-xl bg-slate-100 flex items-center justify-center flex-shrink-0">
                        <MapPin size={16} className="text-slate-500" />
                      </div>
                      <div>
                        <p className="font-medium text-slate-800 text-sm">{clinic.name}</p>
                        <p className="text-xs text-slate-500 mt-0.5">{clinic.address}, {clinic.city}</p>
                        {clinic.phone && (
                          <p className="text-xs text-primary-600 mt-1 flex items-center gap-1">
                            <Phone size={10} /> {clinic.phone}
                          </p>
                        )}
                        {clinic.workingHours && (
                          <p className="text-xs text-slate-400 mt-0.5">{clinic.workingHours}</p>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>

          {/* ─── Right: Booking widget ──────────────────────── */}
          <div className="space-y-4">
            <div className="card p-5 sticky top-20">
              <h2 className="font-semibold text-slate-900 mb-4">Book an Appointment</h2>

              {/* Fees */}
              <div className="grid grid-cols-2 gap-3 mb-5">
                <button
                  onClick={() => setConsultType('OFFLINE')}
                  className={clsx(
                    'rounded-xl border-2 p-3 text-left transition-all',
                    consultType === 'OFFLINE'
                      ? 'border-primary-500 bg-primary-50'
                      : 'border-slate-100 hover:border-slate-200'
                  )}
                >
                  <p className="text-xs text-slate-500 mb-0.5">Clinic Visit</p>
                  <p className="font-bold text-slate-900 flex items-center gap-0.5">
                    <IndianRupee size={13} /> {doctor.consultationFee}
                  </p>
                </button>
                {doctor.onlineFee && (
                  <button
                    onClick={() => setConsultType('ONLINE')}
                    className={clsx(
                      'rounded-xl border-2 p-3 text-left transition-all',
                      consultType === 'ONLINE'
                        ? 'border-primary-500 bg-primary-50'
                        : 'border-slate-100 hover:border-slate-200'
                    )}
                  >
                    <p className="text-xs text-slate-500 mb-0.5 flex items-center gap-1">
                      <Video size={10} /> Online
                    </p>
                    <p className="font-bold text-slate-900 flex items-center gap-0.5">
                      <IndianRupee size={13} /> {doctor.onlineFee}
                    </p>
                  </button>
                )}
              </div>

              {/* Date picker */}
              <p className="text-xs font-medium text-slate-500 uppercase tracking-wide mb-2">Select Date</p>
              <div className="flex gap-2 overflow-x-auto pb-2 mb-4 scrollbar-hide">
                {dateRange.map(date => {
                  const isSelected = format(date, 'yyyy-MM-dd') === format(selectedDate, 'yyyy-MM-dd')
                  const isToday    = format(date, 'yyyy-MM-dd') === format(new Date(), 'yyyy-MM-dd')
                  return (
                    <button
                      key={date.toISOString()}
                      onClick={() => { setSelectedDate(date); setSelectedSlot(null) }}
                      className={clsx(
                        'flex-shrink-0 flex flex-col items-center rounded-xl px-3 py-2 min-w-[52px] transition-all',
                        isSelected
                          ? 'bg-primary-600 text-white'
                          : 'bg-slate-50 text-slate-700 hover:bg-slate-100'
                      )}
                    >
                      <span className="text-xs">{format(date, 'EEE')}</span>
                      <span className="text-base font-bold">{format(date, 'd')}</span>
                      {isToday && <span className="text-xs">Today</span>}
                    </button>
                  )
                })}
              </div>

              {/* Time slots */}
              <p className="text-xs font-medium text-slate-500 uppercase tracking-wide mb-2">
                Available Slots — {format(selectedDate, 'dd MMM')}
              </p>

              {loadingSlots ? (
                <div className="grid grid-cols-3 gap-2">
                  {Array.from({ length: 9 }).map((_, i) => (
                    <div key={i} className="skeleton h-9 rounded-lg" />
                  ))}
                </div>
              ) : slots.length === 0 ? (
                <div className="text-center py-6 text-sm text-slate-500">
                  <Calendar size={20} className="mx-auto mb-2 text-slate-300" />
                  No slots available on this date
                </div>
              ) : (
                <div className="grid grid-cols-3 gap-2 max-h-48 overflow-y-auto">
                  {slots.map(slot => (
                    <button
                      key={slot.id}
                      onClick={() => setSelectedSlot(slot)}
                      disabled={slot.booked}
                      className={clsx(
                        'rounded-lg px-2 py-2 text-xs font-medium transition-all',
                        slot.booked
                          ? 'bg-slate-50 text-slate-300 cursor-not-allowed'
                          : selectedSlot?.id === slot.id
                          ? 'bg-primary-600 text-white'
                          : 'bg-slate-50 text-slate-700 hover:bg-primary-50 hover:text-primary-700'
                      )}
                    >
                      {slot.startTime.slice(0, 5)}
                    </button>
                  ))}
                </div>
              )}

              <button
                onClick={handleBookSlot}
                disabled={!selectedSlot}
                className="btn-primary w-full mt-5 justify-center disabled:opacity-50"
              >
                {selectedSlot
                  ? `Book ${format(selectedDate,'dd MMM')} at ${selectedSlot.startTime.slice(0,5)}`
                  : 'Select a time slot'
                }
              </button>

              <p className="text-xs text-center text-slate-400 mt-3">
                Free cancellation up to 2 hours before appointment
              </p>
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}

function DoctorProfileSkeleton() {
  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <div className="max-w-7xl mx-auto px-4 py-8">
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
          <div className="lg:col-span-2 space-y-4">
            <div className="card p-6 flex gap-5">
              <div className="skeleton w-28 h-28 rounded-2xl flex-shrink-0" />
              <div className="flex-1 space-y-2">
                <div className="skeleton h-6 w-1/2 rounded" />
                <div className="skeleton h-4 w-1/3 rounded" />
                <div className="skeleton h-4 w-2/3 rounded" />
              </div>
            </div>
            <div className="skeleton h-36 rounded-2xl" />
          </div>
          <div className="skeleton h-96 rounded-2xl" />
        </div>
      </div>
    </div>
  )
}
