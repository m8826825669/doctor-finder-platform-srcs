'use client'

import Link from 'next/link'
import { usePathname, useRouter } from 'next/navigation'
import { useState } from 'react'
import { Menu, X, Stethoscope, ChevronDown, User, Calendar, LogOut, Settings } from 'lucide-react'
import { useAuthStore } from '@/lib/store/authStore'
import { clsx } from 'clsx'
import toast from 'react-hot-toast'

export default function Navbar() {
  const { user, isAuthenticated, logout } = useAuthStore()
  const pathname = usePathname()
  const router   = useRouter()
  const [mobileOpen, setMobileOpen] = useState(false)
  const [dropdownOpen, setDropdownOpen] = useState(false)

  const handleLogout = async () => {
    await logout()
    toast.success('Logged out successfully')
    router.push('/')
  }

  const navLinks = [
    { href: '/search',      label: 'Find Doctors' },
    { href: '/specializations', label: 'Specializations' },
    { href: '/about',       label: 'About' },
  ]

  const dashboardHref = user?.role === 'DOCTOR'
    ? '/dashboard/doctor'
    : user?.role === 'ADMIN'
    ? '/dashboard/admin'
    : '/dashboard/patient'

  return (
    <nav className="sticky top-0 z-50 bg-white/95 backdrop-blur-sm border-b border-slate-100">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16">

          {/* Logo */}
          <Link href="/" className="flex items-center gap-2 font-bold text-xl text-primary-700">
            <div className="w-8 h-8 bg-primary-600 rounded-lg flex items-center justify-center">
              <Stethoscope size={18} className="text-white" />
            </div>
            DoctorFinder
          </Link>

          {/* Desktop nav links */}
          <div className="hidden md:flex items-center gap-6">
            {navLinks.map(link => (
              <Link
                key={link.href}
                href={link.href}
                className={clsx(
                  'text-sm font-medium transition-colors',
                  pathname.startsWith(link.href)
                    ? 'text-primary-600'
                    : 'text-slate-600 hover:text-slate-900'
                )}
              >
                {link.label}
              </Link>
            ))}
          </div>

          {/* Right side */}
          <div className="hidden md:flex items-center gap-3">
            {isAuthenticated && user ? (
              <div className="relative">
                <button
                  onClick={() => setDropdownOpen(!dropdownOpen)}
                  className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 hover:bg-slate-50 transition-colors"
                >
                  <div className="w-7 h-7 rounded-full bg-primary-100 flex items-center justify-center text-primary-700 text-xs font-bold">
                    {user.name.charAt(0).toUpperCase()}
                  </div>
                  <span className="text-sm font-medium text-slate-700 max-w-[120px] truncate">{user.name}</span>
                  <ChevronDown size={14} className="text-slate-400" />
                </button>

                {dropdownOpen && (
                  <>
                    <div className="fixed inset-0 z-40" onClick={() => setDropdownOpen(false)} />
                    <div className="absolute right-0 top-full mt-2 w-52 card shadow-float z-50 overflow-hidden py-1 animate-fade-up">
                      <div className="px-3 py-2 border-b border-slate-100">
                        <p className="text-xs text-slate-500">{user.role}</p>
                        <p className="text-sm font-medium text-slate-800 truncate">{user.email}</p>
                      </div>
                      <Link href={dashboardHref} onClick={() => setDropdownOpen(false)}
                        className="flex items-center gap-2 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50">
                        <Calendar size={15} /> Dashboard
                      </Link>
                      <Link href="/profile" onClick={() => setDropdownOpen(false)}
                        className="flex items-center gap-2 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50">
                        <User size={15} /> Profile
                      </Link>
                      <Link href="/settings" onClick={() => setDropdownOpen(false)}
                        className="flex items-center gap-2 px-3 py-2 text-sm text-slate-700 hover:bg-slate-50">
                        <Settings size={15} /> Settings
                      </Link>
                      <div className="border-t border-slate-100 mt-1">
                        <button onClick={handleLogout}
                          className="flex items-center gap-2 w-full px-3 py-2 text-sm text-red-600 hover:bg-red-50">
                          <LogOut size={15} /> Log out
                        </button>
                      </div>
                    </div>
                  </>
                )}
              </div>
            ) : (
              <>
                <Link href="/auth/login" className="btn-ghost text-sm">Log in</Link>
                <Link href="/auth/register" className="btn-primary text-sm">Get Started</Link>
              </>
            )}
          </div>

          {/* Mobile toggle */}
          <button className="md:hidden p-2" onClick={() => setMobileOpen(!mobileOpen)}>
            {mobileOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>
      </div>

      {/* Mobile menu */}
      {mobileOpen && (
        <div className="md:hidden border-t border-slate-100 bg-white px-4 py-4 space-y-2">
          {navLinks.map(link => (
            <Link key={link.href} href={link.href}
              onClick={() => setMobileOpen(false)}
              className="block py-2 text-sm font-medium text-slate-700 hover:text-primary-600">
              {link.label}
            </Link>
          ))}
          {isAuthenticated ? (
            <>
              <Link href={dashboardHref} onClick={() => setMobileOpen(false)}
                className="block py-2 text-sm font-medium text-slate-700">Dashboard</Link>
              <button onClick={handleLogout} className="block py-2 text-sm font-medium text-red-600">
                Log out
              </button>
            </>
          ) : (
            <div className="flex gap-2 pt-2">
              <Link href="/auth/login" className="btn-outline flex-1 justify-center text-sm">
                Log in
              </Link>
              <Link href="/auth/register" className="btn-primary flex-1 justify-center text-sm">
                Register
              </Link>
            </div>
          )}
        </div>
      )}
    </nav>
  )
}
