package com.mo.api.controllers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.mo.auth.User;
import com.mo.core.dtos.AddProductToOrganisationRequest;
import com.mo.core.dtos.BulkNeedsForOrganisationRequest;
import com.mo.core.dtos.OrganisationSearchCriteria;
import com.mo.core.dtos.ProductFilter;
import com.mo.core.dtos.UserDTO;
import com.mo.core.dtos.organisationsDtos.CreateOrganisationDTO;
import com.mo.core.dtos.organisationsDtos.CreateOrganisationResponseDTO;
import com.mo.core.dtos.organisationsDtos.GuaranteePolicyRequestDTO;
import com.mo.core.dtos.organisationsDtos.EscrowCreateRequestDTO;
import com.mo.core.dtos.organisationsDtos.EscrowRefundRequestDTO;
import com.mo.core.dtos.organisationsDtos.EscrowTransactionDTO;
import com.mo.core.dtos.organisationsDtos.GuaranteeClaimRequestDTO;
import com.mo.core.dtos.organisationsDtos.GuaranteeClaimResolveRequestDTO;
import com.mo.core.dtos.organisationsDtos.OrganisationDTO;
import com.mo.core.dtos.organisationsDtos.OrganisationProductScoreRequest;
import com.mo.core.dtos.organisationsDtos.OrganisationStats;
import com.mo.core.dtos.organisationsDtos.OrganisationWithProductsDTO;
import com.mo.core.dtos.organisationsDtos.WebhookSubscriptionRequestDTO;
import com.mo.core.dtos.organisationsDtos.ProductValidationRequestDTO;
import com.mo.core.dtos.organisationsDtos.UpdatedOrganisationResponseDTO;
import com.mo.core.dtos.organisationsDtos.CommissionConfigDTO;
import com.mo.core.dtos.productsDtos.AbstractProductDto;
import com.mo.core.enums.MemberType;
import com.mo.core.enums.OrganisationType;
import com.mo.core.enums.ProductType;
import com.mo.core.model.needs.AbstractUserNeed;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.model.products.AbstractProduct;
import com.mo.core.services.OrganisationService;
import com.mo.configuration.OrganisationSecurity;

import com.mo.core.services.OrganisationMembershipService;
import com.mo.core.services.ProductService;
import com.mo.core.services.UserNeedService;
import com.mo.core.services.WebhookService;
import com.mo.core.visitors.need_visitors.UserNeedVisitor;
import com.mo.core.visitors.need_visitors.UserNeedVisitorRegistry;
import com.mo.mappers.needMappers.NeedMapperJackson;
import com.mo.mappers.organisationMappers.CreateOrganisationResponseMapper;
import com.mo.mappers.organisationMappers.OrgProductMapper;
import com.mo.mappers.productsMappers.ProductMapperJackson;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import com.mo.core.dtos.userNeedsDTO.AbstractUserNeedDto;

import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.mo.core.dtos.CreateAuctionDTO;
import com.mo.core.dtos.auctions.AuctionRequest;
import com.mo.core.model.auctions.Auction;
import com.mo.core.services.AuctionService;
import com.mo.core.dtos.organisationsDtos.OrganisationPolicyRequest;
import com.mo.core.dtos.organisationsDtos.OrganisationLegalTermsRequest;
import com.mo.core.dtos.organisationsDtos.OrganisationBenefitRequest;

@RestController
@Tag(name = "Organisations", description = "Organisation management and trust features (reviews, ratings, validation)")
@RequestMapping("/api/organisations")
@RequiredArgsConstructor
public class OrganisationController {
	
	private final UserNeedVisitorRegistry visitorRegistry;
	
	private final ProductService productService;
	
	private final UserNeedService userNeedService;

    private final AuctionService auctionService;

    private final OrganisationService organisationService;
    private final com.mo.core.services.OrganisationPolicyService organisationPolicyService;
    private final com.mo.core.services.WebhookService webhookService;
    
    private final OrganisationMembershipService organisationMembershipService;
    private final OrganisationSecurity organisationSecurity;
    
    private final CreateOrganisationResponseMapper createOrganisationResponseMapper;
    
    private final OrgProductMapper orgProductMapper;
    
    private final ProductMapperJackson mapperVisitor;
    
    private final NeedMapperJackson needmapper;
    private final ObjectMapper objectMapper;
    
    private static final Logger log = LoggerFactory.getLogger(OrganisationController.class);
    
    private OrganisationDTO buildOrganisationSummary(Organisation organisation, Long orgId) {
        Set<Long> productIds = organisation.getProducts() == null
                ? Set.of()
                : organisation.getProducts().stream()
                    .map(AbstractProduct::getId)
                    .filter(id -> id != null)
                    .collect(Collectors.toCollection(java.util.LinkedHashSet::new));

        Set<Long> needIds = organisation.getNeeds() == null
                ? Set.of()
                : organisation.getNeeds().stream()
                    .map(AbstractUserNeed::getId)
                    .filter(id -> id != null)
                    .collect(Collectors.toCollection(java.util.LinkedHashSet::new));

        List<Long> childIds = organisation.getChildren() == null
                ? List.of()
                : organisation.getChildren().stream()
                    .map(c -> c.getId())
                    .filter(id -> id != null)
                    .toList();

        List<Long> auctionIds = organisationService.getAuctionsByOrganisation(orgId).stream()
                .map(Auction::getId)
                .filter(id -> id != null)
                .toList();

        return new OrganisationDTO(
                organisation.getId(),
                organisation.getName(),
                organisation.getType(),
                organisation.getPhoneNumber(),
                productIds,
                childIds,
                needIds,
                auctionIds
        );
    }
    
