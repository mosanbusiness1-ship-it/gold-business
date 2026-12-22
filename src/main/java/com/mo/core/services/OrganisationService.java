package com.mo.core.services;
import com.mo.auth.JwtService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.transaction.annotation.Transactional;

import com.mo.auth.User;
// removed unused import JwtException
import com.mo.core.dtos.OrganisationSearchCriteria;
import com.mo.core.dtos.ProductFilter;
import com.mo.core.dtos.organisationsDtos.CreateOrganisationDTO;
// removed unused import OrganisationDTO
import com.mo.core.dtos.organisationsDtos.OrganisationStats;
import com.mo.core.dtos.organisationsDtos.OrganisationReviewDTO;
import com.mo.core.dtos.organisationsDtos.GuaranteePolicyDTO;
import com.mo.core.dtos.organisationsDtos.CommissionConfigDTO;
import com.mo.core.dtos.organisationsDtos.OrganisationProductMetaDTO;
import com.mo.core.dtos.organisationsDtos.OrganisationCertifierDTO;
import com.mo.core.enums.MemberStatus;
import com.mo.core.enums.MemberType;
import com.mo.core.enums.OrganisationStatus;
import com.mo.core.enums.CommissionMode;
import com.mo.core.enums.InvitationStatus;
import com.mo.core.enums.ProductApprovalStatus;
import com.mo.core.enums.OrganisationReviewStatus;
import com.mo.core.exceptions.OrganisationNotFoundException;
import com.mo.core.model.needs.AbstractUserNeed;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.model.organisations.OrganisationProductReview;
import com.mo.core.model.organisations.OrganisationReview;
import com.mo.core.model.organisations.OrganisationMember;
import com.mo.core.model.organisations.OrganisationMemberId;
import com.mo.core.model.organisations.OrganisationInvitation;
import com.mo.core.model.organisations.OrganisationProductMeta;
import com.mo.core.model.organisations.OrganisationRatingSummary;
import com.mo.core.model.organisations.GuaranteePolicy;
import com.mo.core.model.organisations.CommissionTransaction;
import com.mo.core.model.products.AbstractProduct;
import com.mo.core.model.products.ElectronicProduct;
import com.mo.core.model.products.FashionProduct;
import com.mo.core.model.products.FoodProduct;
import com.mo.core.model.products.RealEstateProduct;
import com.mo.core.model.products.ServiceProduct;
import com.mo.core.model.products.VehicleProduct;
import com.mo.core.repositories.jpa.OrganisationMemberRepository;
import com.mo.core.repositories.jpa.OrganisationRepository;
import com.mo.core.repositories.jpa.AuctionRepository;
import com.mo.core.repositories.jpa.OrganisationProductReviewRepository;
import com.mo.core.repositories.jpa.OrganisationProductMetaRepository;
import com.mo.core.repositories.jpa.OrganisationRatingSummaryRepository;
import com.mo.core.repositories.jpa.OrganisationReviewRepository;
import com.mo.core.repositories.jpa.GuaranteePolicyRepository;
import com.mo.core.repositories.jpa.OrganisationInvitationRepository;
import com.mo.core.repositories.jpa.CommissionTransactionRepository;
import com.mo.core.repositories.jpa.ProductRepository;
import com.mo.core.kafka.OrganisationValidationProducer;
import com.mo.core.events.OrganisationProductValidationEvent;
import com.mo.mappers.organisationMappers.CreateOrganisationMapper;
import com.mo.mappers.productsMappers.*;
import com.mo.repositories.UserRepository;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import jakarta.persistence.EntityNotFoundException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
// removed unused Collectors import
import java.util.ArrayList;

import com.mo.core.model.needs.VehicleNeed;
import com.mo.core.model.needs.ElectronicNeed;
import com.mo.core.model.needs.FashionNeed;
import com.mo.core.model.needs.FoodNeed;
import com.mo.core.model.needs.RealEstateNeed;

