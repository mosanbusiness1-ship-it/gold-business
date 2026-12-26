package com.mo.core.model.users;

import java.util.HashSet;
import java.util.Set;

import com.mo.auth.User;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "seller_notification_preferences")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SellerNotificationPreference {

    @Id
    private Long id;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "seller_notification_categories", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "product_type", nullable = false)
    private Set<String> categories = new HashSet<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "seller_notification_subcategories", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "subcategory", nullable = false)
    private Set<String> subcategories = new HashSet<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "seller_notification_zones", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "zone", nullable = false)
    private Set<String> zones = new HashSet<>();

}
