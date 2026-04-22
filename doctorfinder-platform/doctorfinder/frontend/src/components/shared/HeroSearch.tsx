'use client'

import { useState, useEffect, useRef } from 'react'
import { useRouter } from 'next/navigation'
import { Search, MapPin, Loader2, X } from 'lucide-react'
import { searchApi } from '@/lib/api/services'
import { useDebounce } from '@/lib/hooks/useDebounce'

export default function HeroSearch() {
  const router = useRouter()
  const [query,       setQuery      ] = useState('')
  const [city,        setCity       ] = useState('')
  const [suggestions, setSuggestions] = useState<string[]>([])
  const [showSuggest, setShowSuggest] = useState(false)
  const [loading,     setLoading    ] = useState(false)
  const debouncedQ = useDebounce(query, 300)
  const inputRef   = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (debouncedQ.length < 2) { setSuggestions([]); return }
    setLoading(true)
    searchApi.suggest(debouncedQ)
      .then(res => setSuggestions(res.data as unknown as string[]))
      .catch(() => setSuggestions([]))
      .finally(() => setLoading(false))
  }, [debouncedQ])

  const handleSearch = (q = query) => {
    const params = new URLSearchParams()
    if (q)    params.set('q',    q)
    if (city) params.set('city', city)
    router.push(`/search?${params}`)
  }

  return (
    <div className="relative bg-white/10 backdrop-blur-md border border-white/20 rounded-2xl p-2 flex flex-col sm:flex-row gap-2 max-w-2xl">
      {/* Query input */}
      <div className="relative flex-1">
        <Search size={16} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-white/60" />
        <input
          ref={inputRef}
          value={query}
          onChange={e => { setQuery(e.target.value); setShowSuggest(true) }}
          onFocus={() => setShowSuggest(true)}
          onBlur={() => setTimeout(() => setShowSuggest(false), 150)}
          onKeyDown={e => e.key === 'Enter' && handleSearch()}
          placeholder="Doctor, specialization or symptom..."
          className="w-full bg-transparent pl-9 pr-4 py-3 text-white placeholder:text-white/50 outline-none text-sm"
        />
        {query && (
          <button onClick={() => setQuery('')}
            className="absolute right-2 top-1/2 -translate-y-1/2 text-white/40 hover:text-white/70">
            <X size={14} />
          </button>
        )}

        {/* Autocomplete dropdown */}
        {showSuggest && (query.length >= 2) && (
          <div className="absolute left-0 top-full mt-2 w-full bg-white rounded-xl shadow-float border border-slate-100 z-50 overflow-hidden">
            {loading ? (
              <div className="flex items-center gap-2 px-4 py-3 text-sm text-slate-500">
                <Loader2 size={13} className="animate-spin" /> Searching...
              </div>
            ) : suggestions.length > 0 ? (
              <ul>
                {suggestions.map((s, i) => (
                  <li key={i}>
                    <button
                      onMouseDown={() => { setQuery(s); handleSearch(s) }}
                      className="w-full text-left px-4 py-2.5 text-sm text-slate-700 hover:bg-primary-50 hover:text-primary-700 flex items-center gap-2"
                    >
                      <Search size={12} className="text-slate-400 flex-shrink-0" />
                      {s}
                    </button>
                  </li>
                ))}
              </ul>
            ) : (
              <div className="px-4 py-3 text-sm text-slate-400">No suggestions found</div>
            )}
          </div>
        )}
      </div>

      {/* Divider */}
      <div className="hidden sm:block w-px bg-white/20 self-stretch mx-1" />

      {/* City input */}
      <div className="relative sm:w-40">
        <MapPin size={16} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-white/60" />
        <input
          value={city}
          onChange={e => setCity(e.target.value)}
          onKeyDown={e => e.key === 'Enter' && handleSearch()}
          placeholder="City"
          className="w-full bg-transparent pl-9 pr-4 py-3 text-white placeholder:text-white/50 outline-none text-sm"
        />
      </div>

      <button
        onClick={() => handleSearch()}
        className="bg-white text-primary-700 font-semibold px-6 py-3 rounded-xl hover:bg-primary-50 transition-colors text-sm flex items-center gap-2 justify-center"
      >
        <Search size={15} /> Search
      </button>
    </div>
  )
}
