'use client'

import { useState } from 'react'
import { useSearchParams, useParams, useRouter } from 'next/navigation'
import { useQuery, useMutation } from '@tanstack/react-query'
import { IndianRupee, Shield, Clock, CheckCircle2, Loader2 } from 'lucide-react'
import Navbar from '@/components/layout/Navbar'
import { doctorApi, appointmentApi, paymentApi } from '@/lib/api/services'
import { useAuthStore } from '@/lib/store/authStore'
import toast from 'react-hot-toast'

declare global {
  interface Window { Razorpay: any }
}

export default function BookingPage() {
  const params       = useParams<{ id: string }>()
  const searchParams = useSearchParams()
  const router       = useRouter()
  const { user }     = useAuthStore()

  const doctorId   = parseInt(params.id)
  const slotId     = parseInt(searchParams.get('slotId')!)
  const date       = searchParams.get('date')!
  const consultType = (searchParams.get('type') || 'OFFLINE') as 'ONLINE' | 'OFFLINE'

  const [patientNotes, setPatientNotes] = useState('')
  const [step, setStep] = useState<'confirm' | 'paying' | 'done'>('confirm')

  const { data: doctorData } = useQuery({
    queryKey: ['doctor', doctorId],
    queryFn:  () => doctorApi.getById(doctorId),
  })
  const doctor = doctorData?.data?.data
  const fee    = consultType === 'ONLINE' ? doctor?.onlineFee : doctor?.consultationFee

  // Step 1: Book appointment
  const bookMutation = useMutation({
    mutationFn: () => appointmentApi.book({
      doctorId,
      timeSlotId:       slotId,
      date,
      startTime:        searchParams.get('startTime') || '00:00',
      endTime:          searchParams.get('endTime')   || '00:15',
      consultationType: consultType,
      patientNotes,
    }),
    onSuccess: async (res) => {
      const appointment = res.data.data
      setStep('paying')
      await initiatePayment(appointment.id)
    },
    onError: (err: any) => {
      toast.error(err?.response?.data?.message || 'Booking failed. Please try again.')
    },
  })

  // Step 2: Create Razorpay order + open checkout
  const initiatePayment = async (appointmentId: number) => {
    if (!fee || !doctor) return

    try {
      const orderRes = await paymentApi.createOrder({
        appointmentId,
        amount:   fee,
        currency: 'INR',
        doctorId,
      })
      const { orderId, amount } = orderRes.data.data

      // Load Razorpay script if not loaded
      if (!window.Razorpay) {
        await loadRazorpayScript()
      }

      const rzp = new window.Razorpay({
        key:         process.env.NEXT_PUBLIC_RAZORPAY_KEY,
        amount:      amount * 100,
        currency:    'INR',
        order_id:    orderId,
        name:        'DoctorFinder',
        description: `Appointment with Dr. ${doctor.name}`,
        prefill: {
          name:  user?.name,
          email: user?.email,
        },
        theme: { color: '#1486ed' },
        handler: async (response: any) => {
          await verifyPayment(response, appointmentId)
        },
        modal: {
          ondismiss: () => {
            toast.error('Payment cancelled')
            setStep('confirm')
          },
        },
      })
      rzp.open()
    } catch (err: any) {
      toast.error('Payment setup failed. Please try again.')
      setStep('confirm')
    }
  }

  // Step 3: Verify payment
  const verifyPayment = async (razorpayResponse: any, appointmentId: number) => {
    try {
      const verifyRes = await paymentApi.verify({
        razorpayOrderId:   razorpayResponse.razorpay_order_id,
        razorpayPaymentId: razorpayResponse.razorpay_payment_id,
        razorpaySignature: razorpayResponse.razorpay_signature,
      })
      if (verifyRes.data.data.success) {
        setStep('done')
        toast.success('Appointment booked and payment confirmed!')
        setTimeout(() => router.push(`/appointments/${appointmentId}`), 2000)
      } else {
        toast.error('Payment verification failed. Contact support.')
        setStep('confirm')
      }
    } catch {
      toast.error('Verification error. Please contact support.')
    }
  }

  const loadRazorpayScript = () =>
    new Promise<void>((resolve) => {
      const script  = document.createElement('script')
      script.src    = 'https://checkout.razorpay.com/v1/checkout.js'
      script.onload = () => resolve()
      document.body.appendChild(script)
    })

  // ─── Success State ────────────────────────────────────────────────────────

  if (step === 'done') {
    return (
      <div className="min-h-screen bg-slate-50 flex flex-col">
        <Navbar />
        <div className="flex-1 flex items-center justify-center p-4">
          <div className="text-center max-w-sm animate-fade-up">
            <div className="w-20 h-20 bg-emerald-50 rounded-full flex items-center justify-center mx-auto mb-6">
              <CheckCircle2 size={40} className="text-emerald-500" />
            </div>
            <h1 className="text-2xl font-bold text-slate-900 mb-2">Booking Confirmed!</h1>
            <p className="text-slate-600 mb-6">
              Your appointment with Dr. {doctor?.name} on {date} has been confirmed.
              A confirmation email and SMS has been sent.
            </p>
            <p className="text-sm text-slate-400">Redirecting to your appointment...</p>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />
      <div className="max-w-2xl mx-auto px-4 py-10">
        <h1 className="text-2xl font-bold text-slate-900 mb-8">Confirm Appointment</h1>

        {/* Appointment summary */}
        <div className="card p-6 mb-6">
          <h2 className="font-semibold text-slate-800 mb-4">Appointment Details</h2>
          <div className="space-y-3 text-sm">
            {[
              { label: 'Doctor',  value: doctor ? `Dr. ${doctor.name}` : '—' },
              { label: 'Specialty', value: doctor?.specialization || '—' },
              { label: 'Date',    value: date },
              { label: 'Type',    value: consultType === 'ONLINE' ? '🎥 Online Consultation' : '🏥 Clinic Visit' },
              { label: 'Fee',     value: fee ? `₹${fee}` : '—' },
            ].map(({ label, value }) => (
              <div key={label} className="flex justify-between">
                <span className="text-slate-500">{label}</span>
                <span className="font-medium text-slate-800">{value}</span>
              </div>
            ))}
          </div>
        </div>

        {/* Patient notes */}
        <div className="card p-6 mb-6">
          <label className="label">Symptoms / Reason for visit <span className="text-slate-400 font-normal">(optional)</span></label>
          <textarea
            value={patientNotes}
            onChange={e => setPatientNotes(e.target.value)}
            rows={3}
            placeholder="Describe your symptoms or reason for this appointment..."
            className="input resize-none"
          />
        </div>

        {/* Trust indicators */}
        <div className="flex gap-4 mb-8 text-xs text-slate-500">
          {[
            { icon: Shield, text: 'Secure payment via Razorpay' },
            { icon: Clock,  text: 'Free cancellation up to 2 hrs before' },
          ].map(({ icon: Icon, text }) => (
            <div key={text} className="flex items-center gap-1.5">
              <Icon size={12} className="text-slate-400" />
              {text}
            </div>
          ))}
        </div>

        {/* CTA */}
        <button
          onClick={() => bookMutation.mutate()}
          disabled={bookMutation.isPending || step === 'paying'}
          className="btn-primary w-full justify-center text-base py-3"
        >
          {(bookMutation.isPending || step === 'paying') ? (
            <><Loader2 size={18} className="animate-spin" /> Processing...</>
          ) : (
            <><IndianRupee size={16} /> Pay ₹{fee} & Confirm Booking</>
          )}
        </button>
      </div>
    </div>
  )
}