@Service
@Transactional
public class OrganisationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OrganisationService.class);

    private final OrganisationRepository organisationRepository;
    private final OrganisationMemberRepository organisationMemberRepository;
    private final OrganisationProductReviewRepository productReviewRepository;
    private final OrganisationProductMetaRepository productMetaRepository;
    private final OrganisationRatingSummaryRepository ratingSummaryRepository;
    private final OrganisationReviewRepository organisationReviewRepository;
    private final GuaranteePolicyRepository guaranteePolicyRepository;
    private final OrganisationInvitationRepository invitationRepository;
    private final com.mo.core.repositories.jpa.GuaranteeClaimRepository guaranteeClaimRepository;
    private final CommissionTransactionRepository commissionTransactionRepository;
    private final com.mo.core.repositories.jpa.EscrowTransactionRepository escrowTransactionRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final AuctionRepository auctionRepository;

    private final CreateOrganisationMapper organisationMapper;
    private final VehicleProductMapper vehicleMapper;
    private final FashionProductMapper fashionMapper;
    private final ElectronicProductMapper electronicMapper;
    private final RealEstateProductMapper realEstateMapper;
    private final ServiceProductMapper serviceMapper;
    private final FoodProductMapper foodMapper;
    private final JwtService jwtService;
    private final OrganisationValidationProducer validationProducer;
    private final com.mo.core.kafka.PaymentProducer paymentProducer;

    @org.springframework.beans.factory.annotation.Autowired
    public OrganisationService(OrganisationRepository organisationRepository, 
                             UserRepository userRepository,
                             ProductRepository productRepository,
                             CreateOrganisationMapper organisationMapper, 
                             ElectronicProductMapper electronicMapper, 
                             FashionProductMapper fashionMapper, 
                             VehicleProductMapper vehicleMapper,
                             FoodProductMapper foodMapper,
                             RealEstateProductMapper realEstateMapper,
                             ServiceProductMapper serviceMapper,
                             JwtService jwtService,
                             OrganisationMemberRepository organisationMemberRepository,
                             OrganisationProductReviewRepository productReviewRepository,
                             OrganisationProductMetaRepository productMetaRepository,
                             OrganisationRatingSummaryRepository ratingSummaryRepository,
                             OrganisationReviewRepository organisationReviewRepository,
                             GuaranteePolicyRepository guaranteePolicyRepository,
                             OrganisationInvitationRepository invitationRepository,
                             CommissionTransactionRepository commissionTransactionRepository,
                             OrganisationValidationProducer validationProducer,
                             com.mo.core.kafka.PaymentProducer paymentProducer,
                             com.mo.core.repositories.jpa.GuaranteeClaimRepository guaranteeClaimRepository,
                             com.mo.core.repositories.jpa.EscrowTransactionRepository escrowTransactionRepository,
                             AuctionRepository auctionRepository) {
        this.organisationRepository = organisationRepository;
		this.organisationMemberRepository = organisationMemberRepository;
        this.productReviewRepository = productReviewRepository;
        this.productMetaRepository = productMetaRepository;
        this.ratingSummaryRepository = ratingSummaryRepository;
        this.organisationReviewRepository = organisationReviewRepository;
        this.guaranteePolicyRepository = guaranteePolicyRepository;
        this.invitationRepository = invitationRepository;
        this.guaranteeClaimRepository = guaranteeClaimRepository;
        this.commissionTransactionRepository = commissionTransactionRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.organisationMapper = organisationMapper;
        this.fashionMapper = fashionMapper;
        this.electronicMapper = electronicMapper;
        this.vehicleMapper = vehicleMapper;
        this.foodMapper = foodMapper;
        this.realEstateMapper = realEstateMapper;
        this.serviceMapper = serviceMapper;
        this.jwtService = jwtService;
        this.validationProducer = validationProducer;
        this.paymentProducer = paymentProducer;
        this.escrowTransactionRepository = escrowTransactionRepository;
        this.auctionRepository = auctionRepository;
    }

    /**
     * Backwards-compatible constructor used by some tests that don't provide GuaranteeClaimRepository.
     */
    public OrganisationService(OrganisationRepository organisationRepository, 
                              UserRepository userRepository,
                              ProductRepository productRepository,
                              CreateOrganisationMapper organisationMapper, 
                              ElectronicProductMapper electronicMapper, 
                              FashionProductMapper fashionMapper, 
                              VehicleProductMapper vehicleMapper,
                              FoodProductMapper foodProductMapper,
                              RealEstateProductMapper realEstateMapper,
                              ServiceProductMapper serviceMapper,
                              JwtService jwtService,
                              OrganisationMemberRepository organisationMemberRepository,
                              OrganisationProductReviewRepository productReviewRepository,
                              OrganisationProductMetaRepository productMetaRepository,
                              OrganisationRatingSummaryRepository ratingSummaryRepository,
                              OrganisationReviewRepository organisationReviewRepository,
                              GuaranteePolicyRepository guaranteePolicyRepository,
                              CommissionTransactionRepository commissionTransactionRepository,
                              OrganisationValidationProducer validationProducer,
                              com.mo.core.repositories.jpa.EscrowTransactionRepository escrowTransactionRepository) {
        this(organisationRepository, userRepository, productRepository, organisationMapper, electronicMapper, fashionMapper, vehicleMapper, foodProductMapper, realEstateMapper, serviceMapper, jwtService, organisationMemberRepository, productReviewRepository, productMetaRepository, ratingSummaryRepository, organisationReviewRepository, guaranteePolicyRepository, null, commissionTransactionRepository, validationProducer, null, null, escrowTransactionRepository, null);
    }

        // Use the injected OrganisationMapper instance
    public Organisation createOrganisation(CreateOrganisationDTO createOrganisationDTO) {
        User owner = userRepository.findById(createOrganisationDTO.getOwnerId())
            .orElseThrow(() -> new EntityNotFoundException("User not found with id: " + createOrganisationDTO.getOwnerId()));
        Organisation organisation = organisationMapper.toEntity(createOrganisationDTO);
        organisation.setOwner(owner);
        organisation.setCreatedAt(LocalDateTime.now());
        
        if (organisation.getParent() != null && !organisationRepository.existsById(organisation.getParent().getId())) {
            throw new IllegalArgumentException("Parent organisation does not exist");
        }
        
        Organisation savedOrganisation = organisationRepository.save(organisation);
        
        // Ajouter automatiquement le propriétaire comme membre avec le rôle OWNER
        OrganisationMemberId memberId = new OrganisationMemberId(savedOrganisation.getId(), owner.getId());
        OrganisationMember ownerMember = OrganisationMember.builder()
            .id(memberId)
            .organisation(savedOrganisation)
            .user(owner)
            .type(MemberType.OWNER)
            .roles(java.util.Collections.emptySet())
            .status(MemberStatus.ACTIVE)
            .joinedAt(LocalDateTime.now())
            .modifiedAt(LocalDateTime.now())
            .build();
        organisationMemberRepository.save(ownerMember);
        
        return savedOrganisation;
    }
    
    public Organisation save(Organisation organisation) {
    	return organisationRepository.save(organisation);
    }

    @Transactional(readOnly = true)
    public Optional<Organisation> getOrganisationById(Long id) {
        return organisationRepository.findWithChildrenAndProductsById(id);
    }

    @Transactional(readOnly = true)
    public List<Organisation> getAllOrganisations() {
        List<Organisation> organisations = organisationRepository.findAll();

        return organisations;
    }

    public boolean isOwner(Long userId, Long organisationId) {
        return organisationRepository.existsByIdAndOwnerId(organisationId, userId);
    }

    public boolean isAdmin(Long userId, Long organisationId) {
        return organisationMemberRepository.existsByOrganisationIdAndUserIdAndType(organisationId, userId, MemberType.ADMIN);
    }

    @Transactional(readOnly = true)
    public Page<Organisation> getVerifiedOrganisations(int page, int size) {
        log.info("getVerifiedOrganisations called: page={}, size={}", page, size);
        try {
            Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
            Page<Organisation> result = organisationRepository.findByVerifiedTrue(pageable);
            log.info("getVerifiedOrganisations success: totalElements={}, totalPages={}",
                    result.getTotalElements(), result.getTotalPages());
            return result;
        } catch (Exception ex) {
            log.error("getVerifiedOrganisations failed: page={}, size={}", page, size, ex);
            throw ex;
        }
    }

   
    public Organisation findByToken(String token) {
        return organisationRepository.findByJoinToken(token)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation introuvable avec ce token"));
    }



    public Organisation updateOrganisation(Long id, Organisation organisationDetails) {
        Organisation organisation = organisationRepository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found with id: " + id));

        if (organisationDetails.getName() != null && !organisationDetails.getName().isBlank()) {
            organisation.setName(organisationDetails.getName());
        }
        if (organisationDetails.getType() != null) {
            organisation.setType(organisationDetails.getType());
        }
        if (organisationDetails.getCategory() != null && !organisationDetails.getCategory().isBlank()) {
            organisation.setCategory(organisationDetails.getCategory());
        }
        if (organisationDetails.getPhoneNumber() != null) {
            String phoneNumber = organisationDetails.getPhoneNumber().trim();
            if (!phoneNumber.isBlank() && !phoneNumber.matches("\\+?[0-9]{7,15}")) {
                throw new IllegalArgumentException("Phone number format invalid");
            }
            organisation.setPhoneNumber(phoneNumber.isBlank() ? null : phoneNumber);
        }
        if (organisationDetails.getLogoUrl() != null) {
            organisation.setLogoUrl(organisationDetails.getLogoUrl().isBlank() ? null : organisationDetails.getLogoUrl());
        }
        if (organisationDetails.getVisibility() != null) {
            organisation.setVisibility(organisationDetails.getVisibility());
        }
        organisation.setUpdatedAt(LocalDateTime.now());

        return organisationRepository.save(organisation);
    }

    public void deleteOrganisation(Long id) {
        Organisation organisation = organisationRepository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found with id: " + id));
        
        if (!organisation.getChildren().isEmpty()) {
            throw new IllegalStateException("Cannot delete organisation with children. Delete children first.");
        }
        
        organisationRepository.delete(organisation);
    }

    // HIERARCHY MANAGEMENT
    @Transactional(readOnly = true)
    public List<Organisation> getFullHierarchy(Long organisationId) {
        return organisationRepository.findFullHierarchy(organisationId);
    }

    @Transactional(readOnly = true)
    public List<Organisation> getRootOrganisations() {
        return organisationRepository.findRootOrganisations();
    }

    public Organisation changeParent(Long organisationId, Long newParentId) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
        
        if (newParentId == null) {
            organisation.setParent(null);
        } else {
            Organisation newParent = organisationRepository.findById(newParentId)
                .orElseThrow(() -> new EntityNotFoundException("Parent organisation not found"));
            
            if (organisation.getId().equals(newParent.getId())) {
                throw new IllegalArgumentException("Organisation cannot be its own parent");
            }
            
            organisation.setParent(newParent);
        }
        
        return organisationRepository.save(organisation);
    }

    // PRODUCT MANAGEMENT
    public Organisation addProductToOrganisation(Long organisationId, Long productId, Long currentUserId) {
        if (currentUserId == null) {
            throw new AccessDeniedException("Authentication required to attach a product to an organisation");
        }

        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        AbstractProduct product = productRepository.findById(productId)
            .orElseThrow(() -> new EntityNotFoundException("Product not found"));

        validateProductPolicy(organisation, product);

        if (organisation.getProducts().stream().anyMatch(p -> p.getId().equals(productId))) {
            throw new IllegalStateException("Product already exists in organisation");
        }

        User productOwner = product.getOwner();
        boolean isProductOwner = productOwner != null && productOwner.getId().equals(currentUserId);
        boolean isOrgAdminOrOwner = organisationMemberRepository.existsByOrganisationIdAndUserIdAndType(organisationId, currentUserId, MemberType.ADMIN)
            || organisationMemberRepository.existsByOrganisationIdAndUserIdAndType(organisationId, currentUserId, MemberType.OWNER);

        if (!isProductOwner && !isOrgAdminOrOwner) {
            throw new AccessDeniedException("You are not allowed to attach this product to the organisation");
        }

        organisation.getProducts().add(product);
        return organisationRepository.save(organisation);
    }

    public OrganisationProductReview assignOrganisationProductScore(
            Long organisationId,
            Long productId,
            int score,
            String comment,
            Long moderatorId) {

        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        AbstractProduct product = productRepository.findById(productId)
            .orElseThrow(() -> new EntityNotFoundException("Product not found"));

        boolean containsProduct = organisation.getProducts().stream()
            .anyMatch(p -> p.getId().equals(productId));

        if (!containsProduct) {
            throw new IllegalStateException("Product is not part of this organisation");
        }

        productReviewRepository.findByIdOrganisationIdAndIdProductId(organisationId, productId)
            .ifPresent(review -> {
                throw new IllegalStateException("Organisation score is already assigned and immutable");
            });

        OrganisationProductReview review = OrganisationProductReview.builder()
            .id(new com.mo.core.model.organisations.OrganisationProductReviewId(organisationId, productId))
            .organisation(organisation)
            .product(product)
            .orgScore(score)
            .comment(comment)
            .moderator(userRepository.findById(moderatorId)
                .orElseThrow(() -> new EntityNotFoundException("Moderator not found")))
            .build();

        OrganisationProductReview saved = productReviewRepository.save(review);

        // Upsert product meta
        var metaOpt = productMetaRepository.findByIdOrganisationIdAndIdProductId(organisationId, productId);
        OrganisationProductMeta meta = metaOpt.orElseGet(() -> OrganisationProductMeta.builder()
            .id(new com.mo.core.model.organisations.OrganisationProductMetaId(organisationId, productId))
            .organisation(organisation)
            .product(product)
            .build());

        meta.setOrgScore(score);
        productMetaRepository.save(meta);

        // Recompute organisation rating summary (average org score)
        var reviews = productReviewRepository.findByOrganisationId(organisationId);
        double avg = reviews.stream().mapToInt(OrganisationProductReview::getOrgScore).average().orElse(0.0);
        int count = reviews.size();

        OrganisationRatingSummary summary = ratingSummaryRepository.findById(organisationId)
            .orElseGet(() -> OrganisationRatingSummary.builder()
                .organisationId(organisationId)
                .organisation(organisation)
                .build());

        summary.setAverageOrgScore(avg);
        summary.setTotalProductsScored(count);
        ratingSummaryRepository.save(summary);

        return saved;
    }

    @Transactional(readOnly = true)
    public OrganisationProductReview getOrganisationProductReview(Long organisationId, Long productId) {
        return productReviewRepository.findByIdOrganisationIdAndIdProductId(organisationId, productId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation review not found"));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOrganisationRatingSummary(Long organisationId) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        OrganisationRatingSummary summary = ratingSummaryRepository.findById(organisationId)
            .orElseGet(() -> OrganisationRatingSummary.builder()
                .organisationId(organisationId)
                .organisation(organisation)
                .build());

        List<OrganisationReview> reviews = organisationReviewRepository.findByOrganisationId(organisationId);
        double averageCustomerScore = reviews.stream()
            .mapToInt(OrganisationReview::getRating)
            .average()
            .orElse(0.0);

        List<OrganisationProductReview> organisationProductReviews = productReviewRepository.findByOrganisationId(organisationId);
        double averageOrgScore = organisationProductReviews.stream()
            .mapToInt(OrganisationProductReview::getOrgScore)
            .average()
            .orElse(0.0);

        int totalProductsScored = organisationProductReviews.size();
        int totalCustomerReviews = reviews.size();
        int verifiedPurchaseReviews = (int) reviews.stream().filter(OrganisationReview::isVerifiedPurchase).count();

        summary.setAverageCustomerScore(averageCustomerScore);
        summary.setAverageOrgScore(averageOrgScore);
        summary.setTotalProductsScored(totalProductsScored);
        summary.setTotalCustomerReviews(totalCustomerReviews);
        summary.setVerifiedPurchaseReviews(verifiedPurchaseReviews);
        ratingSummaryRepository.save(summary);

        return Map.of(
            "organisationId", organisationId,
            "averageCustomerScore", averageCustomerScore,
            "averageOrgScore", averageOrgScore,
            "totalProductsScored", totalProductsScored,
            "totalCustomerReviews", totalCustomerReviews,
            "verifiedPurchaseReviews", verifiedPurchaseReviews
        );
    }

    public Organisation removeProductFromOrganisation(Long organisationId, Long productId) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
        
        boolean removed = organisation.getProducts().removeIf(p -> p.getId().equals(productId));
        
        if (!removed) {
            throw new IllegalStateException("Product not found in organisation");
        }

        productMetaRepository.findByIdOrganisationIdAndIdProductId(organisationId, productId)
            .filter(OrganisationProductMeta::isCertified)
            .ifPresent(meta -> {
                meta.setCertified(false);
                productMetaRepository.save(meta);
                productRepository.findById(productId).ifPresent(product -> {
                    product.setCertified(productMetaRepository.existsByIdProductIdAndCertifiedTrue(productId));
                    productRepository.save(product);
                });
            });
        
        return organisationRepository.save(organisation);
    }

    public Organisation removeNeedFromOrganisation(Long organisationId, Long needId) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        AbstractUserNeed need = organisation.getNeeds().stream()
            .filter(item -> item.getId().equals(needId))
            .findFirst()
            .orElseThrow(() -> new EntityNotFoundException("Need not found in organisation"));

        organisation.removeNeed(need);
        return organisationRepository.save(organisation);
    }

    @Transactional(readOnly = true)
    public List<AbstractProduct> getProductsByOrganisation(Long organisationId, ProductFilter filter) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
        
        if (filter.getMinPrice() != null && filter.getType() != null) {
            return organisationRepository.findProductsByOrgAndTypeAndMinPrice(
                organisationId, 
                filter.getType(), 
                filter.getMinPrice()
            );
        } else if (filter.getMinPrice() != null) {
            return organisationRepository.findProductsByOrgAndMinPrice(organisationId, filter.getMinPrice());
        } else if (filter.getType() != null) {
            return organisationRepository.findProductsByOrgAndType(organisationId, filter.getType());
        }
        
        return new ArrayList<>(organisation.getProducts());
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.mo.core.model.organisations.OrganisationReview> getOrganisationReviews(
            Long organisationId,
            boolean verifiedOnly,
            int page,
            int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("createdAt").descending());
        if (verifiedOnly) {
            return organisationReviewRepository.findVerifiedByOrganisationId(organisationId, pageable);
        }
        return organisationReviewRepository.findByOrganisationId(organisationId, pageable);
    }

    // Map OrganisationReview -> OrganisationReviewDTO for pagination responses
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.mo.core.dtos.organisationsDtos.OrganisationReviewDTO> getOrganisationReviewDtos(
            Long organisationId,
            boolean verifiedOnly,
            int page,
            int size) {

        var pageEntity = getOrganisationReviews(organisationId, verifiedOnly, page, size);

        return pageEntity.map(r -> com.mo.core.dtos.organisationsDtos.OrganisationReviewDTO.builder()
                .id(r.getId())
                .organisationId(r.getOrganisation() != null ? r.getOrganisation().getId() : null)
                .reviewerId(r.getReviewer() != null ? r.getReviewer().getId() : null)
                .rating(r.getRating())
                .title(r.getTitle())
                .comment(r.getComment())
                .isVerifiedPurchase(r.isVerifiedPurchase())
                .status(r.getStatus() != null ? r.getStatus().name() : null)
                .createdAt(r.getCreatedAt())
                .build());
    }

    public Object mapProductToDto(AbstractProduct product) {
        return switch (product.getType()) {
            case VEHICLE -> vehicleMapper.toDto((VehicleProduct) product);
            case FASHION -> fashionMapper.toDto((FashionProduct) product);
            case ELECTRONIC -> electronicMapper.toDto((ElectronicProduct) product);
            case FOOD -> foodMapper.toDto((FoodProduct) product);
            case REALESTATE-> realEstateMapper.toDto((RealEstateProduct) product);
            case SERVICE -> serviceMapper.toDto((ServiceProduct) product);
        };
    }



    // SEARCH AND FILTER
    @Transactional(readOnly = true)
    public List<Organisation> searchOrganisations(OrganisationSearchCriteria criteria) {
        return organisationRepository.searchOrganisations(
            criteria.getName(),
            criteria.getType(),
            criteria.getMinProductCount()
        );
    }

    // BULK OPERATIONS
    public int transferOwnership(Long fromUserId, Long toUserId) {
        if (!userRepository.existsById(toUserId)) {
            throw new EntityNotFoundException("Target user not found");
        }
        
        return organisationRepository.transferOwnership(fromUserId, toUserId);
    }

    // STATISTICS
    @Transactional(readOnly = true)
    public OrganisationStats getOrganisationStats(Long organisationId) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new OrganisationNotFoundException(organisationId));

        long productCount = Optional.ofNullable(organisation.getProducts())
            .map(p -> (long) p.size()).orElse(0L);

        long memberCount = Optional.ofNullable(organisation.getMemberships())
            .map(m -> (long) m.size()).orElse(0L);

        long childCount = Optional.ofNullable(organisation.getChildren())
            .map(c -> (long) c.size()).orElse(0L);

      

        LocalDateTime lastActivity = organisation.getMemberships().stream()
            .map(OrganisationMember::getModifiedAt)
            .max(LocalDateTime::compareTo)
            .orElse(organisation.getCreatedAt());

        return OrganisationStats.builder()
            .totalProducts(productCount)
            .activeMembers(memberCount)
            .childOrganisations(childCount)
            .lastActivityDate(lastActivity)
            .build();
    }
    
    
    
   public String generateInvitationToken(Long organisationId, Long currentUserId, String invitedEmail) {
       return generateInvitationToken(organisationId, currentUserId, invitedEmail, MemberType.FULL_MEMBER);
   }

   public String generateInvitationToken(Long organisationId, Long currentUserId, String invitedEmail, MemberType role) {
       if (invitedEmail == null || invitedEmail.isBlank()) {
           throw new IllegalArgumentException("L'email invité est requis.");
       }
       MemberType resolvedRole = role != null ? role : MemberType.FULL_MEMBER;
       log.info("Invitation creation requested: orgId={}, inviterUserId={}, invitedEmail={}, role={}", organisationId, currentUserId, invitedEmail, resolvedRole);
       
       // Enregistrer l'invitation en base de données
       Organisation organisation = organisationRepository.findById(organisationId)
           .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
       User inviter = userRepository.findById(currentUserId)
           .orElseThrow(() -> new EntityNotFoundException("User not found"));
       
       // Vérifier s'il existe déjà une invitation PENDING ou ACCEPTED pour cet email dans cette org
       List<OrganisationInvitation> existingInvitations = invitationRepository.findByOrganisationIdAndInvitedEmail(organisationId, invitedEmail);
       log.info("Invitation duplicate check: orgId={}, invitedEmail={}, existingCount={}", organisationId, invitedEmail, existingInvitations.size());
       for (OrganisationInvitation existing : existingInvitations) {
           log.info("Existing invitation found: invitationId={}, status={}, invitedEmail={}, orgId={}", existing.getId(), existing.getStatus(), existing.getInvitedEmail(), existing.getOrganisation().getId());
           if (existing.getStatus() == InvitationStatus.PENDING || existing.getStatus() == InvitationStatus.ACCEPTED) {
               if (existing.getStatus() == InvitationStatus.ACCEPTED) {
                   throw new IllegalArgumentException("Cet utilisateur est déjà membre de cette organisation.");
               } else {
                   throw new IllegalArgumentException("Une invitation est déjà en attente pour cet utilisateur dans cette organisation.");
               }
           }
       }
       
       LocalDateTime expiresAt = LocalDateTime.now().plus(Duration.ofDays(7)); // 7 jours par défaut
       
       // Compute stable hash based on invitation parameters
       // This stable hash is used as the invitation token (64 chars instead of 500+ for JWT)
       String tokenHash = computeInvitationHash(organisationId, invitedEmail, resolvedRole);
       log.info("Invitation hash generated: orgId={}, invitedEmail={}, tokenHash={}", organisationId, invitedEmail, tokenHash);

       OrganisationInvitation invitation = OrganisationInvitation.builder()
           .organisation(organisation)
           .inviter(inviter)
           .invitedEmail(invitedEmail)
           .role(resolvedRole)
           .tokenHash(tokenHash)
           .expiresAt(expiresAt)
           .status(InvitationStatus.PENDING)
           .build();
       
       invitationRepository.save(invitation);
       log.info("Invitation persisted successfully: invitationId={}, orgId={}, invitedEmail={}, tokenHash={}", invitation.getId(), organisationId, invitedEmail, tokenHash);
       
       // Return the hash (short, stable token instead of JWT)
       return tokenHash;
   }
   
   public void acceptInvitationToken(String tokenHash, Long userId) {
       if (tokenHash == null || tokenHash.isBlank()) {
           throw new IllegalArgumentException("Le token d'invitation est requis.");
       }

       // Find the invitation by its token hash
       OrganisationInvitation invitation = invitationRepository.findByTokenHash(tokenHash)
           .orElseThrow(() -> new EntityNotFoundException("Invitation introuvable ou expirée."));

       // Check if invitation has expired
       if (invitation.getExpiresAt().isBefore(LocalDateTime.now())) {
           throw new IllegalArgumentException("Le lien d'invitation a expiré.");
       }

       // Check if already accepted or revoked
       if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
           throw new IllegalStateException("Cette invitation a déjà été acceptée.");
       }
       if (invitation.getStatus() == InvitationStatus.REVOKED) {
           throw new IllegalStateException("Cette invitation a été révoquée.");
       }

       // Verify the user's email matches the invited email
       User user = userRepository.findById(userId)
           .orElseThrow(() -> new EntityNotFoundException("User not found with id: " + userId));
       if (!invitation.getInvitedEmail().equalsIgnoreCase(user.getEmail())) {
           throw new IllegalArgumentException("Ce token n'est pas valide pour cet utilisateur.");
       }

       // Check if already a member
       Long organisationId = invitation.getOrganisation().getId();
       boolean alreadyMember = organisationMemberRepository.existsByOrganisationIdAndUserId(organisationId, userId);
       if (alreadyMember) {
           throw new IllegalStateException("Vous êtes déjà membre de cette organisation.");
       }

       // Add the user as a member
       OrganisationMember member = OrganisationMember.builder()
           .id(new OrganisationMemberId(organisationId, userId))
           .organisation(invitation.getOrganisation())
           .user(user)
           .status(MemberStatus.ACTIVE)
           .type(invitation.getRole())
           .roles(Set.of(invitation.getRole().name()))
           .joinedAt(LocalDateTime.now())
           .modifiedAt(LocalDateTime.now())
           .build();

       organisationMemberRepository.save(member);
       
       // Mark invitation as accepted
       invitation.setStatus(InvitationStatus.ACCEPTED);
       invitation.setAcceptedAt(LocalDateTime.now());
       invitationRepository.save(invitation);
   }

   private MemberType parseMemberType(String rawRole) {
       if (rawRole == null || rawRole.isBlank()) {
           return MemberType.FULL_MEMBER;
       }
       try {
           return MemberType.valueOf(rawRole.trim().toUpperCase());
       } catch (IllegalArgumentException ex) {
           return MemberType.FULL_MEMBER;
       }
   }

   /**
    * Compute a stable hash for an invitation based on organisation, email, and role.
    * This hash is stable across multiple token regenerations, allowing us to match
    * regenerated tokens with the original invitation in the database.
    */
   private String computeInvitationHash(Long organisationId, String invitedEmail, MemberType role) {
       String toHash = organisationId + "|" + invitedEmail + "|" + role.name();
       try {
           java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
           byte[] digest = md.digest(toHash.getBytes(java.nio.charset.StandardCharsets.UTF_8));
           StringBuilder sb = new StringBuilder();
           for (byte b : digest) {
               sb.append(String.format("%02x", b));
           }
           return sb.toString();
       } catch (java.security.NoSuchAlgorithmException e) {
           throw new RuntimeException("SHA-256 algorithm not available", e);
       }
   }

   public Organisation findById(Long organisationId) {
	    return organisationRepository.findById(organisationId)
	            .orElseThrow(() -> new EntityNotFoundException("Organisation not found with ID: " + organisationId));
	}


	@Transactional
	public List<Organisation> attachNeedToOrganisations(AbstractUserNeed need, List<Long> orgIds) {
	    List<Organisation> orgs = organisationRepository.findAllById(orgIds);
	
	    if (orgs.size() != orgIds.size()) {
	        throw new EntityNotFoundException("One or more organisations not found");
	    }
	
	    for (Organisation org : orgs) {
	        validateNeedPolicy(org, need);
	        org.addNeed(need);  // méthode utilitaire bidirectionnelle
	    }
	
	    // Persist côté propriétaire
	    return organisationRepository.saveAll(orgs);
	}

	// ===== Phase 1: Trust Features - New Methods =====
	
	/**
	 * Add a review for the organisation (customer rating)
	 */
	public OrganisationReview addOrganisationReview(
	        Long organisationId,
	        Long userId,
	        Integer rating,
	        String title,
	        String comment,
	        boolean isVerifiedPurchase) {
	    
	    Organisation organisation = organisationRepository.findById(organisationId)
	        .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
	    
	    User reviewer = userRepository.findById(userId)
	        .orElseThrow(() -> new EntityNotFoundException("User not found"));
	    
	    if (rating < 1 || rating > 5) {
	        throw new IllegalArgumentException("Rating must be between 1 and 5");
	    }
	    
	    OrganisationReview review = OrganisationReview.builder()
	        .rating(rating)
	        .title(title)
	        .comment(comment)
	        .isVerifiedPurchase(isVerifiedPurchase)
	        .status(OrganisationReviewStatus.PUBLISHED)
	        .reviewer(reviewer)
	        .organisation(organisation)
	        .build();
	    
	    OrganisationReview saved = organisationReviewRepository.save(review);
	    
	    // Update RatingSummary
	    updateRatingSummary(organisationId);
	    
	    return saved;
	}
	
	/**
	 * Submit a product for validation by the organisation
	 * Emits PENDING event to Kafka for moderation workflow
	 */
	public OrganisationProductMeta submitProductForValidation(Long organisationId, Long productId) {
	    Organisation organisation = organisationRepository.findById(organisationId)
	        .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
	    
	    AbstractProduct product = productRepository.findById(productId)
	        .orElseThrow(() -> new EntityNotFoundException("Product not found"));
	    
	    boolean containsProduct = organisation.getProducts().stream()
	        .anyMatch(p -> p.getId().equals(productId));
	    
	    if (!containsProduct) {
	        throw new IllegalStateException("Product is not part of this organisation");
	    }
	    
	    // Create or update meta with PENDING status
	    var metaOpt = productMetaRepository.findByIdOrganisationIdAndIdProductId(organisationId, productId);
	    OrganisationProductMeta meta = metaOpt.orElseGet(() -> OrganisationProductMeta.builder()
	        .id(new com.mo.core.model.organisations.OrganisationProductMetaId(organisationId, productId))
	        .organisation(organisation)
	        .product(product)
	        .build());
	    
	    LocalDateTime now = LocalDateTime.now();
	    meta.setApprovalStatus(ProductApprovalStatus.PENDING);
	    meta.setSubmittedAt(now);
	    
	    OrganisationProductMeta saved = productMetaRepository.save(meta);
	    
	    // Emit PENDING event to Kafka
	    OrganisationProductValidationEvent event = OrganisationProductValidationEvent.builder()
	        .organisationId(organisationId)
	        .productId(productId)
	        .createdAt(now)
	        .eventType("PENDING")
	        .build();
	    
	    validationProducer.emitValidationPending(event);
	    
	    return saved;
	}
	
	/**
	 * Validate (approve/reject) a product submission
	 * Emits Kafka events for moderation workflow
	 */
    public void validateProduct(
            Long organisationId,
            Long productId,
            boolean approved,
            String comments,
            Long moderatorId) {

        User moderator = userRepository.findById(moderatorId)
            .orElseThrow(() -> new EntityNotFoundException("Moderator not found"));

        var key = new com.mo.core.model.organisations.OrganisationProductMetaId(organisationId, productId);
        OrganisationProductMeta meta = productMetaRepository.findById(key)
            .orElseThrow(() -> new EntityNotFoundException("ProductMeta not found"));

        LocalDateTime now = LocalDateTime.now();
        meta.setApprovalStatus(approved ? com.mo.core.enums.ProductApprovalStatus.APPROVED : com.mo.core.enums.ProductApprovalStatus.REJECTED);
        meta.setValidatedAt(now);
        meta.setValidatedBy(moderator);
        meta.setValidationComments(comments);

        // Calculate SLA: minutes elapsed from submission to validation
        long slaMinutesElapsed = Duration.between(meta.getSubmittedAt(), now).toMinutes();
        meta.setSlaMinutesElapsed(slaMinutesElapsed);
        
        // Check if SLA exceeded (24 hours = 1440 minutes)
        boolean slaExceeded = slaMinutesElapsed > 1440;
        meta.setSlaExceeded(slaExceeded);

        productMetaRepository.save(meta);

        // Publication approval and product certification are distinct concerns.
        // Approval means the organisation accepts the product for publication.
        // Certification is a separate explicit action and should be managed by the dedicated certify endpoint.

        // Emit Kafka event based on approval status
        OrganisationProductValidationEvent event = OrganisationProductValidationEvent.builder()
            .organisationId(organisationId)
            .productId(productId)
            .moderatorId(moderatorId)
            .approved(approved)
            .comments(comments)
            .createdAt(now)
            .slaMinutesElapsed(slaMinutesElapsed)
            .slaExceeded(slaExceeded)
            .build();

        if (approved) {
            validationProducer.emitValidationApproved(event);
        } else {
            validationProducer.emitValidationRejected(event);
        }
    }
	
	/**
	 * Configure commission settings for the organisation
	 */
	public void configureCommission(
	        Long organisationId,
	        BigDecimal commissionOnPublish,
	        BigDecimal commissionOnSale,
	        CommissionMode commissionMode) {
	    
	    Organisation organisation = organisationRepository.findById(organisationId)
	        .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
	    
	    organisation.setCommissionOnPublish(commissionOnPublish);
	    organisation.setCommissionOnSale(commissionOnSale);
	    organisation.setCommissionMode(commissionMode);
	    
	    organisationRepository.save(organisation);
	}
	
	/**
	 * Configure guarantee policy for the organisation
	 */
	public GuaranteePolicy configureGuarantee(
	        Long organisationId,
	        Integer durationMonths,
	        BigDecimal cost,
	        String coverage,
	        String conditions) {
	    
	    Organisation organisation = organisationRepository.findById(organisationId)
	        .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
	    
	    GuaranteePolicy policy = GuaranteePolicy.builder()
	        .organisation(organisation)
	        .durationMonths(durationMonths)
	        .cost(cost)
	        .coverage(coverage)
	        .conditions(conditions)
	        .active(true)
	        .build();
	    
	    GuaranteePolicy saved = guaranteePolicyRepository.save(policy);
	    
	    // Update organisation flag
	    organisation.setOffersGuarantee(true);
	    organisationRepository.save(organisation);
	    
	    return saved;
	}

    /**
     * Create a guarantee claim for a product under an organisation's guarantee.
     */
    public com.mo.core.model.organisations.GuaranteeClaim createGuaranteeClaim(Long organisationId, Long productId, String reason) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        com.mo.core.model.organisations.GuaranteeClaim claim = com.mo.core.model.organisations.GuaranteeClaim.builder()
            .organisation(organisation)
            .productId(productId)
            .reason(reason)
            .resolved(false)
            .build();

        return guaranteeClaimRepository.save(claim);
    }

    public java.util.List<com.mo.core.model.organisations.GuaranteeClaim> listGuaranteeClaims(Long organisationId) {
        return guaranteeClaimRepository.findByOrganisationId(organisationId);
    }

    /**
     * Resolve a guarantee claim (mark resolved and add resolution notes).
     */
    public com.mo.core.model.organisations.GuaranteeClaim resolveGuaranteeClaim(Long claimId, String resolutionNotes, Long resolverId) {
        com.mo.core.model.organisations.GuaranteeClaim claim = guaranteeClaimRepository.findById(claimId)
            .orElseThrow(() -> new EntityNotFoundException("Guarantee claim not found"));

        claim.setResolved(true);
        claim.setResolutionNotes(resolutionNotes);
        // Optionally: record who resolved (not present on entity currently)
        com.mo.core.model.organisations.GuaranteeClaim saved = guaranteeClaimRepository.save(claim);

        // If this claim concerns a sale with an active escrow held, refund the escrow as part of resolution
        try {
            if (saved.getOrganisation() != null) {
                Long orgId = saved.getOrganisation().getId();
                java.util.List<com.mo.core.model.organisations.EscrowTransaction> escrows = escrowTransactionRepository.findByOrganisationId(orgId);
                // find matching HELD escrow for product
                var optHeld = escrows.stream()
                    .filter(e -> e.getProductId() != null && e.getProductId().equals(saved.getProductId()))
                    .filter(e -> e.getStatus() == com.mo.core.enums.CommissionTransactionStatus.HELD)
                    .findFirst();
                if (optHeld.isPresent()) {
                    com.mo.core.model.organisations.EscrowTransaction held = optHeld.get();
                    refundEscrow(held.getId(), "guarantee-claim-resolution: " + (resolutionNotes == null ? "" : resolutionNotes));
                }
            }
        } catch (Exception ex) {
            // swallow to avoid breaking claim resolution flow
        }

        return saved;
    }
	
	/**
	 * Update the organisation's rating summary based on all reviews
	 */
	private void updateRatingSummary(Long organisationId) {
	    List<OrganisationReview> reviews = organisationReviewRepository.findByOrganisationId(organisationId);
	    
	    if (reviews.isEmpty()) {
	        return; // No reviews yet
	    }
	    
	    double averageRating = reviews.stream()
	        .mapToInt(OrganisationReview::getRating)
	        .average()
	        .orElse(0.0);
	    
	    Organisation organisation = organisationRepository.findById(organisationId)
	        .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
	    
	    OrganisationRatingSummary summary = ratingSummaryRepository.findById(organisationId)
	        .orElseGet(() -> OrganisationRatingSummary.builder()
	            .organisationId(organisationId)
	            .organisation(organisation)
	            .build());
	    
	    summary.setAverageCustomerScore(averageRating);
	    summary.setTotalCustomerReviews(reviews.size());
	    summary.setVerifiedPurchaseReviews((int) reviews.stream().filter(OrganisationReview::isVerifiedPurchase).count());
	    
	    ratingSummaryRepository.save(summary);
	}

        /**
         * Get pending products for moderation (moderation queue).
         * Returns products sorted by submission time (oldest first).
         */
        public java.util.List<OrganisationProductMeta> getModerationQueue() {
            return productMetaRepository.findAll().stream()
                .filter(meta -> meta.getApprovalStatus() == ProductApprovalStatus.PENDING)
                .sorted((a, b) -> {
                    if (a.getSubmittedAt() == null) return 1;
                    if (b.getSubmittedAt() == null) return -1;
                    return a.getSubmittedAt().compareTo(b.getSubmittedAt());
                })
                .toList();
        }

        /**
         * Get SLA exceeded items (validation took > 24 hours).
         * Useful for monitoring and alerting.
         */
        public java.util.List<OrganisationProductMeta> getSlaExceededItems() {
            return productMetaRepository.findAll().stream()
                .filter(OrganisationProductMeta::isSlaExceeded)
                .toList();
        }

        /**
         * Create an escrow transaction for a sale and hold funds.
         */
        public com.mo.core.model.organisations.EscrowTransaction createEscrow(Long organisationId, Long productId, BigDecimal amount, String metadata) {
            return createEscrow(organisationId, productId, amount, metadata, null);
        }

        public com.mo.core.model.organisations.EscrowTransaction createEscrow(Long organisationId, Long productId, BigDecimal amount, String metadata, String currency) {
            Organisation org = organisationRepository.findById(organisationId)
                .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
            com.mo.core.model.organisations.EscrowTransaction escrow = com.mo.core.model.organisations.EscrowTransaction.builder()
                .organisation(org)
                .productId(productId)
                .amount(amount)
                .status(com.mo.core.enums.CommissionTransactionStatus.HELD)
                .metadata(metadata)
                .build();
            escrow = escrowTransactionRepository.save(escrow);

            // create a pending commission transaction linked to this escrow
            CommissionTransaction pending = CommissionTransaction.builder()
                .organisation(org)
                .productId(productId)
                .type(CommissionTransaction.CommissionTransactionType.SALE)
                .amount(amount)
                .status(com.mo.core.enums.CommissionTransactionStatus.PENDING)
                .transactionRef("escrow-" + escrow.getId())
                .build();
            commissionTransactionRepository.save(pending);

            String eventCurrency = currency == null || currency.isEmpty() ? "XOF" : currency;
            try {
                com.mo.core.events.PaymentRequestEvent event = com.mo.core.events.PaymentRequestEvent.builder()
                    .organisationId(org.getId())
                    .productId(productId)
                    .escrowId(escrow.getId())
                    .transactionRef("escrow-" + escrow.getId())
                    .amount(amount)
                    .currency(eventCurrency)
                    .callbackTopic("payment-hold-callback")
                    .action("HOLD")
                    .description("Hold funds for escrow transaction")
                    .build();
                if (paymentProducer != null) paymentProducer.emitPaymentRequest(event);
            } catch (Exception e) {
                // don't fail escrow creation if payment producer is not configured
                // log and continue
            }

            return escrow;
        }

        /**
         * Process payment gateway callback events and reconcile commission/escrow state.
         */
        public void processPaymentCallback(String transactionRef, String status, String action, BigDecimal amount, String reason) {
            if (transactionRef == null) return;
            CommissionTransaction existing = commissionTransactionRepository.findByTransactionRef(transactionRef);
            if (existing == null) {
                log.warn("Payment callback received for unknown transactionRef={}", transactionRef);
                return;
            }

            if ("SUCCESS".equalsIgnoreCase(status)) {
                if ("RELEASE".equalsIgnoreCase(action)) {
                    existing.setStatus(com.mo.core.enums.CommissionTransactionStatus.RELEASED);
                    commissionTransactionRepository.save(existing);
                } else if ("REFUND".equalsIgnoreCase(action)) {
                    existing.setStatus(com.mo.core.enums.CommissionTransactionStatus.REFUNDED);
                    commissionTransactionRepository.save(existing);
                } else if ("HOLD".equalsIgnoreCase(action)) {
                    existing.setStatus(com.mo.core.enums.CommissionTransactionStatus.HELD);
                    commissionTransactionRepository.save(existing);
                }
                // If reference references escrow-<id>, update escrow record state as well
                if (transactionRef.startsWith("escrow-")) {
                    try {
                        Long escrowId = Long.parseLong(transactionRef.substring("escrow-".length()));
                        com.mo.core.model.organisations.EscrowTransaction escrow = escrowTransactionRepository.findById(escrowId).orElse(null);
                        if (escrow != null) {
                            if ("RELEASE".equalsIgnoreCase(action)) {
                                escrow.setStatus(com.mo.core.enums.CommissionTransactionStatus.RELEASED);
                                escrow.setReleasedAt(java.time.LocalDateTime.now());
                            } else if ("REFUND".equalsIgnoreCase(action)) {
                                escrow.setStatus(com.mo.core.enums.CommissionTransactionStatus.REFUNDED);
                            } else if ("HOLD".equalsIgnoreCase(action)) {
                                escrow.setStatus(com.mo.core.enums.CommissionTransactionStatus.HELD);
                            }
                            escrowTransactionRepository.save(escrow);
                        }
                    } catch (NumberFormatException ex) {
                        log.warn("Invalid escrow id in transactionRef={}", transactionRef);
                    }
                }
            } else if ("FAILED".equalsIgnoreCase(status)) {
                existing.setStatus(com.mo.core.enums.CommissionTransactionStatus.DISPUTED);
                commissionTransactionRepository.save(existing);
                if (transactionRef.startsWith("escrow-")) {
                    try {
                        Long escrowId = Long.parseLong(transactionRef.substring("escrow-".length()));
                        com.mo.core.model.organisations.EscrowTransaction escrow = escrowTransactionRepository.findById(escrowId).orElse(null);
                        if (escrow != null) {
                            escrow.setStatus(com.mo.core.enums.CommissionTransactionStatus.DISPUTED);
                            escrowTransactionRepository.save(escrow);
                        }
                    } catch (NumberFormatException ex) {
                        log.warn("Invalid escrow id in transactionRef={}", transactionRef);
                    }
                }
            } else {
                log.info("Payment callback for {} with status {} (action={})", transactionRef, status, action);
            }
        }

        @Transactional(readOnly = true)
        public java.util.List<com.mo.core.model.organisations.EscrowTransaction> getEscrowTransactionsByOrganisation(Long organisationId) {
            return escrowTransactionRepository.findByOrganisationId(organisationId);
        }

        /**
         * Release escrow and create a commission transaction record.
         */
        public com.mo.core.model.organisations.EscrowTransaction releaseEscrow(Long escrowId, Long moderatorId) {
            com.mo.core.model.organisations.EscrowTransaction escrow = escrowTransactionRepository.findById(escrowId)
                .orElseThrow(() -> new EntityNotFoundException("Escrow not found"));
            escrow.setStatus(com.mo.core.enums.CommissionTransactionStatus.RELEASED);
            escrow.setReleasedAt(LocalDateTime.now());
            escrowTransactionRepository.save(escrow);
            // try to find the pending commission transaction linked to this escrow and mark it released
            String ref = "escrow-" + escrow.getId();
            CommissionTransaction existing = commissionTransactionRepository.findByTransactionRef(ref);
            if (existing != null) {
                existing.setStatus(com.mo.core.enums.CommissionTransactionStatus.RELEASED);
                commissionTransactionRepository.save(existing);
            } else {
                // fallback: create a released commission transaction if none exists
                CommissionTransaction tx = CommissionTransaction.builder()
                    .organisation(escrow.getOrganisation())
                    .productId(escrow.getProductId())
                    .type(CommissionTransaction.CommissionTransactionType.SALE)
                    .amount(escrow.getAmount())
                    .status(com.mo.core.enums.CommissionTransactionStatus.RELEASED)
                    .transactionRef(ref)
                    .build();
                commissionTransactionRepository.save(tx);
            }

            try {
                com.mo.core.events.PaymentRequestEvent event = com.mo.core.events.PaymentRequestEvent.builder()
                    .organisationId(escrow.getOrganisation().getId())
                    .productId(escrow.getProductId())
                    .escrowId(escrow.getId())
                    .transactionRef(ref)
                    .amount(escrow.getAmount())
                    .currency("XOF")
                    .callbackTopic("payment-release-callback")
                    .action("RELEASE")
                    .description("Release escrowed funds to organisation")
                    .build();
                if (paymentProducer != null) paymentProducer.emitPaymentRequest(event);
            } catch (Exception e) {
                // continue even if payment event cannot be emitted
            }

            return escrow;
        }

        /**
         * Refund escrow (in case of dispute) and create a refund commission record.
         */
        public com.mo.core.model.organisations.EscrowTransaction refundEscrow(Long escrowId, String reason) {
            com.mo.core.model.organisations.EscrowTransaction escrow = escrowTransactionRepository.findById(escrowId)
                .orElseThrow(() -> new EntityNotFoundException("Escrow not found"));
            escrow.setStatus(com.mo.core.enums.CommissionTransactionStatus.REFUNDED);
            escrow.setMetadata((escrow.getMetadata() == null ? "" : escrow.getMetadata() + "\n") + "refundReason:" + reason);
            escrow.setReleasedAt(LocalDateTime.now());
            escrowTransactionRepository.save(escrow);
            // record refund transaction
            CommissionTransaction tx = CommissionTransaction.builder()
                .organisation(escrow.getOrganisation())
                .productId(escrow.getProductId())
                .type(CommissionTransaction.CommissionTransactionType.SALE)
                .amount(escrow.getAmount())
                .status(com.mo.core.enums.CommissionTransactionStatus.REFUNDED)
                .transactionRef("refund-for-escrow-" + escrow.getId())
                .build();
            commissionTransactionRepository.save(tx);

            try {
                com.mo.core.events.PaymentRequestEvent event = com.mo.core.events.PaymentRequestEvent.builder()
                    .organisationId(escrow.getOrganisation().getId())
                    .productId(escrow.getProductId())
                    .escrowId(escrow.getId())
                    .transactionRef("refund-for-escrow-" + escrow.getId())
                    .amount(escrow.getAmount())
                    .currency("XOF")
                    .callbackTopic("payment-refund-callback")
                    .action("REFUND")
                    .description("Refund escrowed funds due to guarantee or dispute")
                    .build();
                if (paymentProducer != null) paymentProducer.emitPaymentRequest(event);
            } catch (Exception e) {
                // continue even if payment event cannot be emitted
            }

            return escrow;
        }

        public AbstractProduct certifyProduct(Long organisationId, Long productId, boolean certified) {
	    Organisation organisation = organisationRepository.findById(organisationId)
	        .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

	    AbstractProduct product = productRepository.findById(productId)
	        .orElseThrow(() -> new EntityNotFoundException("Product not found"));

	    boolean containsProduct = organisation.getProducts().stream()
	        .anyMatch(p -> p.getId().equals(productId));

	    if (!containsProduct) {
	        throw new IllegalStateException("Product is not part of this organisation");
	    }


        OrganisationProductMeta meta = productMetaRepository
            .findByIdOrganisationIdAndIdProductId(organisationId, productId)
            .orElseGet(() -> OrganisationProductMeta.builder()
                .id(new com.mo.core.model.organisations.OrganisationProductMetaId(organisationId, productId))
                .organisation(organisation)
                .product(product)
                .build());
        meta.setCertified(certified);
        productMetaRepository.save(meta);

        product.setCertified(productMetaRepository.existsByIdProductIdAndCertifiedTrue(productId));
        return productRepository.save(product);
	}

    @Transactional(readOnly = true)
    public List<OrganisationCertifierDTO> getProductCertifyingOrganisations(Long productId) {
        productRepository.findById(productId)
            .orElseThrow(() -> new EntityNotFoundException("Product not found"));

        return productMetaRepository.findByIdProductIdAndCertifiedTrueOrderByOrganisationNameAsc(productId)
            .stream()
            .map(meta -> meta.getOrganisation())
            .map(organisation -> new OrganisationCertifierDTO(
                organisation.getId(),
                organisation.getName(),
                organisation.getLogoUrl(),
                organisation.getType()))
            .toList();
    }

	public List<com.mo.core.dtos.OrganisationInvitationDTO> getOrganisationInvitations(Long organisationId) {
       Organisation organisation = organisationRepository.findById(organisationId)
           .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

       return invitationRepository.findByOrganisationIdOrderBySentAtDesc(organisation.getId())
           .stream()
           .map(this::toInvitationDto)
           .toList();
   }

   @Transactional
   public void revokeInvitation(Long organisationId, Long invitationId) {
       OrganisationInvitation invitation = invitationRepository.findById(invitationId)
           .orElseThrow(() -> new EntityNotFoundException("Invitation not found"));

       if (!organisationId.equals(invitation.getOrganisation().getId())) {
           throw new IllegalArgumentException("Cette invitation n'appartient pas à cette organisation.");
       }

       if (invitation.getStatus() == InvitationStatus.ACCEPTED
           || invitation.getStatus() == InvitationStatus.REVOKED
           || invitation.getStatus() == InvitationStatus.EXPIRED) {
           throw new IllegalStateException("Cette invitation ne peut plus être révoquée.");
       }

       invitation.setStatus(InvitationStatus.REVOKED);
       invitation.setRevokedAt(LocalDateTime.now());
       invitationRepository.save(invitation);
   }

   private com.mo.core.dtos.OrganisationInvitationDTO toInvitationDto(OrganisationInvitation invitation) {
       // Return the stable token hash (short, reusable)
       String tokenHash = invitation.getTokenHash();
       String invitationLink = "http://localhost:3000/invitations/accept?token=" + tokenHash;

       return com.mo.core.dtos.OrganisationInvitationDTO.builder()
           .id(invitation.getId())
           .organisationId(invitation.getOrganisation().getId())
           .inviterId(invitation.getInviter().getId())
           .invitedEmail(invitation.getInvitedEmail())
           .role(invitation.getRole())
           .token(tokenHash)
           .invitationLink(invitationLink)
           .sentAt(invitation.getSentAt())
           .expiresAt(invitation.getExpiresAt())
           .acceptedAt(invitation.getAcceptedAt())
           .revokedAt(invitation.getRevokedAt())
           .status(invitation.getStatus())
           .inviterName(invitation.getInviter().getFullName())
           .inviterEmail(invitation.getInviter().getEmail())
           .build();
   }

   @Transactional(readOnly = true)
   public List<Organisation> getOrganisationsByNeed(Long needId) {
       return organisationRepository.findByNeedsId(needId);
   }

   @Transactional(readOnly = true)
   public List<com.mo.core.model.auctions.Auction> getAuctionsByOrganisation(Long organisationId) {
       Organisation organisation = organisationRepository.findById(organisationId)
           .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));
       if (organisation.getNeeds() == null || organisation.getNeeds().isEmpty()) {
           return new ArrayList<>();
       }
       return auctionRepository.findByOrganisationId(organisationId);
   }

   public Organisation getOrganisationByInvitationToken(String tokenHash) {
       if (tokenHash == null || tokenHash.isBlank()) {
           throw new IllegalArgumentException("Le token d'invitation est requis.");
       }
       OrganisationInvitation invitation = invitationRepository.findByTokenHash(tokenHash)
           .orElseThrow(() -> new EntityNotFoundException("Invitation introuvable ou expirée."));
       return invitation.getOrganisation();
   }

   private void validateProductPolicy(Organisation organisation, AbstractProduct product) {
        if (!organisation.getSupportedProductTypes().isEmpty()
                && !organisation.getSupportedProductTypes().contains(product.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product type not allowed in organisation");
        }
        if (product instanceof VehicleProduct vehicle && !organisation.getSupportedVehicleTypes().isEmpty()
                && !organisation.getSupportedVehicleTypes().contains(vehicle.getVehicleType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle subtype not allowed in organisation");
        }
        if (product instanceof ElectronicProduct electronic && !organisation.getSupportedElectronicTypes().isEmpty()
                && !organisation.getSupportedElectronicTypes().contains(electronic.getElectronicType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Electronic subtype not allowed in organisation");
        }
        if (product instanceof FashionProduct fashion && !organisation.getSupportedFashionTypes().isEmpty()
                && !organisation.getSupportedFashionTypes().contains(fashion.getFashionType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fashion subtype not allowed in organisation");
        }
        if (product instanceof FoodProduct food && !organisation.getSupportedFoodCategories().isEmpty()
                && !organisation.getSupportedFoodCategories().contains(food.getCategory())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Food subtype not allowed in organisation");
        }
        if (product instanceof RealEstateProduct realEstate && !organisation.getSupportedRealEstateTypes().isEmpty()
                && !organisation.getSupportedRealEstateTypes().contains(realEstate.getRealEstateType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Real estate subtype not allowed in organisation");
        }
    }

    private void validateNeedPolicy(Organisation organisation, AbstractUserNeed need) {
        if (!organisation.getSupportedNeedTypes().isEmpty()
                && !organisation.getSupportedNeedTypes().contains(need.getType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Need type not allowed in organisation");
        }
        if (need instanceof VehicleNeed vehicle && !organisation.getSupportedVehicleTypes().isEmpty()
                && !organisation.getSupportedVehicleTypes().contains(vehicle.getVehicleType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vehicle subtype not allowed in organisation");
        }
        if (need instanceof ElectronicNeed electronic && !organisation.getSupportedElectronicTypes().isEmpty()
                && !organisation.getSupportedElectronicTypes().contains(electronic.getElectronicType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Electronic subtype not allowed in organisation");
        }
        if (need instanceof FashionNeed fashion && !organisation.getSupportedFashionTypes().isEmpty()
                && !organisation.getSupportedFashionTypes().contains(fashion.getFashionType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fashion subtype not allowed in organisation");
        }
        if (need instanceof FoodNeed food && !organisation.getSupportedFoodCategories().isEmpty()
                && !organisation.getSupportedFoodCategories().contains(food.getFoodCategory())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Food subtype not allowed in organisation");
        }
        if (need instanceof RealEstateNeed realEstate && !organisation.getSupportedRealEstateTypes().isEmpty()
                && !organisation.getSupportedRealEstateTypes().contains(realEstate.getRealEstateType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Real estate subtype not allowed in organisation");
        }
    }

    public Organisation detachAuctionFromOrganisation(Long organisationId, Long auctionId) {
        Organisation organisation = organisationRepository.findById(organisationId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        com.mo.core.model.auctions.Auction auction = auctionRepository.findById(auctionId)
            .orElseThrow(() -> new EntityNotFoundException("Auction not found"));

        if (auction.getNeed() == null) {
            throw new EntityNotFoundException("Auction has no need");
        }

        AbstractUserNeed linkedNeed = organisation.getNeeds().stream()
            .filter(need -> need.getId().equals(auction.getNeed().getId()))
            .findFirst()
            .orElseThrow(() -> new EntityNotFoundException("Auction not linked to organisation"));

        organisation.removeNeed(linkedNeed);
        return organisationRepository.save(organisation);
    }

    public List<com.mo.core.dtos.OrganisationInvitationDTO> getInvitationsForUser(String email) {
       if (email == null || email.isBlank()) {
           return List.of();
       }
       return invitationRepository.findByInvitedEmail(email)
           .stream()
           .map(this::toInvitationDto)
           .toList();
   }
}