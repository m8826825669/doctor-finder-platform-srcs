'use client'

import { useQuery } from '@tanstack/react-query'
import Link from 'next/link'
import {
  Calendar, Clock, CheckCircle2, XCircle,
  Search, ChevronRight, Video, MapPin, IndianRupee,
} from 'lucide-react'
import Navbar from '@/components/layout/Navbar'
import { appointmentApi } from '@/lib/api/services'
import { useAuthStore } from '@/lib/store/authStore'
import { format } from 'date-fns'
import type { Appointment } from '@/lib/types'
import { clsx } from 'clsx'

const STATUS_CONFIG: Record<string, { label: string; className: string; icon: any }> = {
  BOOKED:     { label: 'Booked',     className: 'badge-info',    icon: Clock        },
  CONFIRMED:  { label: 'Confirmed',  className: 'badge-success', icon: CheckCircle2 },
  COMPLETED:  { label: 'Completed',  className: 'badge-default', icon: CheckCircle2 },
  CANCELLED:  { label: 'Cancelled',  className: 'badge-error',   icon: XCircle      },
  NO_SHOW:    { label: 'No Show',    className: 'badge-warning',icon: XCircle      },
}

function AppointmentCard({ appt }: { appt: Appointment }) {
  const cfg = STATUS_CONFIG[appt.status] || STATUS_CONFIG.BOOKED
  const StatusIcon = cfg.icon
  return (
    <Link href={`/appointments/${appt.id}`} className="card p-4 hover:shadow-float transition-shadow block">
      <div className="flex items-start justify-between gap-3">
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2 mb-1">
            <span className={`badge ${cfg.className} flex items-center gap-1`}>
              <StatusIcon size={10} /> {cfg.label}
            </span>
            <span className="text-xs text-slate-400">#{appt.id}</span>
          </div>
          <p className="font-semibold text-slate-800">Doctor #{appt.doctorId}</p>
          <div className="flex items-center gap-3 mt-1.5 text-xs text-slate-500">
            <span className="flex items-center gap-1">
              <Calendar size={11} />
              {format(new Date(appt.appointmentDate), 'dd MMM yyyy')}
            </span>
            <span className="flex items-center gap-1">
              <Clock size={11} />
              {appt.startTime.slice(0,5)}
            </span>
            <span className="flex items-center gap-1">
              {appt.consultationType === 'ONLINE'
                ? <><Video size={11} /> Online</>
                : <><MapPin size={11} /> Clinic</>
              }
            </span>
          </div>
        </div>
        <ChevronRight size={16} className="text-slate-300 flex-shrink-0 mt-1" />
      </div>
    </Link>
  )
}

export default function PatientDashboard() {
  const { user } = useAuthStore()

  const { data, isLoading } = useQuery({
    queryKey: ['patient-appointments', user?.userId],
    queryFn:  () => appointmentApi.getPatientAppointments(user!.userId, 0, 20),
    enabled:  !!user,
  })

  const appointments  = data?.data?.data?.content ?? []
  const upcoming      = appointments.filter(a => ['BOOKED','CONFIRMED'].includes(a.status))
  const past          = appointments.filter(a => ['COMPLETED','CANCELLED','NO_SHOW'].includes(a.status))

  const stats = [
    { label: 'Total',     value: appointments.length,           icon: Calendar,     color: 'bg-blue-50 text-blue-600' },
    { label: 'Upcoming',  value: upcoming.length,               icon: Clock,        color: 'bg-emerald-50 text-emerald-600' },
    { label: 'Completed', value: past.filter(a=>a.status==='COMPLETED').length, icon: CheckCircle2, color: 'bg-violet-50 text-violet-600' },
    { label: 'Cancelled', value: past.filter(a=>a.status==='CANCELLED').length, icon: XCircle,     color: 'bg-red-50 text-red-600' },
  ]

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-8">

        {/* Header */}
        <div className="flex items-center justify-between mb-8">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">
              Welcome back, {user?.name?.split(' ')[0]} 👋
            </h1>
            <p className="text-slate-500 text-sm mt-0.5">Manage your appointments and health records</p>
          </div>
          <Link href="/search" className="btn-primary gap-2">
            <Search size={15} /> Book Appointment
          </Link>
        </div>

        {/* Stats */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 mb-8">
          {stats.map(({ label, value, icon: Icon, color }) => (
            <div key={label} className="card p-4">
              <div className={`w-9 h-9 rounded-xl flex items-center justify-center mb-3 ${color}`}>
                <Icon size={18} />
              </div>
              <p className="text-2xl font-bold text-slate-900">{value}</p>
              <p className="text-xs text-slate-500 mt-0.5">{label}</p>
            </div>
          ))}
        </div>

        {/* Upcoming appointments */}
        <div className="mb-8">
          <h2 className="font-semibold text-slate-900 mb-4">Upcoming Appointments</h2>
          {isLoading ? (
            <div className="space-y-3">
              {[1,2].map(i => <div key={i} className="skeleton h-24 rounded-2xl" />)}
            </div>
          ) : upcoming.length === 0 ? (
            <div className="card p-8 text-center text-slate-500">
              <Calendar size={28} className="mx-auto mb-3 text-slate-300" />
              <p className="font-medium text-slate-700 mb-1">No upcoming appointments</p>
              <p className="text-sm mb-4">Book your next consultation now</p>
              <Link href="/search" className="btn-primary inline-flex gap-2 text-sm">
                <Search size={14} /> Find a Doctor
              </Link>
            </div>
          ) : (
            <div className="space-y-3">
              {upcoming.map(appt => <AppointmentCard key={appt.id} appt={appt} />)}
            </div>
          )}
        </div>

        {/* Past appointments */}
        {past.length > 0 && (
          <div>
            <h2 className="font-semibold text-slate-900 mb-4">Past Appointments</h2>
            <div className="space-y-3">
              {past.slice(0, 5).map(appt => <AppointmentCard key={appt.id} appt={appt} />)}
            </div>
            {past.length > 5 && (
              <Link href="/appointments" className="btn-ghost text-sm mt-3 mx-auto block w-fit">
                View all {past.length} past appointments →
              </Link>
            )}
          </div>
        )}
      </div>
    </div>
  )
}
