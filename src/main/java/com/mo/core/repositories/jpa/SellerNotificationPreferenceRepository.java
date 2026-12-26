package com.mo.core.repositories.jpa;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mo.core.model.users.SellerNotificationPreference;

public interface SellerNotificationPreferenceRepository extends JpaRepository<SellerNotificationPreference, Long> {
    Optional<SellerNotificationPreference> findByUserId(Long userId);
}
