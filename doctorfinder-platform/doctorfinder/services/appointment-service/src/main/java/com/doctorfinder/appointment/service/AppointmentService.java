package com.doctorfinder.appointment.service;

import com.doctorfinder.appointment.dto.request.BookAppointmentRequest;
import com.doctorfinder.appointment.dto.request.CancelAppointmentRequest;
import com.doctorfinder.appointment.dto.response.AppointmentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * AppointmentService — contract for appointment lifecycle management.
 * SOLID (ISP + DIP): Narrow interface, concrete impl injected by Spring.
 */
public interface AppointmentService {

    /**
     * Books an appointment with distributed slot locking to prevent double-booking.
     * Flow: acquire Redis lock → validate slot → create appointment → release lock → publish event
     */
    AppointmentResponse book(BookAppointmentRequest request, Long patientId);

    AppointmentResponse getById(Long appointmentId, Long requestingUserId);

    Page<AppointmentResponse> getPatientAppointments(Long patientId, Pageable pageable);

    Page<AppointmentResponse> getDoctorAppointments(Long doctorId, Pageable pageable);

    /**
     * Cancels an appointment, releases the slot, triggers refund if paid.
     */
    AppointmentResponse cancel(Long appointmentId, CancelAppointmentRequest request, Long requestingUserId);

    /**
     * Marks appointment as completed — called by doctor after consultation.
     */
    AppointmentResponse complete(Long appointmentId, Long doctorUserId, String doctorNotes);

    /**
     * Called by payment-service via Kafka on payment.success — moves BOOKED → CONFIRMED
     */
    void confirmAppointment(Long appointmentId);

    /**
     * Called by payment-service via Kafka on payment.failed — cancels and releases slot
     */
    void handlePaymentFailure(Long appointmentId);
}
