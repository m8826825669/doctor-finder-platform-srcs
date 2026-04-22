# DoctorFinder Platform — Master Development Guide

> **Stack:** Spring Boot 4 · Java 25 · PostgreSQL · Redis · Elasticsearch 8 · Kafka · Next.js 15 · TypeScript  
> **Architecture:** Microservices · REST · Event-Driven · SOLID  
> **Author:** DoctorFinder Engineering Team  
> **Version:** 1.0.0

---

## Table of Contents

1. [Architecture Overview](#1-architecture-overview)
2. [SOLID Principles Applied](#2-solid-principles-applied)
3. [Services Directory](#3-services-directory)
4. [Infrastructure Setup](#4-infrastructure-setup)
5. [API Contracts](#5-api-contracts)
6. [Security Model](#6-security-model)
7. [Event-Driven Flow (Kafka)](#7-event-driven-flow-kafka)
8. [Database Strategy](#8-database-strategy)
9. [Caching Strategy](#9-caching-strategy)
10. [Development Workflow](#10-development-workflow)
11. [Improvement Suggestions](#11-improvement-suggestions)

---

## 1. Architecture Overview

```
┌─────────────────────────────────────────────────────────┐
│                    CLIENT LAYER                         │
│        Next.js 15 Web  │  React Native Mobile           │
└──────────────────────────┬──────────────────────────────┘
                           │ HTTPS
┌──────────────────────────▼──────────────────────────────┐
│              API GATEWAY (Spring Cloud Gateway)         │
│     Rate Limiting · JWT Validation · Routing            │
└──┬──────┬──────┬──────┬──────┬──────┬──────┬───────────┘
   │      │      │      │      │      │      │
   ▼      ▼      ▼      ▼      ▼      ▼      ▼
 AUTH   USER  DOCTOR  APPT  PAYMENT SEARCH NOTIF
 :8081 :8082  :8083  :8084  :8085  :8086  :8087

Each service owns its own DB (PostgreSQL schema isolation)

┌─────────────────────────────────────────────────────────┐
│                  INFRASTRUCTURE                         │
│  PostgreSQL · Redis · Elasticsearch · Kafka · Firebase  │
└─────────────────────────────────────────────────────────┘
```

### Inter-Service Communication

| Type  | When Used | Tool |
|-------|-----------|------|
| Sync  | Request/Response (auth validation, slot fetch) | REST via Feign Client |
| Async | Fire-and-forget (notifications, audit, analytics) | Kafka Topics |

---

## 2. SOLID Principles Applied

### S — Single Responsibility Principle
- Each service handles **one business domain only**
- Controllers: only HTTP handling, no business logic
- Services: only business logic, no persistence
- Repositories: only data access, no business logic
- Mappers: only entity↔DTO conversion

```java
// WRONG — Controller doing business logic
@PostMapping("/book")
public ResponseEntity<?> book(@RequestBody BookingRequest req) {
    // locking, validation, payment — ALL here ❌
}

// RIGHT — Controller delegates
@PostMapping("/book")
public ResponseEntity<AppointmentResponse> book(@RequestBody @Valid BookingRequest req) {
    return ResponseEntity.ok(appointmentService.book(req)); // ✅
}
```

### O — Open/Closed Principle
- All services depend on **interfaces**, never concrete implementations
- Payment gateways (Razorpay, Stripe) implement `PaymentGateway` interface — add new gateways without changing service

```java
public interface PaymentGateway {
    PaymentOrder createOrder(PaymentRequest request);
    PaymentVerification verify(String orderId, String paymentId, String signature);
    RefundResponse refund(String paymentId, BigDecimal amount);
}

@Service("razorpay")
public class RazorpayGateway implements PaymentGateway { ... }

@Service("stripe")
public class StripeGateway implements PaymentGateway { ... }
```

### L — Liskov Substitution Principle
- Subtypes are fully interchangeable with their base types
- `OnlineAppointmentHandler` and `OfflineAppointmentHandler` both implement `AppointmentHandler` — caller doesn't care which is used

### I — Interface Segregation Principle
- Interfaces are narrow and focused:

```java
public interface SlotReader { List<TimeSlot> getAvailableSlots(Long doctorId, LocalDate date); }
public interface SlotWriter { void lockSlot(Long slotId); void releaseSlot(Long slotId); }
public interface SlotManager extends SlotReader, SlotWriter {}
```

### D — Dependency Inversion Principle
- All high-level modules depend on abstractions
- Implemented via Spring `@Autowired` on interfaces

---

## 3. Services Directory

| Service | Port | Responsibility | DB | Cache |
|---------|------|----------------|----|-------|
| `api-gateway` | 8080 | Routing, auth filter, rate limit | — | Redis |
| `auth-service` | 8081 | JWT, registration, login, refresh tokens | PostgreSQL | Redis |
| `user-service` | 8082 | Patient profiles, medical history | PostgreSQL | Redis |
| `doctor-service` | 8083 | Doctor profiles, clinics, schedules, slots | PostgreSQL | Redis |
| `appointment-service` | 8084 | Booking, status lifecycle, race-condition safe | PostgreSQL | Redis (locks) |
| `payment-service` | 8085 | Razorpay integration, refunds | PostgreSQL | — |
| `notification-service` | 8087 | Email/SMS/Push via Kafka consumers | — | — |
| `search-service` | 8086 | Elasticsearch doctor search + filters | Elasticsearch | Redis |

### Shared Libraries (common-lib module)

```
common-lib/
├── exception/GlobalException.java
├── dto/ApiResponse.java
├── dto/PageResponse.java
├── security/JwtClaims.java
├── events/AppointmentEvent.java
├── events/PaymentEvent.java
└── utils/DateTimeUtils.java
```

---

## 4. Infrastructure Setup

### Prerequisites
- Java 25 JDK
- Maven 3.9+
- Docker + Docker Compose
- Node.js 20+

### Start All Infrastructure

```bash
# Start infrastructure (DB, Redis, Kafka, Elasticsearch)
docker-compose -f infrastructure/docker-compose.infra.yml up -d

# Verify services
docker-compose ps

# Start all Spring Boot services (dev)
./scripts/start-all-services.sh

# Start frontend
cd frontend && npm install && npm run dev
```

### Service Startup Order
```
1. PostgreSQL, Redis, Kafka, Elasticsearch (Docker)
2. auth-service
3. user-service, doctor-service (parallel)
4. search-service
5. appointment-service
6. payment-service, notification-service (parallel)
7. api-gateway (last)
8. frontend
```

---

## 5. API Contracts

### Auth Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/auth/register` | Public | Register patient/doctor |
| POST | `/api/auth/login` | Public | Login → JWT |
| POST | `/api/auth/refresh` | Refresh Token | Refresh access token |
| POST | `/api/auth/logout` | Bearer | Logout + invalidate |
| POST | `/api/auth/forgot-password` | Public | Send OTP |
| POST | `/api/auth/reset-password` | OTP | Reset password |

### Doctor Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/api/doctors` | Public | List all (paginated) |
| GET | `/api/doctors/{id}` | Public | Doctor detail |
| POST | `/api/doctors` | DOCTOR | Create profile |
| PUT | `/api/doctors/{id}` | DOCTOR | Update profile |
| GET | `/api/doctors/{id}/slots` | Public | Available slots by date |
| POST | `/api/doctors/{id}/schedule` | DOCTOR | Set weekly schedule |
| GET | `/api/clinics` | Public | List clinics |

### Appointment Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/appointments` | PATIENT | Book appointment |
| GET | `/api/appointments/{id}` | Bearer | Get appointment |
| GET | `/api/appointments/patient/{id}` | PATIENT | Patient's history |
| GET | `/api/appointments/doctor/{id}` | DOCTOR | Doctor's schedule |
| PATCH | `/api/appointments/{id}/cancel` | Bearer | Cancel |
| PATCH | `/api/appointments/{id}/complete` | DOCTOR | Mark complete |

### Search Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/api/search/doctors?q=&city=&spec=&fee_max=&rating=` | Public | Full-text search |
| GET | `/api/search/suggestions?q=` | Public | Autocomplete |
| GET | `/api/search/specializations` | Public | List all specs |

### Payment Service

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/api/payments/create-order` | PATIENT | Create Razorpay order |
| POST | `/api/payments/verify` | PATIENT | Verify + capture |
| POST | `/api/payments/{id}/refund` | ADMIN | Initiate refund |
| GET | `/api/payments/appointment/{id}` | Bearer | Payment for appointment |

---

## 6. Security Model

### JWT Token Strategy

```
Access Token:  15 minutes TTL  (stored in memory/httpOnly cookie)
Refresh Token: 7 days TTL      (stored in Redis + httpOnly cookie)
```

### Token Claims

```json
{
  "sub": "user_id",
  "role": "PATIENT|DOCTOR|ADMIN",
  "email": "user@example.com",
  "iat": 1710000000,
  "exp": 1710000900
}
```

### API Gateway Auth Filter Flow

```
Request → Gateway
  → Extract Bearer token
  → Validate JWT signature
  → Check Redis blacklist (logout check)
  → Inject X-User-Id, X-User-Role headers
  → Route to downstream service
  (downstream services trust these headers — no re-validation)
```

### RBAC Matrix

| Endpoint | PATIENT | DOCTOR | ADMIN |
|----------|---------|--------|-------|
| Book appointment | ✅ | ❌ | ✅ |
| View own appointments | ✅ | ✅ | ✅ |
| Manage schedule | ❌ | ✅ | ✅ |
| Approve doctor profiles | ❌ | ❌ | ✅ |
| Initiate refund | ❌ | ❌ | ✅ |

---

## 7. Event-Driven Flow (Kafka)

### Topics

| Topic | Producer | Consumer | Payload |
|-------|----------|----------|---------|
| `appointment.booked` | appointment-service | notification-service, payment-service | AppointmentEvent |
| `appointment.cancelled` | appointment-service | notification-service, payment-service | AppointmentEvent |
| `appointment.completed` | appointment-service | notification-service | AppointmentEvent |
| `payment.success` | payment-service | appointment-service, notification-service | PaymentEvent |
| `payment.failed` | payment-service | appointment-service, notification-service | PaymentEvent |
| `doctor.approved` | auth-service | search-service, notification-service | DoctorEvent |

### Booking Flow (Complete)

```
Patient → POST /api/appointments
  ↓
Appointment Service
  → Check slot availability (Redis)
  → Acquire distributed lock (Redis SETNX, TTL=30s)
  → Validate no double booking (DB)
  → Create appointment (status=BOOKED)
  → Mark slot as locked (DB + Redis)
  → Release lock
  → Publish → appointment.booked (Kafka)
  ↓
Payment Service (Kafka consumer)
  → Create payment record (status=PENDING)
  ↓
Notification Service (Kafka consumer)
  → Send booking confirmation email + SMS
```

---

## 8. Database Strategy

### Schema Isolation (Per Service)

```sql
-- Each service gets its own PostgreSQL schema
CREATE SCHEMA auth_schema;
CREATE SCHEMA user_schema;
CREATE SCHEMA doctor_schema;
CREATE SCHEMA appointment_schema;
CREATE SCHEMA payment_schema;
```

### Key Indexes

```sql
-- Doctor search
CREATE INDEX idx_doctor_specialization ON doctor_schema.doctors(specialization);
CREATE INDEX idx_doctor_rating ON doctor_schema.doctors(rating DESC);
CREATE INDEX idx_doctor_fee ON doctor_schema.doctors(consultation_fee);

-- Appointments  
CREATE INDEX idx_appt_doctor_date ON appointment_schema.appointments(doctor_id, appointment_date);
CREATE INDEX idx_appt_patient ON appointment_schema.appointments(patient_id);
CREATE INDEX idx_appt_status ON appointment_schema.appointments(status);

-- Slots
CREATE UNIQUE INDEX idx_slot_booking ON appointment_schema.time_slots(id) WHERE is_booked = false;
```

### Preventing Double Booking

```java
// Optimistic locking on TimeSlot entity
@Version
private Long version;

// + DB-level unique constraint
@Column(unique = true, nullable = true)
private Long appointmentId; // null = available, set = booked
```

---

## 9. Caching Strategy

| Data | TTL | Strategy |
|------|-----|----------|
| Doctor profile | 10 min | Cache-aside (Redis) |
| Available slots | 5 min | Write-through (invalidate on booking) |
| Search results | 2 min | Cache-aside |
| JWT blacklist | Token TTL | Redis SET with expiry |
| Slot booking lock | 30 sec | Redis SETNX distributed lock |
| Specialization list | 1 hour | Cache-aside |

---

## 10. Development Workflow

### Git Branching Strategy

```
main          ← production
  └── develop ← integration
        ├── feature/auth-jwt-refresh
        ├── feature/appointment-slot-locking
        └── bugfix/search-filter-pagination
```

### Code Review Checklist

- [ ] SOLID principles followed
- [ ] No business logic in controllers
- [ ] All new endpoints covered by unit + integration tests
- [ ] Proper exception handling with `GlobalExceptionHandler`
- [ ] All DTOs validated with `@Valid` + Bean Validation
- [ ] DB migrations added (Flyway)
- [ ] Cache invalidation handled where needed
- [ ] Kafka events published for cross-service state changes
- [ ] API documented with `@Operation` (SpringDoc OpenAPI)
- [ ] No hardcoded secrets — use `application.yml` + env vars

### Testing Strategy

```
Unit Tests:       Service layer (JUnit 5 + Mockito)
Integration Tests: Controller + DB (Spring Boot Test + Testcontainers)
Contract Tests:    Feign clients (Spring Cloud Contract)
E2E Tests:        Playwright (frontend)
```

---

## 11. Improvement Suggestions

> These are architectural improvements beyond the base spec — strongly recommended for production.

### 🔒 1. Distributed Slot Locking (CRITICAL)
**Problem:** Race conditions when 2 patients book same slot simultaneously.  
**Solution:** Redis Redisson `RLock` before slot booking transaction.  
Already implemented in appointment-service using `RedissonClient`.

### 🔍 2. Elasticsearch Doctor Indexing Strategy
**Problem:** Re-indexing all doctors on every profile update is expensive.  
**Solution:** Kafka consumer in search-service listens to `doctor.updated` events and patches only changed Elasticsearch documents.

### 🏥 3. Doctor Verification Workflow
**Improvement:** Add a `PENDING_VERIFICATION` → `VERIFIED` → `ACTIVE` status lifecycle for doctors with an admin approval step and document upload (MCI registration number, degree certificates).

### 📱 4. OTP-Based Login (India-specific)
**Improvement:** Add Twilio/MSG91 OTP login flow as alternative to password — critical for Indian market adoption.

### 📊 5. Analytics Service (Future)
**Improvement:** Add a dedicated read-only analytics service consuming Kafka events for:
- Booking trends per city
- Doctor popularity scores
- Revenue reports for admin

### 🔄 6. Saga Pattern for Booking + Payment
**Problem:** If payment fails after slot is locked, the slot must be released.  
**Solution:** Implement Choreography Saga:
- `appointment.booked` → payment-service creates order
- `payment.failed` → appointment-service cancels + releases slot
- `payment.success` → appointment-service confirms

### 🌐 7. Multi-language Support (India)
**Improvement:** Store doctor profile in Hindi + English. Use `Accept-Language` header for response localization. Critical for Tier 2/3 city adoption.

### 📄 8. E-Prescription with QR Code
**Improvement:** After appointment completion, doctor can issue a digital prescription stored as PDF with a QR code that pharmacies can scan to verify authenticity.

### 🔐 9. ABDM Integration (Ayushman Bharat)
**Improvement:** Integrate with India's Ayushman Bharat Digital Mission (ABDM) for:
- Health ID (ABHA number) linkage
- Consent-based medical record sharing
- National health record interoperability

### ⚡ 10. Virtual Threads (Java 25)
**Already Enabled:** Spring Boot 4 auto-configures virtual threads.  
**Action:** Ensure no `synchronized` blocks in hot paths — use `ReentrantLock` instead (virtual threads are pinned by `synchronized`).
