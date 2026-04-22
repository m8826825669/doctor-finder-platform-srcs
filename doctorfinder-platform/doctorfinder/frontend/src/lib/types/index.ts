// ─── Auth ──────────────────────────────────────────────────────────────────

export interface AuthUser {
  userId:        number
  name:          string
  email:         string
  role:          'PATIENT' | 'DOCTOR' | 'ADMIN'
  accessToken:   string
  refreshToken:  string
  accountStatus: string
}

export interface RegisterPayload {
  name:        string
  email:       string
  phone:       string
  password:    string
  role:        'PATIENT' | 'DOCTOR'
  gender?:     string
  dateOfBirth?: string
}

export interface LoginPayload {
  email:    string
  password: string
}

// ─── Doctor ────────────────────────────────────────────────────────────────

export interface Doctor {
  id:                number
  userId:            number
  name:              string
  specialization:    string
  subSpecialization?: string
  qualification:     string
  experienceYears:   number
  consultationFee:   number
  onlineFee?:        number
  bio:               string
  profilePictureUrl?: string
  rating:            number
  totalReviews:      number
  totalAppointments: number
  status:            DoctorStatus
  mciNumber?:        string
  languagesSpoken?:  string
  clinics:           Clinic[]
  schedules:         Schedule[]
  createdAt:         string
}

export type DoctorStatus = 'PENDING_VERIFICATION' | 'VERIFIED' | 'ACTIVE' | 'INACTIVE' | 'SUSPENDED'

export interface DoctorSummary {
  id:               number
  name:             string
  specialization:   string
  experienceYears:  number
  consultationFee:  number
  onlineFee?:       number
  rating:           number
  totalReviews:     number
  profilePictureUrl?: string
  cities:           string[]
  availableOnline:  boolean
  availableToday:   boolean
}

export interface Clinic {
  id:           number
  name:         string
  address:      string
  city:         string
  state:        string
  pincode:      string
  latitude?:    number
  longitude?:   number
  phone?:       string
  workingHours?: string
}

export interface Schedule {
  id:                  number
  doctorId:            number
  clinicId:            number
  dayOfWeek:           number
  startTime:           string
  endTime:             string
  slotDurationMinutes: number
  active:              boolean
}

export interface TimeSlot {
  id:               number
  doctorId:         number
  clinicId?:        number
  slotDate:         string
  startTime:        string
  endTime:          string
  booked:           boolean
  consultationType: 'ONLINE' | 'OFFLINE' | 'BOTH'
}

// ─── Appointment ───────────────────────────────────────────────────────────

export interface Appointment {
  id:               number
  patientId:        number
  doctorId:         number
  clinicId?:        number
  timeSlotId:       number
  appointmentDate:  string
  startTime:        string
  endTime:          string
  status:           AppointmentStatus
  consultationType: 'ONLINE' | 'OFFLINE'
  patientNotes?:    string
  doctorNotes?:     string
  cancellationReason?: string
  createdAt:        string
}

export type AppointmentStatus = 'BOOKED' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED' | 'NO_SHOW'

export interface BookAppointmentPayload {
  doctorId:         number
  clinicId?:        number
  timeSlotId:       number
  date:             string
  startTime:        string
  endTime:          string
  consultationType: 'ONLINE' | 'OFFLINE'
  patientNotes?:    string
}

// ─── Payment ───────────────────────────────────────────────────────────────

export interface Payment {
  id:                 number
  appointmentId:      number
  patientId:          number
  amount:             number
  currency:           string
  status:             PaymentStatus
  paymentMethod?:     string
  razorpayOrderId?:   string
  razorpayPaymentId?: string
  refundAmount?:      number
  refundedAt?:        string
  createdAt:          string
}

export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED' | 'REFUND_PENDING'

export interface CreateOrderPayload {
  appointmentId: number
  amount:        number
  currency:      string
  doctorId:      number
}

export interface VerifyPaymentPayload {
  razorpayOrderId:   string
  razorpayPaymentId: string
  razorpaySignature: string
}

// ─── Search ────────────────────────────────────────────────────────────────

export interface SearchFilters {
  q?:              string
  city?:           string
  specialization?: string
  minFee?:         number
  maxFee?:         number
  minRating?:      number
  minExperience?:  number
  onlineOnly?:     boolean
  availableToday?: boolean
  sortBy?:         'rating' | 'fee_asc' | 'fee_desc' | 'experience'
  page?:           number
  size?:           number
}

export interface SearchResult<T> {
  results:    T[]
  totalHits:  number
  page:       number
  size:       number
  totalPages: number
}

// ─── Review ────────────────────────────────────────────────────────────────

export interface Review {
  id:          number
  patientId:   number
  patientName: string
  doctorId:    number
  rating:      number
  comment:     string
  createdAt:   string
}

// ─── API Response ──────────────────────────────────────────────────────────

export interface ApiResponse<T> {
  success:   boolean
  message:   string
  data:      T
  timestamp: string
}

export interface PageResponse<T> {
  content:       T[]
  totalElements: number
  totalPages:    number
  size:          number
  number:        number
}
