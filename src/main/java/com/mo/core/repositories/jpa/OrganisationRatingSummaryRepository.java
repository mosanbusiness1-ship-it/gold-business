package com.mo.core.repositories.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.mo.core.model.organisations.OrganisationRatingSummary;

@Repository
public interface OrganisationRatingSummaryRepository extends JpaRepository<OrganisationRatingSummary, Long> {

	@Modifying
	@Query(value = """
		INSERT INTO organisation_rating_summary (
			organisation_id,
			average_customer_score,
			total_customer_reviews,
			verified_purchase_reviews,
			updated_at
		) VALUES (
			:organisationId,
			:averageCustomerScore,
			:totalCustomerReviews,
			:verifiedPurchaseReviews,
			CURRENT_TIMESTAMP
		)
		ON CONFLICT (organisation_id) DO UPDATE SET
			average_customer_score = EXCLUDED.average_customer_score,
			total_customer_reviews = EXCLUDED.total_customer_reviews,
			verified_purchase_reviews = EXCLUDED.verified_purchase_reviews,
			updated_at = CURRENT_TIMESTAMP
		""", nativeQuery = true)
	void upsertCustomerReviewSummary(
		@Param("organisationId") Long organisationId,
		@Param("averageCustomerScore") double averageCustomerScore,
		@Param("totalCustomerReviews") int totalCustomerReviews,
		@Param("verifiedPurchaseReviews") int verifiedPurchaseReviews);

	@Modifying
	@Query(value = """
		INSERT INTO organisation_rating_summary (
			organisation_id,
			average_org_score,
			total_products_scored,
			updated_at
		) VALUES (
			:organisationId,
			:averageOrgScore,
			:totalProductsScored,
			CURRENT_TIMESTAMP
		)
		ON CONFLICT (organisation_id) DO UPDATE SET
			average_org_score = EXCLUDED.average_org_score,
			total_products_scored = EXCLUDED.total_products_scored,
			updated_at = CURRENT_TIMESTAMP
		""", nativeQuery = true)
	void upsertProductReviewSummary(
		@Param("organisationId") Long organisationId,
		@Param("averageOrgScore") double averageOrgScore,
		@Param("totalProductsScored") int totalProductsScored);
}
