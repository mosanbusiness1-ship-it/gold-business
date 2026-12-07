package com.mo.core.dtos.organisationsDtos;

import com.mo.core.enums.*;

import java.util.Set;

public record OrganisationPolicyRequest(
        Set<ProductType> supportedProductTypes,
        Set<NeedType> supportedNeedTypes,
        Set<NeedType> supportedAuctionTypes,
        Set<VehicleType> supportedVehicleTypes,
        Set<ElectronicType> supportedElectronicTypes,
        Set<FashionType> supportedFashionTypes,
        Set<FoodCategory> supportedFoodCategories,
        Set<RealEstateType> supportedRealEstateTypes
) {}
