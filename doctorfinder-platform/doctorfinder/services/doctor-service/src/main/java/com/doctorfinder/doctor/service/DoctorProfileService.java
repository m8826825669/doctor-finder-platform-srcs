package com.doctorfinder.doctor.service;

import com.doctorfinder.doctor.dto.request.CreateDoctorRequest;
import com.doctorfinder.doctor.dto.request.ScheduleRequest;
import com.doctorfinder.doctor.dto.request.UpdateDoctorRequest;
import com.doctorfinder.doctor.dto.response.DoctorDetailResponse;
import com.doctorfinder.doctor.dto.response.DoctorSummaryResponse;
import com.doctorfinder.doctor.dto.response.TimeSlotResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

// ─── SOLID (ISP): Three focused interfaces instead of one fat interface ────────

/**
 * DoctorProfileService — manages doctor profile CRUD.
 */
public interface DoctorProfileService {
    DoctorDetailResponse createProfile(CreateDoctorRequest request, Long userId);
    DoctorDetailResponse updateProfile(Long doctorId, UpdateDoctorRequest request, Long requestingUserId);
    DoctorDetailResponse getById(Long doctorId);
    DoctorDetailResponse getByUserId(Long userId);
    Page<DoctorSummaryResponse> listAll(Pageable pageable);
    void updateRating(Long doctorId, double newRating, int totalReviews);
    void approveDoctor(Long doctorId);   // Admin action
    void suspendDoctor(Long doctorId);   // Admin action
}
