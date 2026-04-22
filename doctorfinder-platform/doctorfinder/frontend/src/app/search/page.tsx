'use client'

import { useCallback, useEffect, useState } from 'react'
import { useSearchParams, useRouter } from 'next/navigation'
import { useQuery } from '@tanstack/react-query'
import { SlidersHorizontal, X, Search, ChevronDown } from 'lucide-react'
import Navbar from '@/components/layout/Navbar'
import { DoctorCard, DoctorCardSkeleton } from '@/components/doctor/FeaturedDoctors'
import { searchApi } from '@/lib/api/services'
import type { SearchFilters } from '@/lib/types'
import { clsx } from 'clsx'

const SPECIALIZATIONS = [
  'Cardiologist','Dermatologist','Orthopedist','Neurologist','Gynecologist',
  'Pediatrician','Psychiatrist','Dentist','Ophthalmologist','ENT Specialist',
  'Gastroenterologist','Urologist','Endocrinologist','Oncologist','General Physician',
]

const SORT_OPTIONS = [
  { value: 'rating',    label: 'Top Rated' },
  { value: 'fee_asc',   label: 'Lowest Fee' },
  { value: 'fee_desc',  label: 'Highest Fee' },
  { value: 'experience',label: 'Most Experienced' },
]

export default function SearchPage() {
  const searchParams = useSearchParams()
  const router       = useRouter()

  const [filters, setFilters] = useState<SearchFilters>({
    q:              searchParams.get('q')             || '',
    city:           searchParams.get('city')          || '',
    specialization: searchParams.get('specialization')|| '',
    minFee:         searchParams.get('minFee')        ? +searchParams.get('minFee')!        : undefined,
    maxFee:         searchParams.get('maxFee')        ? +searchParams.get('maxFee')!        : undefined,
    minRating:      searchParams.get('minRating')     ? +searchParams.get('minRating')!     : undefined,
    onlineOnly:     searchParams.get('onlineOnly')    === 'true',
    availableToday: searchParams.get('availableToday')=== 'true',
    sortBy:         (searchParams.get('sortBy') as any)|| 'rating',
    page:           0,
    size:           20,
  })
  const [showFilters, setShowFilters] = useState(false)

  const { data, isLoading, isFetching } = useQuery({
    queryKey: ['search-doctors', filters],
    queryFn:  () => searchApi.searchDoctors(filters),
    keepPreviousData: true,
  })

  const results    = data?.data?.results    ?? []
  const totalHits  = data?.data?.totalHits  ?? 0
  const totalPages = data?.data?.totalPages ?? 0

  const updateFilter = useCallback((key: keyof SearchFilters, value: any) => {
    setFilters(prev => ({ ...prev, [key]: value, page: 0 }))
  }, [])

  const clearFilter = useCallback((key: keyof SearchFilters) => {
    setFilters(prev => {
      const next = { ...prev, page: 0 }
      delete next[key]
      return next
    })
  }, [])

  const activeFilterCount = [
    filters.city, filters.specialization, filters.minFee,
    filters.maxFee, filters.minRating, filters.onlineOnly,
    filters.availableToday,
  ].filter(Boolean).length

  return (
    <div className="min-h-screen bg-slate-50">
      <Navbar />

      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">

        {/* ─── Search bar row ─────────────────────────────────── */}
        <div className="flex gap-3 mb-6">
          <div className="relative flex-1">
            <Search size={16} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={filters.q || ''}
              onChange={e => updateFilter('q', e.target.value)}
              placeholder="Search doctors, specializations, symptoms..."
              className="input pl-10 h-11"
            />
          </div>

          <div className="relative">
            <input
              type="text"
              value={filters.city || ''}
              onChange={e => updateFilter('city', e.target.value)}
              placeholder="City"
              className="input w-36 h-11"
            />
          </div>

          <button
            onClick={() => setShowFilters(!showFilters)}
            className={clsx(
              'btn-outline h-11 gap-2 flex-shrink-0',
              showFilters && 'border-primary-400 text-primary-600 bg-primary-50'
            )}
          >
            <SlidersHorizontal size={15} />
            Filters
            {activeFilterCount > 0 && (
              <span className="w-5 h-5 rounded-full bg-primary-600 text-white text-xs flex items-center justify-center">
                {activeFilterCount}
              </span>
            )}
          </button>

          {/* Sort */}
          <div className="relative">
            <select
              value={filters.sortBy || 'rating'}
              onChange={e => updateFilter('sortBy', e.target.value as any)}
              className="input h-11 pr-8 cursor-pointer appearance-none"
            >
              {SORT_OPTIONS.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
            </select>
            <ChevronDown size={14} className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 pointer-events-none" />
          </div>
        </div>

        {/* ─── Filter panel ───────────────────────────────────── */}
        {showFilters && (
          <div className="card p-5 mb-6 animate-fade-up">
            <div className="grid grid-cols-2 md:grid-cols-4 gap-5">

              {/* Specialization */}
              <div>
                <label className="label">Specialization</label>
                <select
                  value={filters.specialization || ''}
                  onChange={e => updateFilter('specialization', e.target.value)}
                  className="input"
                >
                  <option value="">All</option>
                  {SPECIALIZATIONS.map(s => <option key={s} value={s}>{s}</option>)}
                </select>
              </div>

              {/* Fee range */}
              <div>
                <label className="label">Fee Range (₹)</label>
                <div className="flex gap-2">
                  <input type="number" placeholder="Min"
                    value={filters.minFee || ''}
                    onChange={e => updateFilter('minFee', e.target.value ? +e.target.value : undefined)}
                    className="input w-1/2"
                  />
                  <input type="number" placeholder="Max"
                    value={filters.maxFee || ''}
                    onChange={e => updateFilter('maxFee', e.target.value ? +e.target.value : undefined)}
                    className="input w-1/2"
                  />
                </div>
              </div>

              {/* Min rating */}
              <div>
                <label className="label">Minimum Rating</label>
                <select
                  value={filters.minRating || ''}
                  onChange={e => updateFilter('minRating', e.target.value ? +e.target.value : undefined)}
                  className="input"
                >
                  <option value="">Any</option>
                  {[4.5, 4.0, 3.5, 3.0].map(r => (
                    <option key={r} value={r}>{r}+ ★</option>
                  ))}
                </select>
              </div>

              {/* Toggles */}
              <div className="flex flex-col justify-center gap-3">
                {[
                  { key: 'availableToday', label: 'Available Today' },
                  { key: 'onlineOnly',     label: 'Online Only'     },
                ].map(({ key, label }) => (
                  <label key={key} className="flex items-center gap-2 cursor-pointer">
                    <div
                      onClick={() => updateFilter(key as any, !filters[key as keyof SearchFilters])}
                      className={clsx(
                        'w-9 h-5 rounded-full transition-colors cursor-pointer relative',
                        filters[key as keyof SearchFilters] ? 'bg-primary-500' : 'bg-slate-200'
                      )}
                    >
                      <div className={clsx(
                        'absolute top-0.5 w-4 h-4 bg-white rounded-full shadow transition-transform',
                        filters[key as keyof SearchFilters] ? 'translate-x-4' : 'translate-x-0.5'
                      )} />
                    </div>
                    <span className="text-sm text-slate-700">{label}</span>
                  </label>
                ))}
              </div>
            </div>

            {activeFilterCount > 0 && (
              <button
                onClick={() => setFilters(prev => ({
                  q: prev.q, sortBy: prev.sortBy, page: 0, size: 20
                }))}
                className="mt-4 text-sm text-red-500 hover:text-red-600 flex items-center gap-1"
              >
                <X size={13} /> Clear all filters
              </button>
            )}
          </div>
        )}

        {/* ─── Results header ─────────────────────────────────── */}
        <div className="flex items-center justify-between mb-5">
          <p className="text-sm text-slate-600">
            {isLoading ? 'Searching...' : (
              <>
                <span className="font-semibold text-slate-900">{totalHits.toLocaleString()}</span>
                {' '}doctors found
                {filters.q && <> for <span className="font-medium">"{filters.q}"</span></>}
                {filters.city && <> in <span className="font-medium">{filters.city}</span></>}
              </>
            )}
          </p>
          {isFetching && !isLoading && (
            <span className="text-xs text-slate-400 animate-pulse">Updating...</span>
          )}
        </div>

        {/* ─── Results grid ────────────────────────────────────── */}
        {isLoading ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-5">
            {Array.from({ length: 12 }).map((_, i) => <DoctorCardSkeleton key={i} />)}
          </div>
        ) : results.length === 0 ? (
          <div className="text-center py-20">
            <div className="w-16 h-16 bg-slate-100 rounded-2xl flex items-center justify-center mx-auto mb-4">
              <Search size={24} className="text-slate-400" />
            </div>
            <h3 className="font-semibold text-slate-700 mb-1">No doctors found</h3>
            <p className="text-sm text-slate-500">Try adjusting your search or filters</p>
          </div>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-5">
            {results.map(doctor => <DoctorCard key={doctor.id} doctor={doctor} />)}
          </div>
        )}

        {/* ─── Pagination ──────────────────────────────────────── */}
        {totalPages > 1 && (
          <div className="flex justify-center gap-2 mt-10">
            <button
              disabled={filters.page === 0}
              onClick={() => updateFilter('page', (filters.page || 0) - 1)}
              className="btn-outline text-sm disabled:opacity-40"
            >← Previous</button>
            <span className="flex items-center px-4 text-sm text-slate-600">
              Page {(filters.page || 0) + 1} of {totalPages}
            </span>
            <button
              disabled={(filters.page || 0) + 1 >= totalPages}
              onClick={() => updateFilter('page', (filters.page || 0) + 1)}
              className="btn-outline text-sm disabled:opacity-40"
            >Next →</button>
          </div>
        )}
      </div>
    </div>
  )
}
