'use client'

import Link from 'next/link'
import { useQuery } from '@tanstack/react-query'
import { searchApi } from '@/lib/api/services'

const SPEC_ICONS: Record<string, string> = {
  'General Physician': '🩺', 'Cardiologist': '❤️', 'Dermatologist': '✨',
  'Orthopedist': '🦴', 'Neurologist': '🧠', 'Gynecologist': '👩',
  'Pediatrician': '👶', 'Psychiatrist': '🧘', 'Dentist': '🦷',
  'Ophthalmologist': '👁️', 'ENT Specialist': '👂', 'Gastroenterologist': '🫁',
  'Urologist': '💊', 'Endocrinologist': '⚗️', 'Oncologist': '🔬',
}

const SPEC_COLORS = [
  'bg-blue-50 hover:bg-blue-100 border-blue-100',
  'bg-red-50 hover:bg-red-100 border-red-100',
  'bg-violet-50 hover:bg-violet-100 border-violet-100',
  'bg-emerald-50 hover:bg-emerald-100 border-emerald-100',
  'bg-amber-50 hover:bg-amber-100 border-amber-100',
  'bg-pink-50 hover:bg-pink-100 border-pink-100',
  'bg-cyan-50 hover:bg-cyan-100 border-cyan-100',
  'bg-orange-50 hover:bg-orange-100 border-orange-100',
]

export default function SpecializationGrid() {
  const { data, isLoading } = useQuery({
    queryKey: ['specializations'],
    queryFn:  () => searchApi.getSpecializations(),
    staleTime: 60 * 60 * 1000, // 1hr cache
  })

  const specs = (data?.data as unknown as string[]) ?? Object.keys(SPEC_ICONS)

  if (isLoading) {
    return (
      <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-8 gap-3">
        {Array.from({ length: 16 }).map((_, i) => (
          <div key={i} className="skeleton h-20 rounded-2xl" />
        ))}
      </div>
    )
  }

  return (
    <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-8 gap-3">
      {specs.slice(0, 16).map((spec, i) => (
        <Link
          key={spec}
          href={`/search?specialization=${encodeURIComponent(spec)}`}
          className={`border rounded-2xl p-4 text-center transition-all duration-150 group ${SPEC_COLORS[i % SPEC_COLORS.length]}`}
        >
          <div className="text-2xl mb-2 leading-none">
            {SPEC_ICONS[spec] || '🩺'}
          </div>
          <p className="text-xs font-medium text-slate-700 group-hover:text-slate-900 leading-tight">
            {spec}
          </p>
        </Link>
      ))}
    </div>
  )
}
