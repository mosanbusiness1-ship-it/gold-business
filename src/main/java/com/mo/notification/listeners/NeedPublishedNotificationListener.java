package com.mo.notification.listeners;

import java.util.Locale;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.mo.core.dtos.NotificationData;
import com.mo.core.events.NeedPublishedEvent;
import com.mo.core.events.AuctionPublishedEvent;
import com.mo.core.model.needs.AbstractUserNeed;
import com.mo.core.model.needs.ElectronicNeed;
import com.mo.core.model.needs.FashionNeed;
import com.mo.core.model.needs.FoodNeed;
import com.mo.core.model.needs.RealEstateNeed;
import com.mo.core.model.needs.ServiceNeed;
import com.mo.core.model.needs.VehicleNeed;
import com.mo.core.model.users.SellerNotificationPreference;
import com.mo.core.repositories.jpa.SellerNotificationPreferenceRepository;
import com.mo.notification.services.NotificationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class NeedPublishedNotificationListener {

    private final SellerNotificationPreferenceRepository preferenceRepository;
    private final NotificationService notificationService;

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNeedPublished(NeedPublishedEvent event) {
        AbstractUserNeed need = event.getNeed();
        if (need == null || need.getType() == null) return;
        notifyMatchingSellers(need, null, "need_published");
    }

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAuctionPublished(AuctionPublishedEvent event) {
        if (event.getAuction() == null || event.getAuction().getNeed() == null) return;
        notifyMatchingSellers(event.getAuction().getNeed(), event.getAuction().getId(), "auction_published");
    }

    private void notifyMatchingSellers(AbstractUserNeed need, Long auctionId, String eventType) {
        String zone = normalize(extractZone(need));
        String category = toProductType(need).name().toLowerCase(Locale.ROOT);
        java.util.Set<String> needTerms = extractNeedTerms(need);

        if (zone.isBlank()) {
            log.debug("Skipping seller alerts for need {} because it has no target zone", need.getId());
            return;
        }

        for (SellerNotificationPreference preference : preferenceRepository.findAll()) {
                if (preference.getUser() == null || java.util.Objects.equals(
                    preference.getUser().getId(), need.getUser() == null ? null : need.getUser().getId())) continue;
            if (preference.getCategories().isEmpty() || preference.getZones().isEmpty()) continue;

            boolean categoryMatches = preference.getCategories().stream().map(this::normalize)
                .anyMatch(value -> categoryMatches(value, category));
            boolean subcategoryMatches = preference.getSubcategories().isEmpty()
                    || preference.getSubcategories().stream().map(this::normalize)
                        .anyMatch(configuredTerm -> termMatches(configuredTerm, needTerms));
            boolean zoneMatches = preference.getZones().stream().map(this::normalize)
                .anyMatch(configuredZone -> matchesLocation(zone, configuredZone));

            if (categoryMatches && subcategoryMatches && zoneMatches) {
                NotificationData data = buildData(need, preference, auctionId, eventType, zone);
                notificationService.notifyAllChannels(data);
            }
        }
    }

    private NotificationData buildData(AbstractUserNeed need, SellerNotificationPreference preference,
                                      Long auctionId, String eventType, String zone) {
        NotificationData data = new NotificationData();
        data.setUserName(preference.getUser().getFullName());
        data.setUserFullName(preference.getUser().getFullName());
        data.setUserEmail(preference.getUser().getEmail());
        data.setUserPhoneNumber(preference.getUser().getPhoneNumber());
        data.setUserLanguage(preference.getUser().getLanguage());
        data.setProductName(need.getName());
        data.setProductQuantity(need.getQuantity());
        data.setProductAmount(need.getMaxPrice());
        data.setProductCurrency(need.getCurrency());
        data.setNeedDescription(need.getDescription());
        data.setNeedId(need.getId());
        data.setEventType(eventType);
        data.setMatchType("seller_interest_match");
        data.setAuctionId(auctionId);
        data.setDetails(zone.isBlank() ? "" : zone);
        return data;
    }

    private java.util.Set<String> extractNeedTerms(AbstractUserNeed need) {
        java.util.Set<String> terms = new java.util.HashSet<>();
        terms.add(normalize(need.getType().name()));
        terms.add(normalize(need.getName()));
        terms.add(normalize(need.getDescription()));
        terms.add(normalize(extractSubcategory(need)));
        if (need instanceof FashionNeed fashion) {
            terms.add(normalize(fashion.getTargetGender()));
            if (fashion.getStyleTags() != null) {
                terms.addAll(fashion.getStyleTags().stream().map(this::normalize).toList());
            }
        }
        if (need instanceof ElectronicNeed electronic) {
            terms.add(normalize(electronic.getElectronicBrand()));
            terms.add(normalize(electronic.getElectronicModel()));
        }
        if (need instanceof VehicleNeed vehicle) {
            terms.add(normalize(vehicle.getMake()));
            terms.add(normalize(vehicle.getModel()));
        }
        if (need.getTechnicalSheet() != null) {
            need.getTechnicalSheet().values().stream().filter(java.util.Objects::nonNull)
                    .map(Object::toString).map(this::normalize).forEach(terms::add);
        }
        terms.remove("");
        return terms;
    }

    private boolean categoryMatches(String configured, String needCategory) {
        return configured.equals(needCategory) || switch (configured) {
            case "mode", "vetement", "vetements", "vetement_femme", "clothing", "shoes" -> "fashion".equals(needCategory);
            case "electronique", "electroniques", "electrocique", "informatique", "telephonie" -> "electronic".equals(needCategory);
            case "voiture", "automobile", "automobiles" -> "vehicle".equals(needCategory);
            case "immobilier" -> "realestate".equals(needCategory);
            case "nourriture", "alimentation" -> "food".equals(needCategory);
            default -> false;
        };
    }

    private boolean termMatches(String configured, java.util.Set<String> needTerms) {
        configured = canonicalTerm(configured);
        if (configured.contains("femme") || configured.contains("women")) {
            boolean femaleNeed = java.util.Set.of("femme", "women", "female", "woman")
                    .stream().anyMatch(value -> needTerms.stream().anyMatch(term -> containsToken(term, value)));
            String base = configured.replace("_femme", "").replace("_women", "");
            if (!femaleNeed) return false;
            return needTermsForConfiguredBase(base, needTerms);
        }
        String canonical = canonicalTerm(configured);
        return needTerms.stream().map(this::canonicalTerm)
                .anyMatch(term -> containsToken(term, canonical));
    }

    private boolean needTermsForConfiguredBase(String configured, java.util.Set<String> terms) {
        String canonical = canonicalTerm(configured);
        return terms.stream().map(this::canonicalTerm).anyMatch(term -> containsToken(term, canonical));
    }

    private String canonicalTerm(String term) {
        return switch (term) {
            case "telephone", "telephones", "smartphone", "smartphones" -> "phone";
            case "pc", "ordinateur", "ordinateurs", "laptop", "laptops" -> "computer";
            case "chaussure", "chaussures", "shoes" -> "shoe";
            case "vetement", "vetements" -> "clothing";
            case "immobilier" -> "realestate";
            default -> term;
        };
    }

    private boolean containsToken(String value, String token) {
        return !token.isBlank() && (value.equals(token) || value.startsWith(token + "_")
                || value.endsWith("_" + token) || value.contains("_" + token + "_"));
    }

    private boolean matchesLocation(String needZone, String configuredZone) {
        if (needZone.isBlank() || configuredZone.isBlank()) return false;
        return containsToken(needZone, configuredZone) || containsToken(configuredZone, needZone);
    }

    private com.mo.core.enums.ProductType toProductType(AbstractUserNeed need) {
        return switch (need.getType()) {
            case SERVICE -> com.mo.core.enums.ProductType.SERVICE;
            case VEHICLE -> com.mo.core.enums.ProductType.VEHICLE;
            case ELECTRONIC -> com.mo.core.enums.ProductType.ELECTRONIC;
            case FASHION -> com.mo.core.enums.ProductType.FASHION;
            case FOOD -> com.mo.core.enums.ProductType.FOOD;
            case REALESTATE -> com.mo.core.enums.ProductType.REALESTATE;
        };
    }

    private String extractSubcategory(AbstractUserNeed need) {
        if (need instanceof ElectronicNeed electronic && electronic.getElectronicType() != null)
            return electronic.getElectronicType().name();
        if (need instanceof FashionNeed fashion && fashion.getFashionType() != null)
            return fashion.getFashionType().name();
        if (need instanceof RealEstateNeed realEstate && realEstate.getRealEstateType() != null)
            return realEstate.getRealEstateType().name();
        if (need instanceof VehicleNeed vehicle && vehicle.getVehicleType() != null)
            return vehicle.getVehicleType().name();
        if (need instanceof FoodNeed food && food.getFoodCategory() != null)
            return food.getFoodCategory().name();
        if (need instanceof ServiceNeed service && service.getServiceProvider() != null)
            return service.getServiceProvider();
        return need.getType().name();
    }

    private String extractZone(AbstractUserNeed need) {
        if (need.getTargetCity() != null && !need.getTargetCity().isBlank()) return safe(need.getTargetCity());
        if (need instanceof RealEstateNeed realEstate)
            return safe(realEstate.getCity());
        if (need instanceof ServiceNeed service)
            return safe(service.getLocation());
        if (need.getTechnicalSheet() != null) {
            for (String key : new String[]{"city", "target_city", "location", "zone"}) {
                Object value = need.getTechnicalSheet().get(key);
                if (value != null) return value.toString().toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }

    private String safe(String value) {
        return normalize(value);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return "";
        return java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_|_$", "");
    }
}
