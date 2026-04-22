package com.doctorfinder.appointment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * DoctorServiceClient — Feign REST client for synchronous calls to doctor-service.
 *
 * SOLID (ISP): Only the slot operations needed by appointment-service are here.
 * SOLID (DIP): appointment-service depends on this interface, not HTTP details.
 */
@FeignClient(name = "doctor-service", url = "${services.doctor-service.url:http://localhost:8083}")
public interface DoctorServiceClient {

    @PatchMapping("/api/doctors/slots/{slotId}/lock")
    boolean lockSlot(@PathVariable Long slotId, @RequestParam Long appointmentId);

    @PatchMapping("/api/doctors/slots/{slotId}/release")
    void releaseSlot(@PathVariable Long slotId);

    @PatchMapping("/api/doctors/slots/{slotId}/confirm")
    void confirmSlot(@PathVariable Long slotId, @RequestParam Long appointmentId);
}
