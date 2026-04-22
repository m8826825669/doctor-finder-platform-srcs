'use client'

import Link from 'next/link'
import { useRouter, useSearchParams } from 'next/navigation'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Stethoscope, Mail, Lock, User, Phone, Loader2 } from 'lucide-react'
import { useState } from 'react'
import { useAuthStore } from '@/lib/store/authStore'
import toast from 'react-hot-toast'
import { clsx } from 'clsx'

const registerSchema = z.object({
  name:     z.string().min(2, 'Name must be at least 2 characters'),
  email:    z.string().email('Invalid email'),
  phone:    z.string().regex(/^[6-9]\d{9}$/, 'Invalid Indian phone number'),
  password: z.string().min(8, 'Min 8 characters')
    .regex(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])/, 'Must include uppercase, lowercase, digit and special character'),
  role:     z.enum(['PATIENT', 'DOCTOR']),
})
type RegisterForm = z.infer<typeof registerSchema>

export default function RegisterPage() {
  const { register: registerUser, isLoading } = useAuthStore()
  const router       = useRouter()
  const searchParams = useSearchParams()
  const defaultRole  = (searchParams.get('role') || 'PATIENT') as 'PATIENT' | 'DOCTOR'

  const [role, setRole] = useState<'PATIENT' | 'DOCTOR'>(defaultRole)

  const { register, handleSubmit, formState: { errors }, setValue } = useForm<RegisterForm>({
    resolver: zodResolver(registerSchema),
    defaultValues: { role },
  })

  const onSubmit = async (data: RegisterForm) => {
    try {
      await registerUser({ ...data, role })
      toast.success('Account created! Welcome to DoctorFinder.')
      router.push(role === 'DOCTOR' ? '/dashboard/doctor' : '/dashboard/patient')
    } catch (err: any) {
      toast.error(err?.response?.data?.message || 'Registration failed')
    }
  }

  const handleRoleChange = (r: 'PATIENT' | 'DOCTOR') => {
    setRole(r)
    setValue('role', r)
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-primary-950 to-primary-700 flex items-center justify-center p-4">
      <div className="w-full max-w-md">

        <div className="text-center mb-8">
          <Link href="/" className="inline-flex items-center gap-2 text-white font-bold text-2xl">
            <div className="w-10 h-10 bg-white/20 backdrop-blur-sm rounded-xl flex items-center justify-center">
              <Stethoscope size={22} className="text-white" />
            </div>
            DoctorFinder
          </Link>
          <p className="text-primary-200 text-sm mt-2">Create your free account</p>
        </div>

        <div className="bg-white rounded-2xl shadow-float p-8">

          {/* Role selector */}
          <div className="flex gap-2 p-1 bg-slate-100 rounded-xl mb-6">
            {(['PATIENT', 'DOCTOR'] as const).map(r => (
              <button
                key={r}
                type="button"
                onClick={() => handleRoleChange(r)}
                className={clsx(
                  'flex-1 py-2 rounded-lg text-sm font-semibold transition-all',
                  role === r
                    ? 'bg-white text-primary-700 shadow-sm'
                    : 'text-slate-500 hover:text-slate-700'
                )}
              >
                {r === 'PATIENT' ? '🧑 I am a Patient' : '👨‍⚕️ I am a Doctor'}
              </button>
            ))}
          </div>

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
            <div>
              <label className="label">Full Name</label>
              <div className="relative">
                <User size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
                <input {...register('name')} placeholder="Your full name" className="input pl-10" />
              </div>
              {errors.name && <p className="text-xs text-red-500 mt-1">{errors.name.message}</p>}
            </div>

            <div>
              <label className="label">Email address</label>
              <div className="relative">
                <Mail size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
                <input {...register('email')} type="email" placeholder="you@example.com" className="input pl-10" />
              </div>
              {errors.email && <p className="text-xs text-red-500 mt-1">{errors.email.message}</p>}
            </div>

            <div>
              <label className="label">Phone Number</label>
              <div className="relative">
                <Phone size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
                <input {...register('phone')} type="tel" placeholder="10-digit mobile number" className="input pl-10" />
              </div>
              {errors.phone && <p className="text-xs text-red-500 mt-1">{errors.phone.message}</p>}
            </div>

            <div>
              <label className="label">Password</label>
              <div className="relative">
                <Lock size={15} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
                <input {...register('password')} type="password" placeholder="Min 8 chars with uppercase, digit &amp; symbol" className="input pl-10" />
              </div>
              {errors.password && <p className="text-xs text-red-500 mt-1">{errors.password.message}</p>}
            </div>

            {role === 'DOCTOR' && (
              <p className="text-xs bg-blue-50 border border-blue-100 text-blue-700 rounded-lg p-3">
                After registration, your profile will need to be verified by our team before you can start accepting appointments.
              </p>
            )}

            <button type="submit" disabled={isLoading} className="btn-primary w-full justify-center py-3 mt-2">
              {isLoading
                ? <><Loader2 size={16} className="animate-spin" /> Creating account...</>
                : `Create ${role === 'DOCTOR' ? 'Doctor' : 'Patient'} Account`
              }
            </button>
          </form>

          <p className="text-center text-sm text-slate-600 mt-6">
            Already have an account?{' '}
            <Link href="/auth/login" className="text-primary-600 font-medium hover:underline">Sign in</Link>
          </p>
        </div>
      </div>
    </div>
  )
}
