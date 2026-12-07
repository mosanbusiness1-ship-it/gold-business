package com.mo.core.model.organisations;

import com.mo.auth.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "organisation_legal_terms_acceptance",
       uniqueConstraints = @UniqueConstraint(name = "uk_terms_user_version",
               columnNames = {"terms_id", "user_id", "accepted_version"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganisationLegalTermsAcceptance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "terms_id", nullable = false)
    private OrganisationLegalTerms terms;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "accepted_version", nullable = false)
    private int acceptedVersion;

    @Column(nullable = false)
    private LocalDateTime acceptedAt;
}
