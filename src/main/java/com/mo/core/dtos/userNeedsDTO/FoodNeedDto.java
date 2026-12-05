package com.mo.core.dtos.userNeedsDTO;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mo.core.enums.FoodCategory;
import com.mo.core.enums.SizeSystem;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
/**
 * FoodNeedDto
 *
 * Purpose: DTO for food-related needs (perishable goods). Extends
 * `AbstractUserNeedDto` and includes attributes relevant to food items and
 * supplier responses.
 *
 * Notable fields:
 * - `mandatoryFields` (List<String>): seller-required fields.
 * - additional fields inherited or reused from fashion-like structure for now;
 *   treat `mandatoryFields` and `photoUrls` as primary hints for suppliers.
 *
 * Frontend guidance:
 * - Display expiry and freshness information when available (if backend adds it).
 */
public class FoodNeedDto extends AbstractUserNeedDto {

    @JsonProperty("mandatory_fields")
    private List<String> mandatoryFields = new ArrayList<>();

    @JsonProperty("food_category")
    private FoodCategory foodCategory;

    @JsonProperty("expiry_date")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime expiryDate;

    @JsonProperty("nutritional_info")
    private String nutritionalInfo;

    private Boolean organic;

    @JsonProperty("gluten_free")
    private Boolean glutenFree;

    private Double weight;

    @JsonProperty("dietary_restrictions")
    private List<String> dietaryRestrictions = new ArrayList<>();

    @JsonProperty("min_shelf_life_days")
    private Integer minShelfLifeDays;

    @JsonProperty("preferred_origin")
    private String preferredOrigin;

    @JsonProperty("delivery_temperature_required")
    private String deliveryTemperatureRequired;
}