package com.doctorfinder.doctor.service;

import com.doctorfinder.doctor.dto.request.ScheduleRequest;
import com.doctorfinder.doctor.dto.response.ScheduleResponse;
import com.doctorfinder.doctor.dto.response.TimeSlotResponse;

import java.time.LocalDate;
import java.util.List;

/**
 * SlotManagementService — handles schedule creation and slot generation.
 * SOLID (ISP): Separated from DoctorProfileService — distinct responsibility.
 */
public interface SlotManagementService {

    /** Create/update a weekly schedule and generate future slots */
    ScheduleResponse createSchedule(Long doctorId, ScheduleRequest request);

    /** Get available (unbooked, unblocked) slots for a doctor on a date */
    List<TimeSlotResponse> getAvailableSlots(Long doctorId, LocalDate date);

    /** Lock a slot during booking (called by appointment-service via REST) */
    boolean lockSlot(Long slotId, Long appointmentId);

    /** Release a slot (called when payment fails / booking cancelled) */
    void releaseSlot(Long slotId);

    /** Confirm slot as booked (called after payment success) */
    void confirmSlot(Long slotId, Long appointmentId);

    /** Block a slot (doctor blocks time off) */
    void blockSlot(Long slotId, Long doctorId);

    /** Generate slots for next N days from schedules (scheduled task) */
    void generateSlotsForNextDays(int days);
}
