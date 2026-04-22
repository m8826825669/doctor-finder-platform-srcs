package com.doctorfinder.search.controller;

import com.doctorfinder.search.dto.DoctorSearchRequest;
import com.doctorfinder.search.dto.DoctorSearchResponse;
import com.doctorfinder.search.dto.SearchResult;
import com.doctorfinder.search.service.DoctorSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
@Tag(name = "Search", description = "Elasticsearch-powered doctor discovery")
public class SearchController {

    private final DoctorSearchService searchService;

    @GetMapping("/doctors")
    @Operation(summary = "Search doctors with filters (public)")
    public ResponseEntity<SearchResult<DoctorSearchResponse>> searchDoctors(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String specialization,
            @RequestParam(required = false) BigDecimal minFee,
            @RequestParam(required = false) BigDecimal maxFee,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) Integer minExperience,
            @RequestParam(required = false) Boolean onlineOnly,
            @RequestParam(required = false) Boolean availableToday,
            @RequestParam(defaultValue = "rating") String sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        DoctorSearchRequest request = new DoctorSearchRequest(
                q, city, specialization, minFee, maxFee,
                minRating, minExperience, onlineOnly, availableToday,
                sortBy, page, size
        );
        return ResponseEntity.ok(searchService.search(request));
    }

    @GetMapping("/suggestions")
    @Operation(summary = "Autocomplete suggestions for search bar")
    public ResponseEntity<List<String>> suggest(@RequestParam String q) {
        return ResponseEntity.ok(searchService.suggest(q));
    }

    @GetMapping("/specializations")
    @Operation(summary = "List all doctor specializations")
    public ResponseEntity<List<String>> specializations() {
        return ResponseEntity.ok(searchService.getAllSpecializations());
    }
}

// ─── DTOs ──────────────────────────────────────────────────────────────────────

// DoctorSearchRequest.java
class DoctorSearchRequest {
    public record DoctorSearchRequest(
            String query, String city, String specialization,
            java.math.BigDecimal minFee, java.math.BigDecimal maxFee,
            Double minRating, Integer minExperience,
            Boolean onlineOnly, Boolean availableToday,
            String sortBy, Integer page, Integer size
    ) {}
}

// DoctorSearchResponse.java
class DoctorSearchResponse {
    public record DoctorSearchResponse(
            Long doctorId, String name, String specialization, String subSpecialization,
            Integer experienceYears, java.math.BigDecimal consultationFee, java.math.BigDecimal onlineFee,
            Double rating, Integer totalReviews,
            java.util.List<String> cities, java.util.List<String> clinicNames,
            String profilePictureUrl, Boolean availableOnline, Boolean availableToday,
            Double relevanceScore
    ) {}
}

// SearchResult.java
class SearchResult {
    public record SearchResult<T>(
            java.util.List<T> results, long totalHits, int page, int size
    ) {
        public int totalPages() {
            return size > 0 ? (int) Math.ceil((double) totalHits / size) : 0;
        }
    }
}
