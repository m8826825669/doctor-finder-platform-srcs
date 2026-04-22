import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import Cookies from 'js-cookie'
import type { AuthUser } from '../types'
import { authApi } from '../api/services'
import { clearAuth } from '../api/client'

interface AuthState {
  user:          AuthUser | null
  isLoading:     boolean
  isAuthenticated: boolean

  login:    (email: string, password: string) => Promise<void>
  register: (payload: any)                    => Promise<void>
  logout:   ()                                => Promise<void>
  setUser:  (user: AuthUser)                  => void
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      user:            null,
      isLoading:       false,
      isAuthenticated: false,

      login: async (email, password) => {
        set({ isLoading: true })
        try {
          const { data } = await authApi.login({ email, password })
          const user = data.data
          Cookies.set('access_token',  user.accessToken,  { expires: 1/96, secure: true, sameSite: 'strict' })
          Cookies.set('refresh_token', user.refreshToken, { expires: 7,    secure: true, sameSite: 'strict' })
          set({ user, isAuthenticated: true })
        } finally {
          set({ isLoading: false })
        }
      },

      register: async (payload) => {
        set({ isLoading: true })
        try {
          const { data } = await authApi.register(payload)
          const user = data.data
          Cookies.set('access_token',  user.accessToken,  { expires: 1/96, secure: true, sameSite: 'strict' })
          Cookies.set('refresh_token', user.refreshToken, { expires: 7,    secure: true, sameSite: 'strict' })
          set({ user, isAuthenticated: true })
        } finally {
          set({ isLoading: false })
        }
      },

      logout: async () => {
        try { await authApi.logout() } catch {}
        clearAuth()
        set({ user: null, isAuthenticated: false })
      },

      setUser: (user) => set({ user, isAuthenticated: true }),
    }),
    {
      name: 'df-auth',
      partialize: (state) => ({ user: state.user, isAuthenticated: state.isAuthenticated }),
    }
  )
)
