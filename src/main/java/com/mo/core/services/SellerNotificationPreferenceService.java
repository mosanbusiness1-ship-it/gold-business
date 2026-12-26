package com.mo.core.services;

import java.util.HashSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mo.auth.User;
import com.mo.core.dtos.usersDtos.SellerNotificationPreferenceDTO;
import com.mo.core.model.users.SellerNotificationPreference;
import com.mo.core.repositories.jpa.SellerNotificationPreferenceRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SellerNotificationPreferenceService {

    private final SellerNotificationPreferenceRepository repository;

    @Transactional(readOnly = true)
    public SellerNotificationPreferenceDTO get(Long userId) {
        return repository.findByUserId(userId)
                .map(this::toDto)
                .orElseGet(() -> SellerNotificationPreferenceDTO.builder()
                        .categories(new HashSet<>())
                        .subcategories(new HashSet<>())
                        .zones(new HashSet<>())
                        .build());
    }

    @Transactional
    public SellerNotificationPreferenceDTO update(User user, SellerNotificationPreferenceDTO request) {
        SellerNotificationPreference preference = repository.findByUserId(user.getId())
                .orElseGet(() -> SellerNotificationPreference.builder().user(user).build());

        preference.setCategories(request.getCategories() == null ? new HashSet<>() : normalizeCategories(request.getCategories()));
        preference.setSubcategories(request.getSubcategories() == null ? new HashSet<>() : normalize(request.getSubcategories()));
        preference.setZones(request.getZones() == null ? new HashSet<>() : normalize(request.getZones()));

        return toDto(repository.save(preference));
    }

    private java.util.Set<String> normalize(java.util.Set<String> values) {
        java.util.Set<String> normalized = new HashSet<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) normalized.add(normalizeKey(value));
        }
        return normalized;
    }

    private java.util.Set<String> normalizeCategories(java.util.Set<String> values) {
        java.util.Set<String> normalized = new HashSet<>();
        for (String value : values) {
            if (value == null || value.isBlank()) continue;
            String key = normalizeKey(value);
            normalized.add(switch (key) {
                case "mode", "vetement", "vetements", "vetement_femme", "chaussure", "chaussures", "clothing", "shoes" -> "fashion";
                case "electronique", "electroniques", "electrocique", "informatique", "telephonie", "telephone", "smartphone", "pc" -> "electronic";
                case "automobile", "voiture", "vehicule", "vehicules", "car", "cars" -> "vehicle";
                case "immobilier", "himobilier", "immobiliere", "immobilieres", "real_estate" -> "realestate";
                case "alimentation", "nourriture" -> "food";
                case "prestation", "prestations" -> "service";
                default -> key;
            });
        }
        return normalized;
    }

    private String normalizeKey(String value) {
        return java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_|_$", "");
    }

    private SellerNotificationPreferenceDTO toDto(SellerNotificationPreference preference) {
        return SellerNotificationPreferenceDTO.builder()
                .categories(new HashSet<>(preference.getCategories()))
                .subcategories(new HashSet<>(preference.getSubcategories()))
                .zones(new HashSet<>(preference.getZones()))
                .build();
    }
}