    // Creation endpoint accessible (default)
    @PostMapping
    @Operation(
        summary = "Create organisation",
        description = "Create a new organisation with provided owner and details",
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
            description = "Organisation creation payload",
            required = true,
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = CreateOrganisationDTO.class),
                examples = @ExampleObject(value = "{\"name\":\"GreenTech Retail\",\"type\":\"SALES_GROUP\",\"category\":\"electronics\",\"visibility\":\"PUBLIC\",\"public_join\":true,\"requires_approval\":false,\"restricted_to_admins_only\":false}")
            )
        )
    )
    public ResponseEntity<CreateOrganisationResponseDTO> createOrganisation(
            @RequestBody @Valid CreateOrganisationDTO createOrganisationDTO,
            @RequestParam @io.swagger.v3.oas.annotations.Parameter(description = "Owner user id", example = "1", required = true) Long ownerId) {
    	createOrganisationDTO.setOwnerId(ownerId);
        Organisation createdOrg = organisationService.createOrganisation(createOrganisationDTO);
        CreateOrganisationResponseDTO res = createOrganisationResponseMapper.toDto(createdOrg);
        return ResponseEntity.status(HttpStatus.CREATED).body(res);
    }

    
    @GetMapping("/verified")
    @Transactional(readOnly = true)
    @PreAuthorize("permitAll()")
    @Operation(summary = "List verified organisations", description = "Return a paginated list of verified organisations")
    public ResponseEntity<Page<CreateOrganisationResponseDTO>> getVerifiedOrganisations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {
        log.info("GET /api/organisations/verified called: page={}, size={}", page, size);
        try {
            Page<Organisation> organisations = getVisibleVerifiedOrganisations(authentication, page, size);
            log.info("GET /api/organisations/verified success: totalElements={}, totalPages={}",
                    organisations.getTotalElements(), organisations.getTotalPages());
            return ResponseEntity.ok(organisations.map(createOrganisationResponseMapper::toDto));
        } catch (Exception ex) {
            log.error("GET /api/organisations/verified failed: page={}, size={}", page, size, ex);
            throw ex;
        }
    }

    private Page<Organisation> getVisibleVerifiedOrganisations(Authentication authentication, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        List<Organisation> visible = organisationService.getAllOrganisations().stream()
                .filter(Organisation::isVerified)
                .filter(org -> organisationSecurity.canViewOrganisation(authentication, org.getId()))
                .sorted(Comparator.comparing(Organisation::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        int fromIndex = (int) Math.min((long) page * size, visible.size());
        int toIndex = Math.min(fromIndex + size, visible.size());
        return new PageImpl<>(visible.subList(fromIndex, toIndex), pageable, visible.size());
    }

    // List of organisations accessible to everyone
    @GetMapping("/all")
    @PreAuthorize("permitAll()")
    @Operation(summary = "List organisations", description = "Return all organisations visible to the caller")
    public ResponseEntity<List<CreateOrganisationResponseDTO>> getAll(Authentication authentication){
        log.info("GET /api/organisations/all called");
        try {
            List<Organisation> orgs = organisationService.getAllOrganisations().stream()
                    .filter(org -> organisationSecurity.canViewOrganisation(authentication, org.getId()))
                    .toList();
            log.info("GET /api/organisations/all success: count={}", orgs.size());
            List<CreateOrganisationResponseDTO> orgDtos = new ArrayList<>();
            orgs.forEach(org -> {
                CreateOrganisationResponseDTO orgDto = createOrganisationResponseMapper.toDto(org);
                orgDtos.add(orgDto);
               
            });
            return ResponseEntity.ok(orgDtos);
        } catch (Exception ex) {
            log.error("GET /api/organisations/all failed", ex);
            throw ex;
        }
    }

    // Get an organisation: protected
    @GetMapping("/{id}")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #id)")
    @Operation(summary = "Get organisation", description = "Return a single organisation by ID for authorized users")
    public ResponseEntity<Organisation> getOrganisation(@PathVariable Long id) {
        return organisationService.getOrganisationById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{orgId}/with-products")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Get organisation with paginated products", description = "Return one organisation and its paginated product list in a single payload")
    public ResponseEntity<Map<String, Object>> getOrganisationWithProducts(
            @PathVariable Long orgId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be >= 0");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("Size must be > 0");
        }

        Organisation organisation = organisationService.getOrganisationById(orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));

        List<AbstractProduct> products = organisation.getProducts() == null
                ? List.of()
                : new ArrayList<>(organisation.getProducts());

        int fromIndex = page * size;
        int toIndex = Math.min(fromIndex + size, products.size());

        if (fromIndex >= products.size()) {
            fromIndex = products.size();
            toIndex = products.size();
        }

        List<AbstractProduct> pagedProducts = products.subList(fromIndex, toIndex);
        List<JsonNode> productDtos = pagedProducts.stream()
                .map(mapperVisitor::mapToDto)
                .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("organisation", buildOrganisationSummary(organisation, orgId));
        response.put("products", productDtos);
        response.put("page", page);
        response.put("size", size);
        response.put("totalElements", products.size());
        response.put("totalPages", products.isEmpty() ? 0 : (int) Math.ceil((double) products.size() / size));

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{orgId}/with-auctions")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Get organisation with paginated auctions", description = "Return one organisation and the auctions linked to it through its needs in a single payload")
    public ResponseEntity<Map<String, Object>> getOrganisationWithAuctions(
            @PathVariable Long orgId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be >= 0");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("Size must be > 0");
        }

        Organisation organisation = organisationService.getOrganisationById(orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));

        List<com.mo.core.model.auctions.Auction> auctions = organisationService.getAuctionsByOrganisation(orgId);

        int fromIndex = page * size;
        int toIndex = Math.min(fromIndex + size, auctions.size());

        if (fromIndex >= auctions.size()) {
            fromIndex = auctions.size();
            toIndex = auctions.size();
        }

        List<com.mo.core.model.auctions.Auction> pagedAuctions = auctions.subList(fromIndex, toIndex);
        List<Map<String, Object>> auctionDtos = pagedAuctions.stream()
                .map(auction -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", auction.getId());
                    item.put("startedAt", auction.getStartedAt());
                    item.put("endAt", auction.getEndAt());
                    item.put("isActived", auction.isActived());
                    item.put("createdAt", auction.getCreatedAt());
                    item.put("updatedAt", auction.getUpdatedAt());
                    item.put("need", auction.getNeed() != null ? needmapper.mapToDto(auction.getNeed()) : null);
                    item.put("technicalSheet", auction.getTechnicalSheet());
                    return item;
                })
                .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("organisation", buildOrganisationSummary(organisation, orgId));
        response.put("auctions", auctionDtos);
        response.put("page", page);
        response.put("size", size);
        response.put("totalElements", auctions.size());
        response.put("totalPages", auctions.isEmpty() ? 0 : (int) Math.ceil((double) auctions.size() / size));

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{orgId}/with-needs")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Get organisation with paginated needs", description = "Return one organisation and the needs attached to it in a single payload")
    public ResponseEntity<Map<String, Object>> getOrganisationWithNeeds(
            @PathVariable Long orgId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be >= 0");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("Size must be > 0");
        }

        Organisation organisation = organisationService.getOrganisationById(orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));

        List<AbstractUserNeed> needs = organisation.getNeeds() == null
                ? List.of()
                : new ArrayList<>(organisation.getNeeds());

        int fromIndex = page * size;
        int toIndex = Math.min(fromIndex + size, needs.size());

        if (fromIndex >= needs.size()) {
            fromIndex = needs.size();
            toIndex = needs.size();
        }

        List<AbstractUserNeed> pagedNeeds = needs.subList(fromIndex, toIndex);
        List<Object> needDtos = pagedNeeds.stream()
                .map(needmapper::mapToDto)
                .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("organisation", buildOrganisationSummary(organisation, orgId));
        response.put("needs", needDtos);
        response.put("page", page);
        response.put("size", size);
        response.put("totalElements", needs.size());
        response.put("totalPages", needs.isEmpty() ? 0 : (int) Math.ceil((double) needs.size() / size));

        return ResponseEntity.ok(response);
    }

    // Update an organisation: protected
    @PutMapping("/{id}")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #id)")
    @Transactional
    @Operation(summary = "Update organisation", description = "Update the organisation details for an authorised administrator")
    public ResponseEntity<Organisation> updateOrganisation(
            @PathVariable Long id,
            @RequestBody Organisation organisationDetails) {
        Organisation updatedOrg = organisationService.updateOrganisation(id, organisationDetails);
        return ResponseEntity.ok(updatedOrg);
    }

    // Update organisation logo url: protected
    @PutMapping("/update-logo/{id}")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #id)")
    @Transactional
    @Operation(summary = "Update organisation logo", description = "Update the organisation logo URL for an authorised administrator")
    public ResponseEntity<Organisation> updateLogoUrl(
            @PathVariable Long id,
            @RequestBody String logoUrl) {
        Organisation organisationDetails = organisationService.getOrganisationById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));
        organisationDetails.setLogoUrl(logoUrl);

        Organisation updatedOrg = organisationService.updateOrganisation(id, organisationDetails);
        return ResponseEntity.ok(updatedOrg);
    }

    // Verify an organisation: protected
    @PutMapping("/verify/{id}")
    @PreAuthorize("hasRole('ROOT') or hasRole('ADMIN')")
    @Transactional
    @Operation(summary = "Verify an organisation", description = "Update the organisation status to verified by the system administrator: the boolean variable verified is set to true")
    public ResponseEntity<Organisation> verifyOrganisation(@PathVariable Long id) {
        Organisation notVerifiedOrg = organisationService.getOrganisationById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));
        notVerifiedOrg.setVerified(true);
        Organisation verifiedOrg = organisationService.updateOrganisation(id, notVerifiedOrg);
        return ResponseEntity.ok(verifiedOrg);
    }

    // Delete: protected
    @DeleteMapping("/{id}")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #id)")
    @Operation(summary = "Delete organisation", description = "Delete an organisation by ID for authorized administrators")
    public ResponseEntity<Void> deleteOrganisation(@PathVariable Long id) {
        organisationService.deleteOrganisation(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{orgId}/isowner")
    @Operation(summary = "Check if the authenticated user is the owner of the organization")
    public ResponseEntity<Boolean> isOwner(
        @PathVariable Long orgId, 
        @AuthenticationPrincipal User user 
    ) {
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build(); // Gère le cas non connecté
        }
        return ResponseEntity.ok(organisationService.isOwner(user.getId(), orgId));
    }

    @GetMapping("/{orgId}/isadmin")
    @Operation(summary = "Check if the authenticated user is an admin of the organization")
    public ResponseEntity<Boolean> isAdmin(
        @PathVariable Long orgId, 
        @AuthenticationPrincipal User user 
    ) {
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(organisationService.isAdmin(user.getId(), orgId));
    }

    // Hierarchy: protected
    @GetMapping("/{id}/hierarchy")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #id)")
    @Operation(summary = "Get organisation hierarchy", description = "Return hierarchical tree information for the organisation")
    public ResponseEntity<List<Organisation>> getOrganisationHierarchy(@PathVariable Long id) {
        List<Organisation> hierarchy = organisationService.getFullHierarchy(id);
        return ResponseEntity.ok(hierarchy);
    }

    // Retrieve root organisations: accessible
    @GetMapping("/roots")
    @PreAuthorize("permitAll()")
    @Operation(summary = "Get root organisations", description = "Return top-level organisations with no parent")
    public ResponseEntity<List<Organisation>> getRootOrganisations(Authentication authentication) {
        List<Organisation> roots = organisationService.getRootOrganisations().stream()
                .filter(org -> organisationSecurity.canViewOrganisation(authentication, org.getId()))
                .toList();
        return ResponseEntity.ok(roots);
    }

    // Get verified organisations (paged, accepts page and limit)
    @GetMapping("/verified/limit")
    @PreAuthorize("permitAll()")
    @Operation(summary = "Get verified organisations by page/limit", description = "Return a page of verified organisations; specify page and limit")
    public ResponseEntity<org.springframework.data.domain.Page<CreateOrganisationResponseDTO>> getVerifiedOrganisationsLimit(
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "10") int limit,
            Authentication authentication) {
        log.info("GET /api/organisations/verified/limit called: page={}, limit={}", page, limit);
        try {
            org.springframework.data.domain.Page<Organisation> organisations = getVisibleVerifiedOrganisations(authentication, page, limit);
            log.info("GET /api/organisations/verified/limit success: totalElements={}, totalPages={}",
                    organisations.getTotalElements(), organisations.getTotalPages());
            return ResponseEntity.ok(organisations.map(createOrganisationResponseMapper::toDto));
        } catch (Exception ex) {
            log.error("GET /api/organisations/verified/limit failed: page={}, limit={}", page, limit, ex);
            throw ex;
        }
    }

    // Change parent: protected
    @PatchMapping("/{id}/parent")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #id)")
    @Operation(summary = "Change organisation parent", description = "Update the parent organisation for an organisation")
    public ResponseEntity<Organisation> changeParent(
            @PathVariable Long id,
            @RequestParam(required = false) Long newParentId) {
        Organisation updatedOrg = organisationService.changeParent(id, newParentId);
        return ResponseEntity.ok(updatedOrg);
    }

    // PRODUCT MANAGEMENT
    @PostMapping("/{orgId}/products/create")
    @PreAuthorize("@organisationSecurity.isAllowedToAddProduct(authentication, #orgId)")
    @Operation(
        summary = "Create and attach a product to an organisation",
        description = "Create a new product and associate it directly with the target organisation in a single call",
        responses = {
            @ApiResponse(responseCode = "201", description = "Product created and attached successfully"),
            @ApiResponse(responseCode = "403", description = "Insufficient rights for this organisation"),
            @ApiResponse(responseCode = "404", description = "Organisation not found")
        }
    )
    public ResponseEntity<?> createProductInOrganisation(
            @PathVariable Long orgId,
            @RequestBody @Valid AbstractProductDto productDto,
            @AuthenticationPrincipal User user) {

        if (user == null) {
            throw new AccessDeniedException("Authentication required");
        }

        if (productDto.getOwnerId() == null) {
            productDto.setOwnerId(user.getId());
        }

        log.info("→ Creating and attaching product for organisationId={}, ownerId={}, productType={}", orgId, user.getId(), productDto.getType());

        AbstractProduct createdProduct = productService.createFromDto(productDto);
        organisationPolicyService.validateProduct(orgId, createdProduct);
        Organisation organisation = organisationService.addProductToOrganisation(orgId, createdProduct.getId(), user.getId());

        Map<String, Object> matchResults = productService.searchMatchingNeeds(createdProduct);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> strictMatches = (List<Map<String, Object>>) matchResults.getOrDefault("strictlyMatchingNeeds", List.of());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> similarMatches = (List<Map<String, Object>>) matchResults.getOrDefault("similarNeeds", List.of());

        Set<JsonNode> productDtos = organisation.getProducts()
            .stream()
            .map(mapperVisitor::mapToDto)
            .collect(Collectors.toSet());

        OrganisationWithProductsDTO response = OrganisationWithProductsDTO.builder()
            .organisation(orgProductMapper.toDto(organisation))
            .organisationId(orgId)
            .savedProduct(mapperVisitor.mapToDto(createdProduct))
            .strictlyMatchingNeeds(strictMatches)
            .similarNeeds(similarMatches)
            .products(productDtos)
            .build();

        log.info("✔ Product created and attached to organisation successfully: orgId={}, productId={}", orgId, createdProduct.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("{orgId}/products")
    @PreAuthorize("@organisationSecurity.isAllowedToAddProduct(authentication, #orgId)")
        @Operation(summary = "Add product to organisation", description = "Attach an existing product to the organisation by id")
        public ResponseEntity<?> addProductToOrganisation(@PathVariable @io.swagger.v3.oas.annotations.Parameter(description = "Organisation id", example = "10") Long orgId,
            @RequestParam @io.swagger.v3.oas.annotations.Parameter(description = "Product id to attach", example = "451") Long productId) {
        log.info("→ Starting add product to organisation: orgId={}, productId={}", orgId, productId);

        User currentUser = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        // Ajout du produit à l'organisation
        AbstractProduct attachedProduct = productService.getProductById(productId);
        organisationPolicyService.validateProduct(orgId, attachedProduct);
        Organisation org = organisationService.addProductToOrganisation(orgId, productId, currentUser.getId());

        Map<String, Object> matchResults = productService.searchMatchingNeeds(attachedProduct);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> strictMatches = (List<Map<String, Object>>) matchResults.getOrDefault("strictlyMatchingNeeds", List.of());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> similarMatches = (List<Map<String, Object>>) matchResults.getOrDefault("similarNeeds", List.of());
        log.info("✔ Product added to organisation");

        // Conversion des produits associés en DTOs
        Set<JsonNode> productDtos = org.getProducts()
            .stream()
            .map(mapperVisitor::mapToDto)
            .collect(Collectors.toSet());

        // Création d’un DTO de réponse combiné
        OrganisationWithProductsDTO responseDto = OrganisationWithProductsDTO.builder()
            .organisation(orgProductMapper.toDto(org))
            .organisationId(orgId)
            .savedProduct(mapperVisitor.mapToDto(attachedProduct))
            .strictlyMatchingNeeds(strictMatches)
            .similarNeeds(similarMatches)
            .products(productDtos)
            .build();

        log.info("✔ Converted organisation and products to DTO successfully");
        return ResponseEntity.status(HttpStatus.CREATED).body(responseDto);
    }

    @PostMapping("/{orgId}/products/{productId}/score")
    @PreAuthorize("@organisationSecurity.canModerateOrganisation(authentication, #orgId)")
    @Operation(summary = "Assign product score",
               description = "Moderator assigns a score/comment for an organisation's product",
               responses = {@ApiResponse(responseCode = "201", description = "Score created")})
    public ResponseEntity<?> assignOrganisationProductScore(
            @PathVariable Long orgId,
            @PathVariable Long productId,
            @RequestBody @Valid OrganisationProductScoreRequest request,
            @AuthenticationPrincipal User user) {

        var review = organisationService.assignOrganisationProductScore(
            orgId,
            productId,
            request.getScore(),
            request.getComment(),
            user.getId()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(review);
    }

    @GetMapping("/{orgId}/products/{productId}/score")
    @PreAuthorize("@organisationSecurity.canAccessProducts(authentication, #orgId)")
    @Operation(summary = "Get product score",
               description = "Retrieve moderator score for a product in the organisation",
               responses = {@ApiResponse(responseCode = "200", description = "OK")})
    public ResponseEntity<?> getOrganisationProductScore(
            @PathVariable Long orgId,
            @PathVariable Long productId) {

        var review = organisationService.getOrganisationProductReview(orgId, productId);
        return ResponseEntity.ok(review);
    }



   
    
    @DeleteMapping("/{orgId}/products/{productId}")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #orgId)")
    @Operation(summary = "Remove product from organisation", description = "Remove a product from an organisation and return the updated organisation DTO")
    public ResponseEntity<OrganisationDTO> removeProductFromOrganisation(
            @PathVariable Long orgId,
            @PathVariable Long productId) {

        Organisation org = organisationService.removeProductFromOrganisation(orgId, productId);
        OrganisationDTO response = orgProductMapper.toDto(org);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    @GetMapping("/{orgId}/products")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Get organisation products", description = "Return the paginated list of products for the organisation using DTO mapping")
    public ResponseEntity<?> getOrganisationProducts(
            @PathVariable Long orgId,
            @RequestParam(required = false) ProductType type,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "10") int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must be >= 0");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("Size must be > 0");
        }

        ProductFilter filter = new ProductFilter(type, minPrice);
        List<AbstractProduct> products = organisationService.getProductsByOrganisation(orgId, filter);

        int fromIndex = page * size;
        int toIndex = Math.min(fromIndex + size, products.size());

        if (fromIndex >= products.size()) {
            fromIndex = products.size();
            toIndex = products.size();
        }

        List<AbstractProduct> pagedProducts = products.subList(fromIndex, toIndex);
        List<JsonNode> result = pagedProducts.stream()
                .map(mapperVisitor::mapToDto)
                .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("organisationId", orgId);
        response.put("page", page);
        response.put("size", size);
        response.put("totalElements", products.size());
        response.put("totalPages", products.isEmpty() ? 0 : (int) Math.ceil((double) products.size() / size));
        response.put("content", result);

        return ResponseEntity.ok(response);
    }

    // SEARCH AND STATISTICS
    @GetMapping("/search")
    @PreAuthorize("permitAll()")
    @Operation(summary = "Search organisations", description = "Search organisations by name, type, or minimum product count")
    public ResponseEntity<List<Organisation>> searchOrganisations(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) OrganisationType type,
            @RequestParam(required = false) Long minProductCount) {
        OrganisationSearchCriteria criteria = 
                new OrganisationSearchCriteria(name, type, minProductCount);
        List<Organisation> results = organisationService.searchOrganisations(criteria).stream()
                .filter(org -> organisationSecurity.canViewOrganisation(
                        SecurityContextHolder.getContext().getAuthentication(), org.getId()))
                .toList();
        return ResponseEntity.ok(results);
    }

    @GetMapping("/{id}/stats")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #id)")
    @Operation(summary = "Get organisation stats", description = "Return aggregated statistics for the organisation")
    public ResponseEntity<OrganisationStats> getOrganisationStats(@PathVariable Long id) {
        OrganisationStats stats = organisationService.getOrganisationStats(id);
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/{orgId}/approved-products/count")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Count published organisation products",
               description = "Count products with no moderation metadata or an APPROVED moderation status")
    public ResponseEntity<Map<String, Long>> getApprovedProductsCount(@PathVariable Long orgId) {
        long count = organisationService.getApprovedProductsCount(orgId);
        return ResponseEntity.ok(Map.of("approved_product_count", count));
    }

    // EXCEPTION HANDLER
    @ExceptionHandler({EntityNotFoundException.class, IllegalArgumentException.class})
    public ResponseEntity<String> handleBadRequests(Exception ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> handleConflict(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
    }
    
    // ===== Phase 1: Trust Features - New Endpoints =====
    
    /**
     * POST /api/organisations/{orgId}/reviews - Add a review for the organisation
     */
    @PostMapping("/{orgId}/reviews")
    @PreAuthorize("@organisationSecurity.canAccessProducts(authentication, #orgId)")
    @Operation(summary = "Add organisation review",
               description = "Add a customer review for the organisation",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Review payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                       schema = @Schema(implementation = com.mo.core.dtos.organisationsDtos.OrganisationReviewRequest.class),
                       examples = @ExampleObject(value = "{\"rating\":5,\"title\":\"Excellent seller\",\"comment\":\"Fast delivery and clear communication.\",\"is_verified_purchase\":true}")
                   )
               ),
               responses = {@ApiResponse(responseCode = "201", description = "Created"), @ApiResponse(responseCode = "400", description = "Bad Request")})
    public ResponseEntity<?> addReview(
            @PathVariable Long orgId,
            @RequestBody com.mo.core.dtos.organisationsDtos.OrganisationReviewRequest request,
            @AuthenticationPrincipal User user) {
        
        try {
            var review = organisationService.addOrganisationReview(
                orgId,
                user.getId(),
                request.getRating(),
                request.getTitle(),
                request.getComment(),
                request.isVerifiedPurchase()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(review);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
    
    /**
     * GET /api/organisations/{orgId}/reviews - List reviews for the organisation
     */
    @GetMapping("/{orgId}/reviews")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "List organisation reviews",
               description = "List customer reviews for an organisation, optionally only verified purchases",
               responses = {@ApiResponse(responseCode = "200", description = "OK")})
    public ResponseEntity<?> getReviews(
            @PathVariable Long orgId,
            @RequestParam(required = false, defaultValue = "false") boolean verifiedOnly,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "10") int size) {

        try {
            var reviewsPage = organisationService.getOrganisationReviewDtos(orgId, verifiedOnly, page, size);
            Map<String, Object> resp = new LinkedHashMap<>();
            resp.put("organisationId", orgId);
            resp.put("page", reviewsPage.getNumber());
            resp.put("size", reviewsPage.getSize());
            resp.put("totalElements", reviewsPage.getTotalElements());
            resp.put("totalPages", reviewsPage.getTotalPages());
            resp.put("content", reviewsPage.getContent());
            return ResponseEntity.ok(resp);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }
    
    /**
     * GET /api/organisations/{orgId}/ratings - Get rating summary
     */
    @GetMapping("/{orgId}/ratings")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Get rating summary",
               description = "Retrieve aggregated rating summary for the organisation",
               responses = {@ApiResponse(responseCode = "200", description = "OK")})
    public ResponseEntity<?> getRatingSummary(@PathVariable Long orgId) {
        
        try {
            var summary = organisationService.getOrganisationRatingSummary(orgId);
            return ResponseEntity.ok(summary);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }
    
    /**
     * POST /api/organisations/{orgId}/products/{productId}/submit - Submit product for validation
     */
    @PostMapping("/{orgId}/products/{productId}/submit")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Submit product for validation",
               description = "Owner or admin submits a product for moderation/validation",
               responses = {@ApiResponse(responseCode = "201", description = "Submitted")})
    public ResponseEntity<?> submitProductForValidation(
            @PathVariable Long orgId,
            @PathVariable Long productId) {
        
        try {
            var meta = organisationService.submitProductForValidation(orgId, productId);
            return ResponseEntity.status(HttpStatus.CREATED).body(meta);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
        }
    }

    /**
     * POST /api/organisations/{orgId}/validateProduct/{productId} - Approve or reject a submitted product
     */
    @PostMapping("/{orgId}/validateProduct/{productId}")
    @PreAuthorize("@organisationSecurity.canModerateOrganisation(authentication, #orgId)")
    @Operation(summary = "Validate submitted product",
               description = "Moderator approves or rejects a submitted product",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Validation payload containing 'approved' boolean and optional 'comments'",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = ProductValidationRequestDTO.class),
                                      examples = {@ExampleObject(value = "{\"approved\":true,\"comments\":\"Looks good and meets the quality rules.\"}")})
               ),
               responses = {@ApiResponse(responseCode = "200", description = "Validation applied"), @ApiResponse(responseCode = "400", description = "Bad Request"), @ApiResponse(responseCode = "404", description = "Organisation or product not found")})
    public ResponseEntity<?> validateProduct(
            @PathVariable Long orgId,
            @PathVariable Long productId,
            @RequestBody @Valid ProductValidationRequestDTO request,
            @AuthenticationPrincipal User user) {

        try {
            boolean approved = Boolean.TRUE.equals(request.getApproved());
            String comments = request.getComments();
            organisationService.validateProduct(orgId, productId, approved, comments, user.getId());
            return ResponseEntity.ok(Map.of("message", "Validation applied"));
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
    
    /**
     * POST /api/organisations/{orgId}/commission/config - Configure commissions
     */
    @PostMapping("/{orgId}/commission/config")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #orgId)")
    @Operation(summary = "Configure commission",
               description = "Set commission rates and mode for an organisation",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Commission configuration payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = CommissionConfigDTO.class),
                                      examples = {@ExampleObject(value = "{\"commission_on_publish\":500.00,\"commission_on_sale\":1200.00,\"commission_mode\":\"PERCENTAGE\"}")})
               ),
               responses = {@ApiResponse(responseCode = "200", description = "Configured"), @ApiResponse(responseCode = "404", description = "Organisation not found")})
    public ResponseEntity<?> configureCommission(
            @PathVariable Long orgId,
            @RequestBody CommissionConfigDTO request) {
        
        try {
            BigDecimal onPublish = request.getCommissionOnPublish();
            BigDecimal onSale = request.getCommissionOnSale();
            String modeStr = request.getCommissionMode();
            var mode = modeStr != null ? com.mo.core.enums.CommissionMode.valueOf(modeStr) : null;
            organisationService.configureCommission(orgId, onPublish, onSale, mode);
            return ResponseEntity.ok(Map.of("message", "Commission configured successfully"));
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
    
    /**
     * POST /api/organisations/{orgId}/guarantee - Configure guarantee policy
     */
    @PostMapping("/{orgId}/guarantee")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #orgId)")
    @Operation(summary = "Configure guarantee policy",
               description = "Create or update a guarantee policy for the organisation",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Guarantee payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = GuaranteePolicyRequestDTO.class),
                                      examples = {@ExampleObject(value = "{\"duration_months\":12,\"cost\":1500.00,\"coverage\":\"Shipping damage and fraud protection\",\"conditions\":\"Return within 30 days with proof of issue.\"}")})
               ),
               responses = {@ApiResponse(responseCode = "201", description = "Created"), @ApiResponse(responseCode = "404", description = "Organisation not found")})
    public ResponseEntity<?> configureGuarantee(
            @PathVariable Long orgId,
            @RequestBody @Valid GuaranteePolicyRequestDTO request) {
        
        try {
            var policy = organisationService.configureGuarantee(
                orgId,
                request.getDurationMonths(),
                request.getCost(),
                request.getCoverage(),
                request.getConditions()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(policy);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @PostMapping("/{orgId}/guarantee/claims")
    @Operation(summary = "Create guarantee claim",
               description = "Create a claim against a guarantee policy for an organisation product",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Guarantee claim payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = GuaranteeClaimRequestDTO.class),
                                      examples = {@ExampleObject(value = "{\"product_id\":451,\"reason\":\"Item arrived damaged.\"}")})
               ),
               responses = {@ApiResponse(responseCode = "201", description = "Created"), @ApiResponse(responseCode = "404", description = "Organisation not found")})
    public ResponseEntity<?> createGuaranteeClaim(
            @PathVariable Long orgId,
            @RequestBody @Valid GuaranteeClaimRequestDTO request) {
        try {
            var claim = organisationService.createGuaranteeClaim(orgId, request.getProductId(), request.getReason());
            return ResponseEntity.status(HttpStatus.CREATED).body(claim);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }

    @GetMapping("/{orgId}/guarantee/claims")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<?> listGuaranteeClaims(@PathVariable Long orgId) {
        var claims = organisationService.listGuaranteeClaims(orgId);
        return ResponseEntity.ok(claims);
    }

    @PostMapping("/{orgId}/guarantee/claims/{claimId}/resolve")
    @PreAuthorize("@organisationSecurity.canModerateOrganisation(authentication, #orgId)")
    @Operation(summary = "Resolve guarantee claim",
               description = "Resolve an existing guarantee claim and attach resolution notes",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Guarantee claim resolution payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = GuaranteeClaimResolveRequestDTO.class),
                                      examples = {@ExampleObject(value = "{\"resolver_id\":10,\"notes\":\"Approved refund due to damaged item.\"}")})
               ),
               responses = {@ApiResponse(responseCode = "200", description = "Resolved"), @ApiResponse(responseCode = "404", description = "Claim not found")})
    public ResponseEntity<?> resolveGuaranteeClaim(
            @PathVariable Long orgId,
            @PathVariable Long claimId,
            @RequestBody @Valid GuaranteeClaimResolveRequestDTO request) {
        try {
            var resolved = organisationService.resolveGuaranteeClaim(claimId, request.getNotes(), request.getResolverId());
            return ResponseEntity.ok(resolved);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }

    // ===== Phase 3: Escrow & Commission Workflow =====

    @PostMapping("/{orgId}/escrow")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Create escrow transaction",
               description = "Create an escrow transaction for a product sale and hold funds",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Escrow creation payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = EscrowCreateRequestDTO.class),
                                      examples = {@ExampleObject(value = "{\"product_id\":451,\"amount\":12000.00,\"currency\":\"XOF\",\"metadata\":\"{\\\"orderId\\\":\\\"ORD-1234\\\"}\"}")})
               ),
               responses = {@ApiResponse(responseCode = "201", description = "Escrow created"), @ApiResponse(responseCode = "404", description = "Organisation not found")})
    public ResponseEntity<?> createEscrow(
            @PathVariable Long orgId,
            @RequestBody @Valid EscrowCreateRequestDTO request) {
        try {
            var escrow = organisationService.createEscrow(
                orgId,
                request.getProductId(),
                request.getAmount(),
                request.getMetadata(),
                request.getCurrency()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(escrow);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }

    @PostMapping("/{orgId}/escrow/{escrowId}/release")
    @PreAuthorize("@organisationSecurity.canModerateOrganisation(authentication, #orgId)")
    @Operation(summary = "Release escrow transaction",
               description = "Release held escrow funds to the seller/recipient after verification or when conditions are met",
               responses = {@ApiResponse(responseCode = "200", description = "Escrow released"), @ApiResponse(responseCode = "404", description = "Escrow not found")})
    public ResponseEntity<?> releaseEscrow(
            @PathVariable Long orgId,
            @PathVariable Long escrowId,
            @AuthenticationPrincipal User user) {
        try {
            var escrow = organisationService.releaseEscrow(escrowId, user.getId());
            return ResponseEntity.ok(escrow);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }

    @PostMapping("/{orgId}/escrow/{escrowId}/refund")
    @PreAuthorize("@organisationSecurity.canModerateOrganisation(authentication, #orgId)")
    @Operation(summary = "Refund escrow transaction",
               description = "Refund an escrow transaction after dispute or guarantee claim resolution",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Escrow refund payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = EscrowRefundRequestDTO.class),
                                      examples = {@ExampleObject(value = "{\"reason\":\"Customer returned the item.\"}")})
               ),
               responses = {@ApiResponse(responseCode = "200", description = "Refund processed"), @ApiResponse(responseCode = "404", description = "Escrow transaction not found")})
    public ResponseEntity<?> refundEscrow(
            @PathVariable Long orgId,
            @PathVariable Long escrowId,
            @RequestBody @Valid EscrowRefundRequestDTO request) {
        try {
            var escrow = organisationService.refundEscrow(escrowId, request.getReason());
            return ResponseEntity.ok(escrow);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }

    @GetMapping("/{orgId}/escrows")
    @PreAuthorize("@organisationSecurity.canAccessProducts(authentication, #orgId)")
    @Operation(summary = "List escrow transactions",
               description = "Retrieve escrow transactions for the organisation",
               responses = {@ApiResponse(responseCode = "200", description = "Escrow list returned",
                   content = @Content(mediaType = "application/json",
                       array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @Schema(implementation = EscrowTransactionDTO.class)),
                       examples = @ExampleObject(value = "[{\"id\":101,\"product_id\":451,\"amount\":12000.00,\"status\":\"HELD\",\"metadata\":\"{\\\"orderId\\\":\\\"ORD-1234\\\"}\",\"created_at\":\"2026-07-20T10:00:00Z\",\"released_at\":null}]")
                   )
               )})
    public ResponseEntity<List<EscrowTransactionDTO>> getOrganisationEscrows(@PathVariable Long orgId) {
        List<EscrowTransactionDTO> escrows = organisationService.getEscrowTransactionsByOrganisation(orgId).stream()
                .map(this::toEscrowTransactionDTO)
                .collect(Collectors.toList());
        return ResponseEntity.ok(escrows);
    }

    private EscrowTransactionDTO toEscrowTransactionDTO(com.mo.core.model.organisations.EscrowTransaction escrow) {
        EscrowTransactionDTO dto = new EscrowTransactionDTO();
        dto.setId(escrow.getId());
        dto.setProductId(escrow.getProductId());
        dto.setAmount(escrow.getAmount());
        dto.setStatus(escrow.getStatus() != null ? escrow.getStatus().name() : null);
        dto.setMetadata(escrow.getMetadata());
        dto.setCreatedAt(escrow.getCreatedAt());
        dto.setReleasedAt(escrow.getReleasedAt());
        return dto;
    }

    @GetMapping("/{orgId}/moderation-queue")
    @PreAuthorize("@organisationSecurity.canModerateOrganisation(authentication, #orgId)")
    @Operation(summary = "Get moderation queue", description = "Return the current moderation queue for organisation content")
    public ResponseEntity<?> getModerationQueue(@PathVariable Long orgId) {
        var queue = organisationService.getModerationQueue();
        return ResponseEntity.ok(queue);
    }

    @GetMapping("/{orgId}/sla-exceeded")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #orgId)")
    @Operation(summary = "Get SLA exceeded items", description = "Return organisation items that have exceeded SLA thresholds")
    public ResponseEntity<?> getSlaExceeded(@PathVariable Long orgId) {
        var items = organisationService.getSlaExceededItems();
        return ResponseEntity.ok(items);
    }

    // Webhook subscription management
    @PostMapping("/{orgId}/webhooks")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Create webhook subscription",
               description = "Create a webhook subscription for organisation events such as validation or escrow updates",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Webhook subscription payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = WebhookSubscriptionRequestDTO.class),
                                      examples = {@ExampleObject(value = "{\"url\":\"https://example.com/webhook\",\"event_types\":\"PENDING,RELEASE,REFUND\",\"secret\":\"super-secret\"}")})
               ),
               responses = {@ApiResponse(responseCode = "201", description = "Webhook created"), @ApiResponse(responseCode = "400", description = "Bad Request")})
    public ResponseEntity<?> createWebhookSubscription(
            @PathVariable Long orgId,
            @RequestBody @Valid WebhookSubscriptionRequestDTO request) {
        try {
            String url = request.getUrl();
            String eventTypes = request.getEventTypes();
            String secret = request.getSecret();
            com.mo.core.model.organisations.WebhookSubscription sub = webhookService.createSubscription(orgId, url, eventTypes, secret);
            return ResponseEntity.status(HttpStatus.CREATED).body(sub);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @GetMapping("/{orgId}/webhooks")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "List webhook subscriptions", description = "List webhook subscriptions configured for the organisation")
    public ResponseEntity<?> listWebhookSubscriptions(@PathVariable Long orgId) {
        var subs = webhookService.listSubscriptions(orgId);
        return ResponseEntity.ok(subs);
    }

    @DeleteMapping("/{orgId}/webhooks/{id}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Delete webhook subscription", description = "Remove an organisation webhook subscription")
    public ResponseEntity<?> deleteWebhookSubscription(@PathVariable Long orgId, @PathVariable Long id) {
        try {
            webhookService.deactivateSubscription(orgId, id);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }
    
    @PostMapping("/{orgId}/needs/bulk")
    @PreAuthorize("@organisationSecurity.canPublishNeed(authentication, #orgId)")
    @Transactional
    public ResponseEntity<?> createNeedsForOrganisation(
            @PathVariable Long orgId,
            @RequestBody @Valid BulkNeedsForOrganisationRequest request,
            @AuthenticationPrincipal User currentUser) {

        log.info("➡️ Creating {} needs for organisation {} by user {}", request.needs().size(), orgId, currentUser.getId());

        Organisation organisation = organisationService.getOrganisationById(orgId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));

        List<AbstractUserNeed> savedNeeds = new ArrayList<>();

        for (AbstractUserNeedDto dto : request.needs()) {
            if (dto == null) {
                log.warn("Invalid need payload, skipping.");
                continue;
            }

            if (dto.getUserId() != null && !dto.getUserId().equals(currentUser.getId())) {
                throw new AccessDeniedException("The user_id in the payload does not match the authenticated user");
            }

            dto.setUserId(currentUser.getId());
            AbstractUserNeed savedNeed = userNeedService.createFromDto(dto);
            organisationPolicyService.validateNeed(orgId, savedNeed);
            savedNeed.setUser(currentUser);
            savedNeed = userNeedService.createNeed(savedNeed);
            organisation.addNeed(savedNeed);
            savedNeeds.add(savedNeed);
        }

        organisationService.save(organisation);

        List<Map<String, Object>> savedNeedResponses = new ArrayList<>();
        for (AbstractUserNeed savedNeed : savedNeeds) {
            Map<String, Object> needResponse = new LinkedHashMap<>();
            needResponse.put("savedNeed", needmapper.mapToDto(savedNeed));
            needResponse.put("matchingProducts", userNeedService.searchMatchingProducts(savedNeed));
            savedNeedResponses.add(needResponse);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("organisationId", orgId);
        resp.put("savedNeeds", savedNeedResponses);
        resp.put("savedNeedIds", savedNeeds.stream().map(AbstractUserNeed::getId).toList());
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    @GetMapping("/{orgId}/needs")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Get organisation needs",
               description = "Retrieve paginated list of needs for the specified organisation",
               responses = {@ApiResponse(responseCode = "200", description = "OK")})
    public ResponseEntity<?> getOrganisationNeeds(
            @PathVariable Long orgId,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "10") int size) {

        try {
            Organisation organisation = organisationService.getOrganisationById(orgId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));
            
            List<AbstractUserNeed> allNeeds = new ArrayList<>(organisation.getNeeds());
            
            // Manual pagination
            int start = page * size;
            int end = Math.min(start + size, allNeeds.size());
            List<AbstractUserNeed> pageNeeds = allNeeds.subList(start, end);
            
            Map<String, Object> resp = new LinkedHashMap<>();
            resp.put("organisationId", orgId);
            resp.put("page", page);
            resp.put("size", size);
            resp.put("totalElements", allNeeds.size());
            resp.put("totalPages", (int) Math.ceil((double) allNeeds.size() / size));
            resp.put("content", pageNeeds.stream().map(needmapper::mapToDto).collect(Collectors.toList()));
            
            return ResponseEntity.ok(resp);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        }
    }

    @PatchMapping("/{orgId}/products/{productId}/certify")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Certify a product for the organisation",
               description = "Owner or admin can certify or uncertify a product attached to the organisation",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Certification payload with a boolean 'certified' field",
                   required = true,
                   content = @Content(mediaType = "application/json",
                       examples = @ExampleObject(value = "{\"certified\": true}")))
    )
    public ResponseEntity<?> certifyProduct(
            @PathVariable Long orgId,
            @PathVariable Long productId,
            @RequestBody Map<String, Boolean> request) {

        try {
            Boolean certified = request.get("certified");
            if (certified == null) {
                return ResponseEntity.badRequest().body(Map.of("message", "Field 'certified' is required"));
            }

            AbstractProduct product = organisationService.certifyProduct(orgId, productId, certified);
            return ResponseEntity.ok(product);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
        }
    }

    /**
     * POST /api/organisations/{orgId}/auctions - Create an auction for the organisation
     */
    @PostMapping("/{orgId}/auctions")
    @PreAuthorize("@organisationSecurity.canCreateAuction(authentication, #orgId)")
    @Operation(summary = "Create auction",
               description = "Create a new auction for the organisation, attached to a specific need",
               requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                   description = "Auction creation payload",
                   required = true,
                   content = @Content(mediaType = "application/json",
                                      schema = @Schema(implementation = AuctionRequest.class),
                                      examples = @ExampleObject(value = "{\"needId\":123,\"startingBid\":1000,\"reservePrice\":1500,\"endTime\":\"2023-12-31T23:59:59Z\"}")
                   )
               ),
               responses = {@ApiResponse(responseCode = "201", description = "Auction created"), @ApiResponse(responseCode = "404", description = "Organisation or need not found")})
    public ResponseEntity<?> createAuction(
            @PathVariable Long orgId,
            @RequestBody @Valid AuctionRequest request,
            @AuthenticationPrincipal User user) {

        try {
            // Validate and create the auction
            Auction auction = auctionService.createAuctionForOrganisation(orgId, request, user.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(auction);
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @PutMapping("/{orgId}/products/{productId}")
    @PreAuthorize("@organisationSecurity.isAllowedToAddProduct(authentication, #orgId)")
    @Operation(summary = "Update organisation product",
               description = "Update a product attached to an organisation and return it with matching needs")
    public ResponseEntity<?> updateProductInOrganisation(
            @PathVariable Long orgId,
            @PathVariable Long productId,
            @RequestBody @Valid AbstractProductDto productDto,
            @AuthenticationPrincipal User user) {

        Organisation organisation = organisationService.getOrganisationById(orgId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));
        boolean attached = organisation.getProducts().stream()
            .anyMatch(product -> product.getId().equals(productId));
        if (!attached) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product is not attached to organisation");
        }

        AbstractProduct updatedProduct = productService.updateFromDto(productId, productDto);
        Map<String, Object> matchResults = productService.searchMatchingNeeds(updatedProduct);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> strictMatches = (List<Map<String, Object>>) matchResults.getOrDefault("strictlyMatchingNeeds", List.of());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> similarMatches = (List<Map<String, Object>>) matchResults.getOrDefault("similarNeeds", List.of());

        OrganisationWithProductsDTO response = OrganisationWithProductsDTO.builder()
            .organisation(orgProductMapper.toDto(organisation))
            .organisationId(orgId)
            .savedProduct(mapperVisitor.mapToDto(updatedProduct))
            .strictlyMatchingNeeds(strictMatches)
            .similarNeeds(similarMatches)
            .products(organisation.getProducts().stream().map(mapperVisitor::mapToDto).collect(Collectors.toSet()))
            .build();

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{orgId}/needs/{needId}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Update organisation need",
               description = "Update a need attached to an organisation and return it with matching products")
    public ResponseEntity<?> updateNeedInOrganisation(
            @PathVariable Long orgId,
            @PathVariable Long needId,
            @RequestBody @Valid AbstractUserNeedDto needDto,
            @AuthenticationPrincipal User currentUser) {

        Organisation organisation = organisationService.getOrganisationById(orgId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));
        boolean attached = organisation.getNeeds().stream()
            .anyMatch(need -> need.getId().equals(needId));
        if (!attached) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Need is not attached to organisation");
        }

        if (needDto.getUserId() != null && !needDto.getUserId().equals(currentUser.getId())) {
            throw new AccessDeniedException("The user_id in the payload does not match the authenticated user");
        }
        needDto.setUserId(currentUser.getId());

        AbstractUserNeed updatedNeed = userNeedService.updateFromDto(needId, needDto);
        List<Map<String, Object>> matchingProducts = userNeedService.searchMatchingProducts(updatedNeed);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("organisationId", orgId);
        response.put("savedNeed", needmapper.mapToDto(updatedNeed));
        response.put("matchingProducts", matchingProducts);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{orgId}/needs")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Transactional
    @Operation(summary = "Create need for organisation",
               description = "Create and attach a need to an organisation and return matching products")
    public ResponseEntity<?> createNeedInOrganisation(
            @PathVariable Long orgId,
            @RequestBody @Valid AbstractUserNeedDto needDto,
            @AuthenticationPrincipal User currentUser) {

        Organisation organisation = organisationService.getOrganisationById(orgId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisation not found"));

        if (needDto.getUserId() != null && !needDto.getUserId().equals(currentUser.getId())) {
            throw new AccessDeniedException("The user_id in the payload does not match the authenticated user");
        }
        needDto.setUserId(currentUser.getId());

        AbstractUserNeed savedNeed = userNeedService.createFromDto(needDto);
        savedNeed.setUser(currentUser);
        savedNeed = userNeedService.createNeed(savedNeed);
        organisation.addNeed(savedNeed);
        organisationService.save(organisation);

        List<Map<String, Object>> matchingProducts = userNeedService.searchMatchingProducts(savedNeed);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("organisationId", orgId);
        response.put("savedNeed", needmapper.mapToDto(savedNeed));
        response.put("matchingProducts", matchingProducts);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ORGANISATION POLICY MANAGEMENT
    @PutMapping("/{orgId}/policy")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<Organisation> updatePolicy(@PathVariable Long orgId,
                                                    @RequestBody @Valid OrganisationPolicyRequest request) {
        return ResponseEntity.ok(organisationPolicyService.updatePolicy(orgId, request));
    }

    @GetMapping("/{orgId}/terms")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    public ResponseEntity<?> getTerms(@PathVariable Long orgId) {
        return ResponseEntity.ok(organisationPolicyService.getTerms(orgId));
    }

    @PostMapping("/{orgId}/terms")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<?> createTerms(@PathVariable Long orgId,
                                         @RequestBody @Valid OrganisationLegalTermsRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(organisationPolicyService.createTerms(orgId, request));
    }

    @PutMapping("/{orgId}/terms/{termsId}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<?> updateTerms(@PathVariable Long orgId,
                                         @PathVariable Long termsId,
                                         @RequestBody @Valid OrganisationLegalTermsRequest request) {
        return ResponseEntity.ok(organisationPolicyService.updateTerms(orgId, termsId, request));
    }

    @DeleteMapping("/{orgId}/terms/{termsId}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<Void> deleteTerms(@PathVariable Long orgId, @PathVariable Long termsId) {
        organisationPolicyService.deleteTerms(orgId, termsId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{orgId}/terms/{termsId}/accept")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> acceptTerms(@PathVariable Long orgId,
                                         @PathVariable Long termsId,
                                         @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(organisationPolicyService.acceptTerms(orgId, termsId, user.getId()));
    }

    @GetMapping("/{orgId}/terms/status")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getTermsStatus(@PathVariable Long orgId,
                                            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(organisationPolicyService.getTermsStatus(orgId, user.getId()));
    }

    @PostMapping("/{orgId}/terms/accept-required")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> acceptRequiredTerms(@PathVariable Long orgId,
                                                 @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(organisationPolicyService.acceptRequiredTerms(orgId, user.getId()));
    }

    @GetMapping("/{orgId}/benefits")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    public ResponseEntity<?> getBenefits(@PathVariable Long orgId) {
        return ResponseEntity.ok(organisationPolicyService.getBenefits(orgId));
    }

    @PostMapping("/{orgId}/benefits")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<?> createBenefit(@PathVariable Long orgId,
                                           @RequestBody @Valid OrganisationBenefitRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(organisationPolicyService.createBenefit(orgId, request));
    }

    @PutMapping("/{orgId}/benefits/{benefitId}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<?> updateBenefit(@PathVariable Long orgId,
                                           @PathVariable Long benefitId,
                                           @RequestBody @Valid OrganisationBenefitRequest request) {
        return ResponseEntity.ok(organisationPolicyService.updateBenefit(orgId, benefitId, request));
    }

    @DeleteMapping("/{orgId}/benefits/{benefitId}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    public ResponseEntity<Void> deleteBenefit(@PathVariable Long orgId, @PathVariable Long benefitId) {
        organisationPolicyService.deleteBenefit(orgId, benefitId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{orgId}/needs/{needId}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Detach need from organisation",
               description = "Remove the need-to-organisation association without deleting the need itself")
    public ResponseEntity<Void> detachNeedFromOrganisation(
            @PathVariable Long orgId,
            @PathVariable Long needId) {
        organisationService.removeNeedFromOrganisation(orgId, needId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{orgId}/auctions/{auctionId}")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Delete auction from organisation",
               description = "Delete an auction whose underlying need is linked to the organisation")
    public ResponseEntity<Void> deleteAuctionFromOrganisation(
            @PathVariable Long orgId,
            @PathVariable Long auctionId) {
        Organisation organisation = organisationService.getOrganisationById(orgId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        Auction auction = auctionService.findById(auctionId)
            .orElseThrow(() -> new EntityNotFoundException("Auction not found"));

        boolean linkedToOrganisation = auction.getNeed() != null
            && organisation.getNeeds().stream()
                .anyMatch(need -> need.getId().equals(auction.getNeed().getId()));

        if (!linkedToOrganisation) {
            throw new EntityNotFoundException("Auction not linked to organisation");
        }

        auctionService.delete(auctionId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{orgId}/auctions/{auctionId}/detach")
    @PreAuthorize("@organisationSecurity.isOwnerOrAdmin(authentication, #orgId)")
    @Operation(summary = "Detach auction from organisation",
               description = "Remove the organisation link while keeping the auction and need")
    public ResponseEntity<Void> detachAuctionFromOrganisation(
            @PathVariable Long orgId,
            @PathVariable Long auctionId) {
        organisationService.detachAuctionFromOrganisation(orgId, auctionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{orgId}/auctions")
    @PreAuthorize("@organisationSecurity.canViewOrganisation(authentication, #orgId)")
    @Operation(summary = "Get organisation auctions",
               description = "Return all auctions linked to needs belonging to the organisation")
    public ResponseEntity<?> getOrganisationAuctions(@PathVariable Long orgId) {
        Organisation organisation = organisationService.getOrganisationById(orgId)
            .orElseThrow(() -> new EntityNotFoundException("Organisation not found"));

        List<Auction> auctions = organisationService.getAuctionsByOrganisation(orgId);
        List<Map<String, Object>> auctionDtos = auctions.stream().map(auction -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", auction.getId());
            item.put("startedAt", auction.getStartedAt());
            item.put("endAt", auction.getEndAt());
            item.put("isActived", auction.isActived());
            item.put("createdAt", auction.getCreatedAt());
            item.put("updatedAt", auction.getUpdatedAt());
            item.put("need", auction.getNeed() != null ? needmapper.mapToDto(auction.getNeed()) : null);
            item.put("technicalSheet", auction.getTechnicalSheet());
            return item;
        }).toList();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("organisationId", orgId);
        response.put("organisationName", organisation.getName());
        response.put("totalElements", auctionDtos.size());
        response.put("content", auctionDtos);

        return ResponseEntity.ok(response);
    }
}
