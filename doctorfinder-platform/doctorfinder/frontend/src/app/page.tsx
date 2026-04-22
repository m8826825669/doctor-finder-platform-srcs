import type { Metadata } from 'next'
import Link from 'next/link'
import { Search, Shield, Clock, Star, ArrowRight, MapPin, Video, Stethoscope } from 'lucide-react'
import Navbar from '@/components/layout/Navbar'
import HeroSearch from '@/components/shared/HeroSearch'
import SpecializationGrid from '@/components/doctor/SpecializationGrid'
import FeaturedDoctors from '@/components/doctor/FeaturedDoctors'

export const metadata: Metadata = {
  title: 'DoctorFinder — Find & Book Doctors Instantly',
}

export default function HomePage() {
  return (
    <div className="min-h-screen bg-white">
      <Navbar />

      {/* ─── Hero ──────────────────────────────────────────────── */}
      <section className="relative overflow-hidden bg-gradient-to-br from-primary-950 via-primary-800 to-primary-600 text-white">
        {/* Decorative blobs */}
        <div className="absolute top-0 right-0 w-[600px] h-[600px] rounded-full bg-primary-500/20 blur-3xl -translate-y-1/4 translate-x-1/4 pointer-events-none" />
        <div className="absolute bottom-0 left-0 w-[400px] h-[400px] rounded-full bg-accent-500/10 blur-3xl translate-y-1/4 -translate-x-1/4 pointer-events-none" />

        <div className="relative max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-20 md:py-28">
          <div className="max-w-2xl animate-fade-up">
            <div className="inline-flex items-center gap-2 bg-white/10 backdrop-blur-sm border border-white/20 rounded-full px-4 py-1.5 text-sm font-medium mb-6">
              <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse-slow" />
              2,400+ verified doctors · 50+ specializations
            </div>

            <h1 className="text-4xl md:text-5xl lg:text-6xl font-bold leading-tight mb-6">
              Find the Right Doctor,{' '}
              <span className="text-primary-200">Book in 60 Seconds</span>
            </h1>

            <p className="text-lg text-primary-100 mb-10 leading-relaxed">
              Search by symptom, specialization or doctor name.
              Compare fees, read real reviews, and book online or in-clinic appointments — instantly.
            </p>

            {/* Search widget */}
            <HeroSearch />

            {/* Quick stats */}
            <div className="flex flex-wrap gap-6 mt-10 text-sm text-primary-200">
              {[
                { icon: Shield, label: 'MCI verified doctors' },
                { icon: Clock,  label: '24/7 online booking' },
                { icon: Star,   label: '4.8 avg. patient rating' },
              ].map(({ icon: Icon, label }) => (
                <div key={label} className="flex items-center gap-2">
                  <Icon size={15} className="text-primary-300" />
                  {label}
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* ─── Quick Links ───────────────────────────────────────── */}
      <section className="border-b border-slate-100">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            {[
              {
                icon: Video, title: 'Online Consultation',
                desc: 'See a doctor from home via video call',
                href: '/search?onlineOnly=true',
                color: 'bg-blue-50 text-blue-600',
              },
              {
                icon: MapPin, title: 'Clinic Visit',
                desc: 'Book in-person at clinics near you',
                href: '/search',
                color: 'bg-emerald-50 text-emerald-600',
              },
              {
                icon: Stethoscope, title: 'Emergency',
                desc: 'Urgent same-day appointments',
                href: '/search?availableToday=true',
                color: 'bg-red-50 text-red-600',
              },
            ].map(({ icon: Icon, title, desc, href, color }) => (
              <Link key={title} href={href}
                className="card p-5 flex items-start gap-4 hover:shadow-float transition-shadow duration-200 group">
                <div className={`w-10 h-10 rounded-xl flex items-center justify-center flex-shrink-0 ${color}`}>
                  <Icon size={20} />
                </div>
                <div>
                  <p className="font-semibold text-slate-800 group-hover:text-primary-600 transition-colors">{title}</p>
                  <p className="text-sm text-slate-500 mt-0.5">{desc}</p>
                </div>
                <ArrowRight size={16} className="ml-auto text-slate-300 group-hover:text-primary-500 group-hover:translate-x-0.5 transition-all mt-1" />
              </Link>
            ))}
          </div>
        </div>
      </section>

      {/* ─── Specializations ───────────────────────────────────── */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-16">
        <div className="flex items-end justify-between mb-8">
          <div>
            <p className="text-sm font-medium text-primary-600 mb-1">Browse by specialty</p>
            <h2 className="text-2xl md:text-3xl font-bold text-slate-900">Specializations</h2>
          </div>
          <Link href="/search" className="btn-ghost text-sm hidden sm:flex">
            See all <ArrowRight size={14} />
          </Link>
        </div>
        <SpecializationGrid />
      </section>

      {/* ─── Featured Doctors ──────────────────────────────────── */}
      <section className="bg-slate-50 py-16">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="flex items-end justify-between mb-8">
            <div>
              <p className="text-sm font-medium text-primary-600 mb-1">Top rated</p>
              <h2 className="text-2xl md:text-3xl font-bold text-slate-900">Featured Doctors</h2>
            </div>
            <Link href="/search?sortBy=rating" className="btn-ghost text-sm hidden sm:flex">
              View all <ArrowRight size={14} />
            </Link>
          </div>
          <FeaturedDoctors />
        </div>
      </section>

      {/* ─── How It Works ──────────────────────────────────────── */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-20">
        <div className="text-center mb-12">
          <p className="text-sm font-medium text-primary-600 mb-1">Simple process</p>
          <h2 className="text-2xl md:text-3xl font-bold text-slate-900">How DoctorFinder Works</h2>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-4 gap-8">
          {[
            { step: '01', title: 'Search',    desc: 'Find doctors by specialty, location, or symptoms' },
            { step: '02', title: 'Compare',   desc: 'View profiles, ratings, fees and availability' },
            { step: '03', title: 'Book',      desc: 'Pick a slot and book in under 60 seconds' },
            { step: '04', title: 'Consult',   desc: 'Visit clinic or connect online via video call' },
          ].map(({ step, title, desc }, i) => (
            <div key={step} className="relative text-center">
              {i < 3 && (
                <div className="hidden md:block absolute top-6 left-full w-full h-px bg-dashed border-t-2 border-dashed border-slate-200 -z-10" />
              )}
              <div className="w-12 h-12 rounded-2xl bg-primary-50 border-2 border-primary-100 flex items-center justify-center mx-auto mb-4">
                <span className="text-sm font-bold text-primary-600">{step}</span>
              </div>
              <h3 className="font-semibold text-slate-900 mb-2">{title}</h3>
              <p className="text-sm text-slate-500 leading-relaxed">{desc}</p>
            </div>
          ))}
        </div>
      </section>

      {/* ─── CTA ───────────────────────────────────────────────── */}
      <section className="bg-primary-600 text-white py-16">
        <div className="max-w-3xl mx-auto px-4 text-center">
          <h2 className="text-3xl font-bold mb-4">Are you a doctor?</h2>
          <p className="text-primary-100 mb-8 text-lg">
            Join 2,400+ doctors on DoctorFinder. Manage your schedule, grow your practice, and consult patients online.
          </p>
          <div className="flex justify-center gap-4">
            <Link href="/auth/register?role=DOCTOR" className="bg-white text-primary-700 font-semibold px-6 py-3 rounded-xl hover:bg-primary-50 transition-colors">
              Join as a Doctor
            </Link>
            <Link href="/about" className="border border-white/30 text-white font-semibold px-6 py-3 rounded-xl hover:bg-white/10 transition-colors">
              Learn More
            </Link>
          </div>
        </div>
      </section>

      {/* ─── Footer ────────────────────────────────────────────── */}
      <footer className="border-t border-slate-100 py-12">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="flex flex-col md:flex-row justify-between items-center gap-4">
            <div className="flex items-center gap-2 font-bold text-lg text-primary-700">
              <div className="w-7 h-7 bg-primary-600 rounded-lg flex items-center justify-center">
                <Stethoscope size={15} className="text-white" />
              </div>
              DoctorFinder
            </div>
            <p className="text-sm text-slate-500">© {new Date().getFullYear()} DoctorFinder. All rights reserved.</p>
            <div className="flex gap-6 text-sm text-slate-500">
              <Link href="/privacy" className="hover:text-slate-800">Privacy</Link>
              <Link href="/terms"   className="hover:text-slate-800">Terms</Link>
              <Link href="/contact" className="hover:text-slate-800">Contact</Link>
            </div>
          </div>
        </div>
      </footer>
    </div>
  )
}
