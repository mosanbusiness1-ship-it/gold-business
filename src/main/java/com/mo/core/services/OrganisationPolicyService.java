package com.mo.core.services;

import com.mo.auth.User;
import com.mo.core.dtos.organisationsDtos.*;
import com.mo.core.model.needs.*;
import com.mo.core.model.organisations.*;
import com.mo.core.model.products.*;
import com.mo.core.repositories.jpa.*;
import com.mo.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrganisationPolicyService {
    private final OrganisationRepository organisationRepository;
    private final OrganisationLegalTermsRepository termsRepository;
    private final OrganisationLegalTermsAcceptanceRepository acceptanceRepository;
    private final OrganisationBenefitRepository benefitRepository;
    private final UserRepository userRepository;

    private Organisation getOrganisation(Long organisationId) {
        return organisationRepository.findById(organisationId)
                .orElseThrow(() -> new EntityNotFoundException("Organisation not found: " + organisationId));
    }

    @Transactional
    public OrganisationLegalTerms createTerms(Long organisationId, OrganisationLegalTermsRequest request) {
        Organisation organisation = getOrganisation(organisationId);
        OrganisationLegalTerms terms = OrganisationLegalTerms.builder()
                .organisation(organisation)
                .title(request.title())
                .content(request.content())
                .version(request.version() == null ? 1 : request.version())
                .required(request.required() == null || request.required())
                .enabled(request.enabled() == null || request.enabled())
                .build();
        return termsRepository.save(terms);
    }

    @Transactional
    public OrganisationLegalTerms updateTerms(Long organisationId, Long termsId, OrganisationLegalTermsRequest request) {
        OrganisationLegalTerms terms = termsRepository.findById(termsId)
                .orElseThrow(() -> new EntityNotFoundException("Organisation terms not found: " + termsId));
        if (!terms.getOrganisation().getId().equals(organisationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Terms do not belong to organisation");
        }

        boolean contentChanged = !terms.getTitle().equals(request.title())
                || !terms.getContent().equals(request.content());
        terms.setTitle(request.title());
        terms.setContent(request.content());

        int nextVersion;
        if (request.version() != null) {
            nextVersion = request.version();
            if (nextVersion <= terms.getVersion()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Terms version must be greater than the current version");
            }
        } else {
            nextVersion = contentChanged ? terms.getVersion() + 1 : terms.getVersion();
        }
        terms.setVersion(nextVersion);

        if (request.required() != null) terms.setRequired(request.required());
        if (request.enabled() != null) terms.setEnabled(request.enabled());
        return termsRepository.save(terms);
    }

    @Transactional
    public void deleteTerms(Long organisationId, Long termsId) {
        OrganisationLegalTerms terms = termsRepository.findById(termsId)
                .orElseThrow(() -> new EntityNotFoundException("Organisation terms not found: " + termsId));
        if (!terms.getOrganisation().getId().equals(organisationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Terms do not belong to organisation");
        }
        acceptanceRepository.deleteByTermsId(termsId);
        termsRepository.delete(terms);
    }

    public List<OrganisationLegalTerms> getTerms(Long organisationId) {
        getOrganisation(organisationId);
        return termsRepository.findByOrganisationIdAndEnabledTrue(organisationId);
    }

    @Transactional
    public OrganisationLegalTermsAcceptance acceptTerms(Long organisationId, Long termsId, Long userId) {
        OrganisationLegalTerms terms = termsRepository.findById(termsId)
                .orElseThrow(() -> new EntityNotFoundException("Organisation terms not found: " + termsId));
        if (!terms.getOrganisation().getId().equals(organisationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Terms do not belong to organisation");
        }
        if (!terms.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Terms are disabled");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));
        return acceptanceRepository.findByTermsIdAndUserIdAndAcceptedVersion(termsId, userId, terms.getVersion())
                .orElseGet(() -> acceptanceRepository.save(OrganisationLegalTermsAcceptance.builder()
                        .terms(terms)
                        .user(user)
                        .acceptedVersion(terms.getVersion())
                        .acceptedAt(LocalDateTime.now())
                        .build()));
    }

    public OrganisationLegalTermsStatus getTermsStatus(Long organisationId, Long userId) {
        getOrganisation(organisationId);
        List<OrganisationLegalTerms> requiredTerms = termsRepository
                .findByOrganisationIdAndEnabledTrue(organisationId).stream()
                .filter(OrganisationLegalTerms::isRequired)
                .toList();

        List<OrganisationLegalTerms> missingTerms = requiredTerms.stream()
                .filter(terms -> acceptanceRepository
                        .findByTermsIdAndUserIdAndAcceptedVersion(terms.getId(), userId, terms.getVersion())
                        .isEmpty())
                .toList();

        return new OrganisationLegalTermsStatus(missingTerms.isEmpty(), requiredTerms, missingTerms);
    }

    @Transactional
    public OrganisationLegalTermsStatus acceptRequiredTerms(Long organisationId, Long userId) {
        OrganisationLegalTermsStatus status = getTermsStatus(organisationId, userId);
        if (status.compliant()) {
            return status;
        }
        for (OrganisationLegalTerms terms : status.missing_terms()) {
            acceptTerms(organisationId, terms.getId(), userId);
        }
        return getTermsStatus(organisationId, userId);
    }

    public void ensureRequiredTermsAccepted(Long organisationId, Long userId) {
        OrganisationLegalTermsStatus status = getTermsStatus(organisationId, userId);
        if (!status.compliant()) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,
                    "Required organisation terms must be accepted before this action");
        }
    }

    @Transactional
    public OrganisationBenefit createBenefit(Long organisationId, OrganisationBenefitRequest request) {
        Organisation organisation = getOrganisation(organisationId);
        OrganisationBenefit benefit = OrganisationBenefit.builder()
                .organisation(organisation).name(request.name()).description(request.description())
                .audience(request.audience()).enabled(request.enabled() == null || request.enabled()).build();
        return benefitRepository.save(benefit);
    }

    @Transactional
    public OrganisationBenefit updateBenefit(Long organisationId, Long benefitId, OrganisationBenefitRequest request) {
        OrganisationBenefit benefit = benefitRepository.findById(benefitId)
                .orElseThrow(() -> new EntityNotFoundException("Organisation benefit not found: " + benefitId));
        if (!benefit.getOrganisation().getId().equals(organisationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Benefit does not belong to organisation");
        }
        benefit.setName(request.name());
        benefit.setDescription(request.description());
        benefit.setAudience(request.audience());
        if (request.enabled() != null) benefit.setEnabled(request.enabled());
        return benefitRepository.save(benefit);
    }

    @Transactional
    public void deleteBenefit(Long organisationId, Long benefitId) {
        OrganisationBenefit benefit = benefitRepository.findById(benefitId)
                .orElseThrow(() -> new EntityNotFoundException("Organisation benefit not found: " + benefitId));
        if (!benefit.getOrganisation().getId().equals(organisationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Benefit does not belong to organisation");
        }
        benefitRepository.delete(benefit);
    }

    public List<OrganisationBenefit> getBenefits(Long organisationId) {
        getOrganisation(organisationId);
        return benefitRepository.findByOrganisationIdAndEnabledTrue(organisationId);
    }

    @Transactional
    public Organisation updatePolicy(Long organisationId, OrganisationPolicyRequest request) {
        Organisation organisation = getOrganisation(organisationId);
        if (request.supportedProductTypes() != null) organisation.setSupportedProductTypes(new HashSet<>(request.supportedProductTypes()));
        if (request.supportedNeedTypes() != null) organisation.setSupportedNeedTypes(new HashSet<>(request.supportedNeedTypes()));
        if (request.supportedAuctionTypes() != null) organisation.setSupportedAuctionTypes(new HashSet<>(request.supportedAuctionTypes()));
        if (request.supportedVehicleTypes() != null) organisation.setSupportedVehicleTypes(new HashSet<>(request.supportedVehicleTypes()));
        if (request.supportedElectronicTypes() != null) organisation.setSupportedElectronicTypes(new HashSet<>(request.supportedElectronicTypes()));
        if (request.supportedFashionTypes() != null) organisation.setSupportedFashionTypes(new HashSet<>(request.supportedFashionTypes()));
        if (request.supportedFoodCategories() != null) organisation.setSupportedFoodCategories(new HashSet<>(request.supportedFoodCategories()));
        if (request.supportedRealEstateTypes() != null) organisation.setSupportedRealEstateTypes(new HashSet<>(request.supportedRealEstateTypes()));
        return organisationRepository.save(organisation);
    }

    public void validateProduct(Long organisationId, AbstractProduct product) {
        Organisation organisation = getOrganisation(organisationId);
        if (!organisation.getSupportedProductTypes().isEmpty() && !organisation.getSupportedProductTypes().contains(product.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product type not allowed in organisation");
        }
        if (product instanceof VehicleProduct vehicle && !organisation.getSupportedVehicleTypes().isEmpty() && !organisation.getSupportedVehicleTypes().contains(vehicle.getVehicleType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle subtype not allowed in organisation");
        }
        if (product instanceof ElectronicProduct electronic && !organisation.getSupportedElectronicTypes().isEmpty() && !organisation.getSupportedElectronicTypes().contains(electronic.getElectronicType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Electronic subtype not allowed in organisation");
        }
        if (product instanceof FashionProduct fashion && !organisation.getSupportedFashionTypes().isEmpty() && !organisation.getSupportedFashionTypes().contains(fashion.getFashionType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fashion subtype not allowed in organisation");
        }
        if (product instanceof FoodProduct food && !organisation.getSupportedFoodCategories().isEmpty() && !organisation.getSupportedFoodCategories().contains(food.getCategory())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Food subtype not allowed in organisation");
        }
        if (product instanceof RealEstateProduct realEstate && !organisation.getSupportedRealEstateTypes().isEmpty() && !organisation.getSupportedRealEstateTypes().contains(realEstate.getRealEstateType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Real estate subtype not allowed in organisation");
        }
    }

    public void validateNeed(Long organisationId, AbstractUserNeed need) {
        Organisation organisation = getOrganisation(organisationId);
        if (!organisation.getSupportedNeedTypes().isEmpty() && !organisation.getSupportedNeedTypes().contains(need.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Need type not allowed in organisation");
        }
        if (need instanceof VehicleNeed vehicle && !organisation.getSupportedVehicleTypes().isEmpty() && !organisation.getSupportedVehicleTypes().contains(vehicle.getVehicleType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle subtype not allowed in organisation");
        }
        if (need instanceof ElectronicNeed electronic && !organisation.getSupportedElectronicTypes().isEmpty() && !organisation.getSupportedElectronicTypes().contains(electronic.getElectronicType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Electronic subtype not allowed in organisation");
        }
        if (need instanceof FashionNeed fashion && !organisation.getSupportedFashionTypes().isEmpty() && !organisation.getSupportedFashionTypes().contains(fashion.getFashionType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fashion subtype not allowed in organisation");
        }
        if (need instanceof FoodNeed food && !organisation.getSupportedFoodCategories().isEmpty() && !organisation.getSupportedFoodCategories().contains(food.getFoodCategory())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Food subtype not allowed in organisation");
        }
        if (need instanceof RealEstateNeed realEstate && !organisation.getSupportedRealEstateTypes().isEmpty() && !organisation.getSupportedRealEstateTypes().contains(realEstate.getRealEstateType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Real estate subtype not allowed in organisation");
        }
    }

    public void validateAuction(Long organisationId, AbstractUserNeed need) {
        Organisation organisation = getOrganisation(organisationId);
        if (!organisation.getSupportedAuctionTypes().isEmpty() && !organisation.getSupportedAuctionTypes().contains(need.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Auction type not allowed in organisation");
        }
    }
}
