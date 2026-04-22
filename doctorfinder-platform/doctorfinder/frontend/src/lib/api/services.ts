import apiClient from './client'
import type {
  AuthUser, LoginPayload, RegisterPayload,
  Doctor, DoctorSummary, TimeSlot, Schedule,
  Appointment, BookAppointmentPayload,
  Payment, CreateOrderPayload, VerifyPaymentPayload,
  SearchFilters, SearchResult, Review,
  ApiResponse, PageResponse
} from '../types'

// ─── Auth API ──────────────────────────────────────────────────────────────

export const authApi = {
  register: (payload: RegisterPayload) =>
    apiClient.post<ApiResponse<AuthUser>>('/api/auth/register', payload),

  login: (payload: LoginPayload) =>
    apiClient.post<ApiResponse<AuthUser>>('/api/auth/login', payload),

  logout: () =>
    apiClient.post<ApiResponse<void>>('/api/auth/logout'),

  forgotPassword: (email: string) =>
    apiClient.post<ApiResponse<void>>('/api/auth/forgot-password', { email }),

  resetPassword: (email: string, otp: string, newPassword: string) =>
    apiClient.post<ApiResponse<void>>('/api/auth/reset-password', { email, otp, newPassword }),
}

// ─── Doctor API ────────────────────────────────────────────────────────────

export const doctorApi = {
  getById: (id: number) =>
    apiClient.get<ApiResponse<Doctor>>(`/api/doctors/${id}`),

  listAll: (page = 0, size = 20) =>
    apiClient.get<ApiResponse<PageResponse<DoctorSummary>>>(`/api/doctors?page=${page}&size=${size}`),

  getSlots: (doctorId: number, date: string) =>
    apiClient.get<ApiResponse<TimeSlot[]>>(`/api/doctors/${doctorId}/slots?date=${date}`),

  getMyProfile: () =>
    apiClient.get<ApiResponse<Doctor>>('/api/doctors/me'),

  createProfile: (payload: Partial<Doctor>) =>
    apiClient.post<ApiResponse<Doctor>>('/api/doctors', payload),

  updateProfile: (id: number, payload: Partial<Doctor>) =>
    apiClient.put<ApiResponse<Doctor>>(`/api/doctors/${id}`, payload),

  createSchedule: (doctorId: number, payload: Partial<Schedule>) =>
    apiClient.post<ApiResponse<Schedule>>(`/api/doctors/${doctorId}/schedule`, payload),

  blockSlot: (slotId: number) =>
    apiClient.patch<ApiResponse<void>>(`/api/doctors/slots/${slotId}/block`),
}

// ─── Search API ────────────────────────────────────────────────────────────

export const searchApi = {
  searchDoctors: (filters: SearchFilters) => {
    const params = new URLSearchParams()
    Object.entries(filters).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') params.append(k, String(v))
    })
    return apiClient.get<SearchResult<DoctorSummary>>(`/api/search/doctors?${params}`)
  },

  suggest: (q: string) =>
    apiClient.get<string[]>(`/api/search/suggestions?q=${encodeURIComponent(q)}`),

  getSpecializations: () =>
    apiClient.get<string[]>('/api/search/specializations'),
}

// ─── Appointment API ───────────────────────────────────────────────────────

export const appointmentApi = {
  book: (payload: BookAppointmentPayload) =>
    apiClient.post<ApiResponse<Appointment>>('/api/appointments', payload),

  getById: (id: number) =>
    apiClient.get<ApiResponse<Appointment>>(`/api/appointments/${id}`),

  getPatientAppointments: (patientId: number, page = 0, size = 10) =>
    apiClient.get<ApiResponse<PageResponse<Appointment>>>(
      `/api/appointments/patient/${patientId}?page=${page}&size=${size}`),

  getDoctorAppointments: (doctorId: number, page = 0, size = 20) =>
    apiClient.get<ApiResponse<PageResponse<Appointment>>>(
      `/api/appointments/doctor/${doctorId}?page=${page}&size=${size}`),

  cancel: (id: number, reason: string, cancelledBy: string) =>
    apiClient.patch<ApiResponse<Appointment>>(`/api/appointments/${id}/cancel`, { reason, cancelledBy }),

  complete: (id: number, doctorNotes: string) =>
    apiClient.patch<ApiResponse<Appointment>>(`/api/appointments/${id}/complete`, { doctorNotes }),
}

// ─── Payment API ───────────────────────────────────────────────────────────

export const paymentApi = {
  createOrder: (payload: CreateOrderPayload) =>
    apiClient.post<ApiResponse<{ id: number; orderId: string; amount: number; currency: string; appointmentId: number }>>(
      '/api/payments/create-order', payload),

  verify: (payload: VerifyPaymentPayload) =>
    apiClient.post<ApiResponse<{ success: boolean; paymentId: number; message: string }>>(
      '/api/payments/verify', payload),

  getByAppointment: (appointmentId: number) =>
    apiClient.get<ApiResponse<Payment>>(`/api/payments/appointment/${appointmentId}`),
}
