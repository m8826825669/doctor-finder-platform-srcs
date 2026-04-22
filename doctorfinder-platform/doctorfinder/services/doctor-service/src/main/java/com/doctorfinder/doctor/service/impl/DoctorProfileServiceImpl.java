package com.doctorfinder.doctor.service.impl;

import com.doctorfinder.doctor.dto.request.CreateDoctorRequest;
import com.doctorfinder.doctor.dto.request.UpdateDoctorRequest;
import com.doctorfinder.doctor.dto.response.DoctorDetailResponse;
import com.doctorfinder.doctor.dto.response.DoctorSummaryResponse;
import com.doctorfinder.doctor.entity.Doctor;
import com.doctorfinder.doctor.exception.DoctorNotFoundException;
import com.doctorfinder.doctor.exception.UnauthorizedException;
import com.doctorfinder.doctor.mapper.DoctorMapper;
import com.doctorfinder.doctor.repository.DoctorRepository;
import com.doctorfinder.doctor.service.DoctorProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * DoctorProfileServiceImpl — concrete implementation.
 * SOLID (SRP): Only manages doctor profile data.
 *              Slot generation is in SlotManagementServiceImpl.
 *              Mapping is in DoctorMapper.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class DoctorProfileServiceImpl implements DoctorProfileService {

    private final DoctorRepository doctorRepository;
    private final DoctorMapper doctorMapper;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public DoctorDetailResponse createProfile(CreateDoctorRequest request, Long userId) {
        if (doctorRepository.existsByUserId(userId)) {
            throw new IllegalStateException("Doctor profile already exists for this user");
        }

        Doctor doctor = doctorMapper.toEntity(request);
        doctor.setUserId(userId);
        doctor.setStatus(Doctor.DoctorStatus.PENDING_VERIFICATION);
        doctor = doctorRepository.save(doctor);

        log.info("Doctor profile created: id={}, userId={}", doctor.getId(), userId);
        // Notify admin for verification
        kafkaTemplate.send("doctor.pending.verification", String.valueOf(doctor.getId()),
                Map.of("doctorId", doctor.getId(), "userId", userId, "name", doctor.getName()));

        return doctorMapper.toDetailResponse(doctor);
    }

    @Override
    @CacheEvict(value = "doctor-profiles", key = "#doctorId")
    public DoctorDetailResponse updateProfile(Long doctorId, UpdateDoctorRequest request, Long requestingUserId) {
        Doctor doctor = getOrThrow(doctorId);
        validateOwnership(doctor, requestingUserId);

        doctorMapper.updateEntityFromRequest(request, doctor);
        doctor = doctorRepository.save(doctor);

        // Re-index in Elasticsearch via event
        kafkaTemplate.send("doctor.updated", String.valueOf(doctorId),
                Map.of("doctorId", doctorId, "action", "UPDATE"));

        return doctorMapper.toDetailResponse(doctor);
    }

    @Override
    @Cacheable(value = "doctor-profiles", key = "#doctorId")
    @Transactional(readOnly = true)
    public DoctorDetailResponse getById(Long doctorId) {
        return doctorMapper.toDetailResponse(getOrThrow(doctorId));
    }

    @Override
    @Transactional(readOnly = true)
    public DoctorDetailResponse getByUserId(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new DoctorNotFoundException("No doctor profile for user: " + userId));
        return doctorMapper.toDetailResponse(doctor);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DoctorSummaryResponse> listAll(Pageable pageable) {
        return doctorRepository.findAllByStatus(Doctor.DoctorStatus.ACTIVE, pageable)
                .map(doctorMapper::toSummaryResponse);
    }

    @Override
    @CacheEvict(value = "doctor-profiles", key = "#doctorId")
    public void updateRating(Long doctorId, double newRating, int totalReviews) {
        doctorRepository.updateRating(doctorId, newRating, totalReviews);
        log.info("Rating updated for doctor {}: {}", doctorId, newRating);
    }

    @Override
    @CacheEvict(value = "doctor-profiles", key = "#doctorId")
    public void approveDoctor(Long doctorId) {
        Doctor doctor = getOrThrow(doctorId);
        doctor.setStatus(Doctor.DoctorStatus.ACTIVE);
        doctorRepository.save(doctor);

        kafkaTemplate.send("doctor.approved", String.valueOf(doctorId),
                Map.of("doctorId", doctorId, "name", doctor.getName(), "email", doctor.getUserId()));
        log.info("Doctor approved: {}", doctorId);
    }

    @Override
    @CacheEvict(value = "doctor-profiles", key = "#doctorId")
    public void suspendDoctor(Long doctorId) {
        Doctor doctor = getOrThrow(doctorId);
        doctor.setStatus(Doctor.DoctorStatus.SUSPENDED);
        doctorRepository.save(doctor);
        log.info("Doctor suspended: {}", doctorId);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private Doctor getOrThrow(Long doctorId) {
        return doctorRepository.findById(doctorId)
                .orElseThrow(() -> new DoctorNotFoundException("Doctor not found: " + doctorId));
    }

    private void validateOwnership(Doctor doctor, Long requestingUserId) {
        if (!doctor.getUserId().equals(requestingUserId)) {
            throw new UnauthorizedException("You can only update your own profile");
        }
    }
}
