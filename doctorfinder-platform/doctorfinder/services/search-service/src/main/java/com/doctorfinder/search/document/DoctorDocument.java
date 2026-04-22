package com.doctorfinder.search.document;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DoctorDocument — Elasticsearch index mapping for doctor search.
 *
 * Indexed fields optimized for:
 *  - Full-text search on name, specialization, bio
 *  - Geo-distance queries (location-based search)
 *  - Range filters (fee, rating, experience)
 *  - Keyword filters (city, specialization exact match)
 */
@Document(indexName = "doctors")
@Setting(settingPath = "elasticsearch/doctor-index-settings.json")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DoctorDocument {

    @Id
    private String id;           // = doctorId from doctor-service

    @Field(type = FieldType.Long)
    private Long doctorId;

    @Field(type = FieldType.Long)
    private Long userId;

    @MultiField(
        mainField  = @Field(type = FieldType.Text, analyzer = "standard"),
        otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword)
    )
    private String name;

    @MultiField(
        mainField  = @Field(type = FieldType.Text, analyzer = "standard"),
        otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword)
    )
    private String specialization;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String subSpecialization;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String bio;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String qualification;

    @Field(type = FieldType.Integer)
    private Integer experienceYears;

    @Field(type = FieldType.Double)
    private BigDecimal consultationFee;

    @Field(type = FieldType.Double)
    private BigDecimal onlineFee;

    @Field(type = FieldType.Double)
    private Double rating;

    @Field(type = FieldType.Integer)
    private Integer totalReviews;

    @Field(type = FieldType.Keyword)
    private String status;       // ACTIVE only indexed

    @Field(type = FieldType.Keyword)
    private String profilePictureUrl;

    // Location (Geo-point for "near me" search)
    @GeoPointField
    private GeoPoint location;

    // Clinic info (denormalized for search)
    @Field(type = FieldType.Keyword)
    private List<String> cities;

    @Field(type = FieldType.Keyword)
    private List<String> clinicNames;

    @Field(type = FieldType.Keyword)
    private List<String> languages;

    @Field(type = FieldType.Boolean)
    private Boolean availableOnline;

    @Field(type = FieldType.Boolean)
    private Boolean availableToday;

    @Field(type = FieldType.Date)
    private LocalDateTime lastUpdated;

    // ─── GeoPoint ─────────────────────────────────────────────────────────────

    public record GeoPoint(double lat, double lon) {}
}
