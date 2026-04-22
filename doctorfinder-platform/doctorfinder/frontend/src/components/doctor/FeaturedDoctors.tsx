'use client'

import Link from 'next/link'
import Image from 'next/image'
import { MapPin, Star, Clock, Video, IndianRupee, CheckCircle2 } from 'lucide-react'
import type { DoctorSummary } from '@/lib/types'
import { clsx } from 'clsx'

// ─── DoctorCard ────────────────────────────────────────────────────────────

interface DoctorCardProps {
  doctor: DoctorSummary
  compact?: boolean
}

export function DoctorCard({ doctor, compact = false }: DoctorCardProps) {
  return (
    <Link href={`/doctors/${doctor.id}`}
      className="card flex flex-col hover:shadow-float transition-all duration-200 group overflow-hidden">

      {/* Top section */}
      <div className={clsx('flex gap-4 p-5', compact && 'p-4')}>
        {/* Avatar */}
        <div className="relative flex-shrink-0">
          <div className={clsx(
            'rounded-2xl overflow-hidden bg-primary-50',
            compact ? 'w-14 h-14' : 'w-20 h-20'
          )}>
            {doctor.profilePictureUrl ? (
              <Image
                src={doctor.profilePictureUrl}
                alt={doctor.name}
                width={compact ? 56 : 80}
                height={compact ? 56 : 80}
                className="object-cover w-full h-full"
              />
            ) : (
              <div className={clsx(
                'w-full h-full flex items-center justify-center font-bold text-primary-600',
                compact ? 'text-lg' : 'text-2xl'
              )}>
                {doctor.name.charAt(0)}
              </div>
            )}
          </div>
          {/* Online indicator */}
          {doctor.availableOnline && (
            <div className="absolute -bottom-1 -right-1 w-4 h-4 bg-emerald-400 rounded-full border-2 border-white" title="Available online" />
          )}
        </div>

        {/* Info */}
        <div className="flex-1 min-w-0">
          <div className="flex items-start justify-between gap-2">
            <div className="min-w-0">
              <h3 className={clsx(
                'font-semibold text-slate-900 group-hover:text-primary-600 transition-colors truncate',
                compact ? 'text-sm' : 'text-base'
              )}>
                Dr. {doctor.name}
              </h3>
              <p className="text-sm text-primary-600 font-medium mt-0.5">{doctor.specialization}</p>
              <p className="text-xs text-slate-500 mt-0.5">{doctor.experienceYears} yrs experience</p>
            </div>
            {/* Rating badge */}
            <div className="flex items-center gap-1 bg-amber-50 border border-amber-100 rounded-lg px-2 py-1 flex-shrink-0">
              <Star size={12} className="text-amber-400 fill-amber-400" />
              <span className="text-xs font-semibold text-amber-700">{doctor.rating.toFixed(1)}</span>
              <span className="text-xs text-amber-500">({doctor.totalReviews})</span>
            </div>
          </div>

          {/* Location */}
          {doctor.cities?.length > 0 && (
            <div className="flex items-center gap-1 mt-2 text-xs text-slate-500">
              <MapPin size={12} />
              <span>{doctor.cities.slice(0, 2).join(', ')}</span>
            </div>
          )}
        </div>
      </div>

      {/* Bottom section */}
      <div className="border-t border-slate-50 px-5 py-3 flex items-center justify-between">
        <div>
          <div className="flex items-center gap-1 text-sm font-semibold text-slate-800">
            <IndianRupee size={13} className="text-slate-400" />
            {doctor.consultationFee}
            <span className="text-xs font-normal text-slate-400 ml-0.5">/ visit</span>
          </div>
          {doctor.onlineFee && (
            <div className="flex items-center gap-1 text-xs text-slate-500 mt-0.5">
              <Video size={11} />
              ₹{doctor.onlineFee} online
            </div>
          )}
        </div>

        <div className="flex gap-2">
          {doctor.availableToday && (
            <span className="badge badge-success flex items-center gap-1">
              <Clock size={10} /> Today
            </span>
          )}
          {doctor.availableOnline && (
            <span className="badge badge-info flex items-center gap-1">
              <Video size={10} /> Online
            </span>
          )}
        </div>
      </div>
    </Link>
  )
}

// ─── DoctorCardSkeleton ────────────────────────────────────────────────────

export function DoctorCardSkeleton() {
  return (
    <div className="card overflow-hidden">
      <div className="flex gap-4 p-5">
        <div className="skeleton w-20 h-20 rounded-2xl flex-shrink-0" />
        <div className="flex-1 space-y-2">
          <div className="skeleton h-4 w-3/4 rounded" />
          <div className="skeleton h-3 w-1/2 rounded" />
          <div className="skeleton h-3 w-1/3 rounded" />
        </div>
      </div>
      <div className="border-t border-slate-50 px-5 py-3 flex justify-between">
        <div className="skeleton h-4 w-20 rounded" />
        <div className="skeleton h-5 w-16 rounded-full" />
      </div>
    </div>
  )
}

// ─── FeaturedDoctors ───────────────────────────────────────────────────────

import { useQuery } from '@tanstack/react-query'
import { searchApi } from '@/lib/api/services'

export default function FeaturedDoctors() {
  const { data, isLoading } = useQuery({
    queryKey: ['featured-doctors'],
    queryFn: () => searchApi.searchDoctors({ sortBy: 'rating', size: 8 }),
  })

  const doctors = data?.data?.results ?? []

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
      {isLoading
        ? Array.from({ length: 8 }).map((_, i) => <DoctorCardSkeleton key={i} />)
        : doctors.map(doctor => <DoctorCard key={doctor.id} doctor={doctor} />)
      }
    </div>
  )
}
