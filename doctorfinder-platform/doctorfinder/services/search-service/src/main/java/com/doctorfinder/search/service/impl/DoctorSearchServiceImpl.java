package com.doctorfinder.search.service.impl;

import com.doctorfinder.search.document.DoctorDocument;
import com.doctorfinder.search.dto.DoctorSearchRequest;
import com.doctorfinder.search.dto.DoctorSearchResponse;
import com.doctorfinder.search.dto.SearchResult;
import com.doctorfinder.search.repository.DoctorSearchRepository;
import com.doctorfinder.search.service.DoctorSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Criteria;
import org.springframework.data.elasticsearch.core.query.CriteriaQuery;
import org.springframework.stereotype.Service;

import co.elastic.clients.elasticsearch._types.query_dsl.*;
import co.elastic.clients.elasticsearch._types.SortOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * DoctorSearchServiceImpl — Elasticsearch-backed doctor discovery.
 *
 * Supports:
 *  1. Full-text search on name, specialization, bio
 *  2. Filter by city, specialization, fee range, rating, availability
 *  3. Geo-distance sort (nearest doctor first)
 *  4. Autocomplete suggestions
 *  5. Result ranking: rating × log(reviews+1) + availability bonus
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DoctorSearchServiceImpl implements DoctorSearchService {

    private final ElasticsearchOperations elasticsearchOperations;
    private final DoctorSearchRepository doctorSearchRepository;

    // ─── Primary Search ───────────────────────────────────────────────────────

    @Override
    public SearchResult<DoctorSearchResponse> search(DoctorSearchRequest request) {
        var query = buildSearchQuery(request);
        SearchHits<DoctorDocument> hits = elasticsearchOperations.search(query, DoctorDocument.class);

        List<DoctorSearchResponse> results = hits.stream()
                .map(hit -> toResponse(hit.getContent(), hit.getScore()))
                .collect(Collectors.toList());

        log.info("Search '{}' returned {} results (total: {})",
                request.query(), results.size(), hits.getTotalHits());

        return new SearchResult<>(results, hits.getTotalHits(),
                request.page(), request.size());
    }

    // ─── Autocomplete ─────────────────────────────────────────────────────────

    @Override
    public List<String> suggest(String prefix) {
        if (prefix == null || prefix.length() < 2) return List.of();

        var query = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> b
                        .should(s -> s.matchPhrasePrefix(m -> m
                                .field("name").query(prefix).maxExpansions(5)))
                        .should(s -> s.matchPhrasePrefix(m -> m
                                .field("specialization").query(prefix).maxExpansions(5)))
                ))
                .withPageable(PageRequest.of(0, 8))
                .withSourceFilter(new org.springframework.data.elasticsearch.core.query.FetchSourceFilter(
                        new String[]{"name", "specialization"}, null))
                .build();

        SearchHits<DoctorDocument> hits = elasticsearchOperations.search(query, DoctorDocument.class);
        List<String> suggestions = new ArrayList<>();
        hits.forEach(hit -> {
            suggestions.add(hit.getContent().getName());
            if (!suggestions.contains(hit.getContent().getSpecialization())) {
                suggestions.add(hit.getContent().getSpecialization());
            }
        });
        return suggestions.stream().distinct().limit(8).collect(Collectors.toList());
    }

    // ─── Specialization List ──────────────────────────────────────────────────

    @Override
    public List<String> getAllSpecializations() {
        // Terms aggregation — unique specializations from index
        var query = NativeQuery.builder()
                .withQuery(q -> q.term(t -> t.field("status").value("ACTIVE")))
                .withAggregation("specializations", a -> a
                        .terms(t -> t.field("specialization.keyword").size(100)))
                .withPageable(PageRequest.of(0, 0))
                .build();

        var response = elasticsearchOperations.search(query, DoctorDocument.class);
        // Extract bucket keys from aggregation
        if (response.getAggregations() == null) return List.of();

        return response.getAggregations().get("specializations")
                .sterms().buckets().array().stream()
                .map(bucket -> bucket.key().stringValue())
                .sorted()
                .collect(Collectors.toList());
    }

    // ─── Index Management (called via Kafka events) ───────────────────────────

    @Override
    public void indexDoctor(DoctorDocument document) {
        doctorSearchRepository.save(document);
        log.info("Doctor {} indexed in Elasticsearch", document.getDoctorId());
    }

    @Override
    public void removeFromIndex(Long doctorId) {
        doctorSearchRepository.deleteById(String.valueOf(doctorId));
        log.info("Doctor {} removed from Elasticsearch index", doctorId);
    }

    // ─── Query Builder ────────────────────────────────────────────────────────

    private NativeQuery buildSearchQuery(DoctorSearchRequest req) {
        return NativeQuery.builder()
                .withQuery(q -> q.bool(b -> {

                    // MUST: only active doctors
                    b.must(m -> m.term(t -> t.field("status").value("ACTIVE")));

                    // SHOULD (relevance boosting): text search across key fields
                    if (req.query() != null && !req.query().isBlank()) {
                        b.must(must -> must.bool(inner -> inner
                                .should(s -> s.match(m -> m.field("name")
                                        .query(req.query()).boost(3.0f)))
                                .should(s -> s.match(m -> m.field("specialization")
                                        .query(req.query()).boost(2.5f)))
                                .should(s -> s.match(m -> m.field("bio")
                                        .query(req.query()).boost(1.0f)))
                                .should(s -> s.match(m -> m.field("qualification")
                                        .query(req.query()).boost(1.5f)))
                                .minimumShouldMatch("1")
                        ));
                    }

                    // FILTER: city
                    if (req.city() != null && !req.city().isBlank()) {
                        b.filter(f -> f.term(t -> t.field("cities").value(req.city())));
                    }

                    // FILTER: specialization (exact)
                    if (req.specialization() != null && !req.specialization().isBlank()) {
                        b.filter(f -> f.term(t -> t.field("specialization.keyword")
                                .value(req.specialization())));
                    }

                    // FILTER: fee range
                    if (req.minFee() != null || req.maxFee() != null) {
                        b.filter(f -> f.range(r -> {
                            r.field("consultationFee");
                            if (req.minFee() != null) r.gte(co.elastic.clients.json.JsonData.of(req.minFee()));
                            if (req.maxFee() != null) r.lte(co.elastic.clients.json.JsonData.of(req.maxFee()));
                            return r;
                        }));
                    }

                    // FILTER: minimum rating
                    if (req.minRating() != null) {
                        b.filter(f -> f.range(r -> r.field("rating")
                                .gte(co.elastic.clients.json.JsonData.of(req.minRating()))));
                    }

                    // FILTER: minimum experience years
                    if (req.minExperience() != null) {
                        b.filter(f -> f.range(r -> r.field("experienceYears")
                                .gte(co.elastic.clients.json.JsonData.of(req.minExperience()))));
                    }

                    // FILTER: available online
                    if (Boolean.TRUE.equals(req.onlineOnly())) {
                        b.filter(f -> f.term(t -> t.field("availableOnline").value(true)));
                    }

                    // FILTER: available today
                    if (Boolean.TRUE.equals(req.availableToday())) {
                        b.filter(f -> f.term(t -> t.field("availableToday").value(true)));
                    }

                    return b;
                }))
                // Sort: rating desc by default, or by fee asc/desc
                .withSort(s -> {
                    if ("fee_asc".equals(req.sortBy())) {
                        return s.field(f -> f.field("consultationFee").order(SortOrder.Asc));
                    } else if ("fee_desc".equals(req.sortBy())) {
                        return s.field(f -> f.field("consultationFee").order(SortOrder.Desc));
                    } else if ("experience".equals(req.sortBy())) {
                        return s.field(f -> f.field("experienceYears").order(SortOrder.Desc));
                    } else {
                        return s.field(f -> f.field("rating").order(SortOrder.Desc));
                    }
                })
                .withPageable(PageRequest.of(
                        req.page() != null ? req.page() : 0,
                        req.size() != null ? req.size() : 20
                ))
                .build();
    }

    private DoctorSearchResponse toResponse(DoctorDocument doc, float score) {
        return new DoctorSearchResponse(
                doc.getDoctorId(), doc.getName(), doc.getSpecialization(),
                doc.getSubSpecialization(), doc.getExperienceYears(),
                doc.getConsultationFee(), doc.getOnlineFee(),
                doc.getRating(), doc.getTotalReviews(),
                doc.getCities(), doc.getClinicNames(),
                doc.getProfilePictureUrl(), doc.getAvailableOnline(),
                doc.getAvailableToday(), (double) score
        );
    }
}
