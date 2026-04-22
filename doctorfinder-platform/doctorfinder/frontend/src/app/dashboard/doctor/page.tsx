'use client'

import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import {
  Calendar, Users, Star, Clock, CheckCircle2,
  Settings, TrendingUp, Video, MapPin, ChevronRight
} from 'lucide-react'
import Navbar from '@/components/layout/Navbar'
import { appointmentApi, doctorApi } from '@/lib/api/services'
import { useAuthStore } from '@/lib/store/authStore'
import { format } from 'date-fns'
import type { Appointment } from '@/lib/types'
import { clsx } from 'clsx'
import toast from 'react-hot-toast'
import Link from 'next/link'

export default function DoctorDashboard() {
  const { user } = useAuthStore()
  const queryClient = useQueryClient()
  const [activeTab, setActiveTab] = useState<'today' | 'upcoming' | 'all'>('today')

  // Get doctor profile
  const { data: doctorData } = useQuery({
    queryKey: ['my-doctor-profile'],
    queryFn:  () => doctorApi.getMyProfile(),
    enabled:  !!user,
  })
  const doctor = doctorData?.data?.data

  // Get appointments
  const { data: apptData, isLoading } = useQuery({
    queryKey: ['doctor-appointments', doctor?.id],
    queryFn:  () => appointmentApi.getDoctorAppointments(doctor!.id, 0, 50),
    enabled:  !!doctor?.id,
  })
  const appointments = apptData?.data?.data?.content ?? []

  const today = format(new Date(), 'yyyy-MM-dd')
  const todayAppts    = appointments.filter(a => a.appointmentDate === today && a.status !== 'CANCELLED')
  const upcomingAppts = appointments.filter(a => a.appointmentDate > today  && ['BOOKED','CONFIRMED'].includes(a.status))
  const allAppts      = activeTab === 'today' ? todayAppts : activeTab === 'upcoming' ? upcomingAppts : appointments

  // Complete appointment mutation
  const completeMutation = useMutation({
    mutationFn: ({ id, notes }: { id: number; notes: string }) =>
      appointmentApi.complete(id, notes),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['doctor-appointments'] })
      toast.success('Appointment marked as completed')
    },
  })

  const stats = [
    { label: "Today's Appointments", value: todayAppts.length,    icon: Calendar,   color: 'text-blue-600 bg-blue-50' },
    { label: 'Total Patients',        value: appointments.length,  icon: Users,      color: 'text-violet-600 bg-violet-50' },
    { label: 'Avg. Rating',           value: doctor ? `${doctor.rating.toFixed(1)} ★` : '—', icon: Star, color: 'text-amber-600 bg-amber-50' },
    { label: 'Completed',             value: appointments.filter(a => a.status === 'COMPLETED').length, icon: CheckCircle2, color: 'text-emerald-600 bg-emerald-50' },
  ]

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-8">

        {/* Header */}
        <div className="flex items-center justify-between mb-8">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">
              Dr. {user?.name} 👋
            </h1>
            {doctor && (
              <p className="text-slate-500 text-sm mt-0.5">
                {doctor.specialization} · {doctor.status === 'ACTIVE' ? (
                  <span className="text-emerald-600 font-medium">● Active</span>
                ) : (
                  <span className="text-amber-600 font-medium">● {doctor.status}</span>
                )}
              </p>
            )}
          </div>
          <div className="flex gap-2">
            <Link href="/doctors/me/schedule" className="btn-outline text-sm gap-1">
              <Clock size={14} /> Set Schedule
            </Link>
            <Link href="/doctors/me/edit" className="btn-primary text-sm gap-1">
              <Settings size={14} /> Edit Profile
            </Link>
          </div>
        </div>

        {/* Stats */}
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-8">
          {stats.map(({ label, value, icon: Icon, color }) => (
            <div key={label} className="card p-5">
              <div className={`w-10 h-10 rounded-xl flex items-center justify-center mb-3 ${color}`}>
                <Icon size={20} />
              </div>
              <p className="text-2xl font-bold text-slate-900">{value}</p>
              <p className="text-xs text-slate-500 mt-0.5">{label}</p>
            </div>
          ))}
        </div>

        {/* Tabs + Appointments */}
        <div className="card overflow-hidden">
          <div className="flex border-b border-slate-100">
            {(['today', 'upcoming', 'all'] as const).map(tab => (
              <button
                key={tab}
                onClick={() => setActiveTab(tab)}
                className={clsx(
                  'px-5 py-3.5 text-sm font-medium capitalize transition-colors border-b-2 -mb-px',
                  activeTab === tab
                    ? 'border-primary-600 text-primary-600'
                    : 'border-transparent text-slate-500 hover:text-slate-700'
                )}
              >
                {tab === 'today' && `Today (${todayAppts.length})`}
                {tab === 'upcoming' && `Upcoming (${upcomingAppts.length})`}
                {tab === 'all' && `All (${appointments.length})`}
              </button>
            ))}
          </div>

          {isLoading ? (
            <div className="p-6 space-y-3">
              {[1,2,3].map(i => <div key={i} className="skeleton h-16 rounded-xl" />)}
            </div>
          ) : allAppts.length === 0 ? (
            <div className="py-16 text-center text-slate-500">
              <Calendar size={28} className="mx-auto mb-3 text-slate-300" />
              <p className="font-medium">No appointments {activeTab === 'today' ? 'today' : 'found'}</p>
              <p className="text-sm text-slate-400 mt-0.5">Set your schedule so patients can book your slots</p>
            </div>
          ) : (
            <div className="divide-y divide-slate-50">
              {allAppts.map(appt => (
                <DoctorAppointmentRow
                  key={appt.id}
                  appt={appt}
                  onComplete={(notes) => completeMutation.mutate({ id: appt.id, notes })}
                  completing={completeMutation.isPending}
                />
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  )
}

function DoctorAppointmentRow({
  appt,
  onComplete,
  completing,
}: {
  appt: Appointment
  onComplete: (notes: string) => void
  completing: boolean
}) {
  const [showNotes, setShowNotes] = useState(false)
  const [notes, setNotes] = useState('')

  const statusBadge: Record<string, string> = {
    BOOKED:    'badge-info',
    CONFIRMED: 'badge-success',
    COMPLETED: 'badge-default',
    CANCELLED: 'badge-error',
  }

  return (
    <div className="px-5 py-4 hover:bg-slate-50 transition-colors">
      <div className="flex items-center gap-4">
        {/* Time */}
        <div className="text-center min-w-[56px]">
          <p className="text-sm font-bold text-slate-800">{appt.startTime.slice(0,5)}</p>
          <p className="text-xs text-slate-400">{appt.endTime.slice(0,5)}</p>
        </div>

        {/* Patient + details */}
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2 flex-wrap">
            <p className="font-medium text-slate-800 text-sm">Patient #{appt.patientId}</p>
            <span className={`badge ${statusBadge[appt.status] || 'badge-default'}`}>{appt.status}</span>
            <span className="flex items-center gap-1 text-xs text-slate-400">
              {appt.consultationType === 'ONLINE'
                ? <><Video size={11} /> Online</>
                : <><MapPin size={11} /> Clinic</>
              }
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            {format(new Date(appt.appointmentDate), 'EEE, dd MMM yyyy')}
            {appt.patientNotes && (
              <span className="ml-2 italic">"{appt.patientNotes.slice(0, 50)}..."</span>
            )}
          </p>
        </div>

        {/* Actions */}
        {appt.status === 'CONFIRMED' && (
          <div className="flex gap-2">
            {!showNotes ? (
              <button
                onClick={() => setShowNotes(true)}
                className="btn-primary text-xs px-3 py-1.5 gap-1"
              >
                <CheckCircle2 size={12} /> Complete
              </button>
            ) : (
              <div className="flex gap-2 items-center">
                <input
                  value={notes}
                  onChange={e => setNotes(e.target.value)}
                  placeholder="Doctor notes (optional)"
                  className="input text-xs h-8 w-48"
                />
                <button
                  onClick={() => { onComplete(notes); setShowNotes(false) }}
                  disabled={completing}
                  className="btn-primary text-xs px-3 py-1.5"
                >
                  Save
                </button>
                <button onClick={() => setShowNotes(false)} className="btn-ghost text-xs px-2 py-1.5">
                  Cancel
                </button>
              </div>
            )}
          </div>
        )}
        <ChevronRight size={14} className="text-slate-300 flex-shrink-0" />
      </div>
    </div>
  )
}
