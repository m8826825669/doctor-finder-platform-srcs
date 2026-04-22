'use client'

import { useState } from 'react'
import { useParams, useRouter } from 'next/navigation'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import {
  Calendar, Clock, Video, MapPin, IndianRupee,
  XCircle, CheckCircle2, ChevronLeft, Loader2, AlertCircle
} from 'lucide-react'
import Navbar from '@/components/layout/Navbar'
import { appointmentApi, paymentApi } from '@/lib/api/services'
import { useAuthStore } from '@/lib/store/authStore'
import { format } from 'date-fns'
import { clsx } from 'clsx'
import toast from 'react-hot-toast'
import Link from 'next/link'

export default function AppointmentDetailPage() {
  const { id }  = useParams<{ id: string }>()
  const router  = useRouter()
  const { user } = useAuthStore()
  const queryClient = useQueryClient()
  const apptId  = parseInt(id)

  const [showCancelModal, setShowCancelModal] = useState(false)
  const [cancelReason,    setCancelReason   ] = useState('')

  const { data, isLoading } = useQuery({
    queryKey: ['appointment', apptId],
    queryFn:  () => appointmentApi.getById(apptId),
    enabled:  !!user,
  })
  const appt = data?.data?.data

  const { data: paymentData } = useQuery({
    queryKey: ['payment-for-appt', apptId],
    queryFn:  () => paymentApi.getByAppointment(apptId),
    enabled:  !!appt,
  })
  const payment = paymentData?.data?.data

  const cancelMutation = useMutation({
    mutationFn: () => appointmentApi.cancel(apptId, cancelReason, 'PATIENT'),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['appointment', apptId] })
      queryClient.invalidateQueries({ queryKey: ['patient-appointments'] })
      setShowCancelModal(false)
      toast.success('Appointment cancelled')
    },
    onError: (e: any) => toast.error(e?.response?.data?.message || 'Cancellation failed'),
  })

  const STATUS_CONFIG = {
    BOOKED:    { label: 'Booked',     color: 'bg-blue-50  text-blue-700  border-blue-100'   },
    CONFIRMED: { label: 'Confirmed',  color: 'bg-green-50 text-green-700 border-green-100'  },
    COMPLETED: { label: 'Completed',  color: 'bg-slate-50 text-slate-700 border-slate-200'  },
    CANCELLED: { label: 'Cancelled',  color: 'bg-red-50   text-red-700   border-red-100'    },
    NO_SHOW:   { label: 'No Show',    color: 'bg-amber-50 text-amber-700 border-amber-100'  },
  } as const

  if (isLoading) return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <div className="max-w-2xl mx-auto px-4 py-10 space-y-4">
        {[1,2,3].map(i => <div key={i} className="skeleton h-28 rounded-2xl" />)}
      </div>
    </div>
  )

  if (!appt) return (
    <div className="min-h-screen bg-slate-50 flex items-center justify-center">
      <div className="text-center">
        <AlertCircle size={40} className="text-slate-300 mx-auto mb-3" />
        <p className="text-slate-600">Appointment not found</p>
        <Link href="/dashboard/patient" className="btn-primary mt-4 inline-flex text-sm">Back to Dashboard</Link>
      </div>
    </div>
  )

  const cfg = STATUS_CONFIG[appt.status as keyof typeof STATUS_CONFIG] || STATUS_CONFIG.BOOKED
  const canCancel = ['BOOKED', 'CONFIRMED'].includes(appt.status)

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <div className="max-w-2xl mx-auto px-4 py-8">

        <Link href="/dashboard/patient" className="inline-flex items-center gap-1 text-sm text-slate-500 hover:text-slate-700 mb-6">
          <ChevronLeft size={14} /> Back to Dashboard
        </Link>

        <h1 className="text-2xl font-bold text-slate-900 mb-6">Appointment #{appt.id}</h1>

        {/* Status banner */}
        <div className={clsx('border rounded-2xl px-5 py-4 mb-6 flex items-center gap-3', cfg.color)}>
          {appt.status === 'CONFIRMED' && <CheckCircle2 size={20} />}
          {appt.status === 'CANCELLED' && <XCircle      size={20} />}
          {appt.status === 'BOOKED'    && <Clock        size={20} />}
          <div>
            <p className="font-semibold">{cfg.label}</p>
            {appt.status === 'CONFIRMED' && <p className="text-xs mt-0.5 opacity-75">Payment confirmed — you're all set!</p>}
            {appt.status === 'BOOKED'    && <p className="text-xs mt-0.5 opacity-75">Awaiting payment confirmation</p>}
            {appt.status === 'CANCELLED' && appt.cancellationReason && (
              <p className="text-xs mt-0.5 opacity-75">Reason: {appt.cancellationReason}</p>
            )}
          </div>
        </div>

        {/* Details card */}
        <div className="card p-6 mb-4">
          <h2 className="font-semibold text-slate-900 mb-4">Appointment Details</h2>
          <dl className="space-y-3">
            {[
              { label: 'Doctor',  value: `Doctor #${appt.doctorId}` },
              {
                label: 'Date & Time',
                value: `${format(new Date(appt.appointmentDate), 'EEEE, dd MMMM yyyy')} at ${appt.startTime.slice(0,5)} – ${appt.endTime.slice(0,5)}`
              },
              {
                label: 'Type',
                value: appt.consultationType === 'ONLINE'
                  ? '🎥 Online Video Consultation'
                  : '🏥 In-Clinic Visit'
              },
            ].map(({ label, value }) => (
              <div key={label} className="flex justify-between gap-4">
                <dt className="text-sm text-slate-500 flex-shrink-0">{label}</dt>
                <dd className="text-sm font-medium text-slate-800 text-right">{value}</dd>
              </div>
            ))}
            {appt.patientNotes && (
              <div>
                <dt className="text-sm text-slate-500 mb-1">Symptoms / Notes</dt>
                <dd className="text-sm text-slate-700 bg-slate-50 rounded-lg p-3">{appt.patientNotes}</dd>
              </div>
            )}
            {appt.doctorNotes && (
              <div>
                <dt className="text-sm text-slate-500 mb-1">Doctor's Notes</dt>
                <dd className="text-sm text-slate-700 bg-blue-50 rounded-lg p-3">{appt.doctorNotes}</dd>
              </div>
            )}
          </dl>
        </div>

        {/* Payment card */}
        {payment && (
          <div className="card p-6 mb-4">
            <h2 className="font-semibold text-slate-900 mb-4">Payment</h2>
            <div className="space-y-2">
              {[
                { label: 'Amount',         value: `₹${payment.amount}` },
                { label: 'Status',         value: payment.status },
                { label: 'Method',         value: payment.paymentMethod || '—' },
                { label: 'Transaction ID', value: payment.razorpayPaymentId || '—' },
              ].map(({ label, value }) => (
                <div key={label} className="flex justify-between text-sm">
                  <span className="text-slate-500">{label}</span>
                  <span className="font-medium text-slate-800">{value}</span>
                </div>
              ))}
              {payment.refundAmount && (
                <div className="mt-3 pt-3 border-t border-slate-100">
                  <div className="flex justify-between text-sm text-emerald-600">
                    <span>Refund Amount</span>
                    <span className="font-semibold">₹{payment.refundAmount}</span>
                  </div>
                </div>
              )}
            </div>
          </div>
        )}

        {/* Actions */}
        {canCancel && (
          <button
            onClick={() => setShowCancelModal(true)}
            className="w-full border-2 border-red-100 text-red-600 hover:bg-red-50 rounded-xl py-3 text-sm font-semibold transition-colors flex items-center justify-center gap-2"
          >
            <XCircle size={16} /> Cancel Appointment
          </button>
        )}

        {appt.status === 'COMPLETED' && !payment?.razorpayPaymentId?.startsWith('rev') && (
          <Link href={`/doctors/${appt.doctorId}#reviews`} className="btn-outline w-full justify-center mt-3">
            ⭐ Leave a Review
          </Link>
        )}
      </div>

      {/* Cancel modal */}
      {showCancelModal && (
        <div className="fixed inset-0 bg-black/40 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl shadow-float p-6 max-w-sm w-full animate-fade-up">
            <div className="w-12 h-12 bg-red-50 rounded-full flex items-center justify-center mx-auto mb-4">
              <XCircle size={24} className="text-red-500" />
            </div>
            <h3 className="text-lg font-bold text-slate-900 text-center mb-1">Cancel Appointment?</h3>
            <p className="text-sm text-slate-500 text-center mb-5">
              This action cannot be undone. A refund may be initiated based on the cancellation policy.
            </p>
            <textarea
              value={cancelReason}
              onChange={e => setCancelReason(e.target.value)}
              placeholder="Reason for cancellation (optional)"
              rows={3}
              className="input resize-none mb-4 text-sm"
            />
            <div className="flex gap-3">
              <button onClick={() => setShowCancelModal(false)} className="btn-outline flex-1 text-sm">
                Keep Appointment
              </button>
              <button
                onClick={() => cancelMutation.mutate()}
                disabled={cancelMutation.isPending}
                className="flex-1 bg-red-600 text-white rounded-xl py-2.5 text-sm font-semibold hover:bg-red-700 transition-colors disabled:opacity-50 flex items-center justify-center gap-2"
              >
                {cancelMutation.isPending ? <Loader2 size={14} className="animate-spin" /> : null}
                Yes, Cancel
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
