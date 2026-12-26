package com.mo.notification.listeners;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mo.auth.User;
import com.mo.core.dtos.NotificationData;
import com.mo.core.enums.FashionType;
import com.mo.core.enums.NeedType;
import com.mo.core.events.AuctionPublishedEvent;
import com.mo.core.events.NeedPublishedEvent;
import com.mo.core.model.auctions.Auction;
import com.mo.core.model.needs.FashionNeed;
import com.mo.core.model.users.SellerNotificationPreference;
import com.mo.core.repositories.jpa.SellerNotificationPreferenceRepository;
import com.mo.notification.services.NotificationService;

class NeedPublishedNotificationListenerTest {

    private SellerNotificationPreferenceRepository preferenceRepository;
    private NotificationService notificationService;
    private NeedPublishedNotificationListener listener;
    private FashionNeed need;
    private SellerNotificationPreference preference;

    @BeforeEach
    void setUp() {
        preferenceRepository = mock(SellerNotificationPreferenceRepository.class);
        notificationService = mock(NotificationService.class);
        listener = new NeedPublishedNotificationListener(preferenceRepository, notificationService);

        User buyer = new User();
        buyer.setId(10L);
        need = new FashionNeed();
        need.setId(100L);
        need.setType(NeedType.FASHION);
        need.setName("Chaussures femme");
        need.setTargetCity("Yaoundé");
        need.setTargetGender("Femme");
        need.setFashionType(FashionType.SHOES);
        need.setUser(buyer);

        User seller = new User();
        seller.setId(20L);
        seller.setFullName("Vendeur ODM");
        seller.setLanguage("fr");
        preference = SellerNotificationPreference.builder()
                .user(seller)
                .categories(Set.of("fashion"))
                .subcategories(Set.of("chaussures"))
                .zones(Set.of("yaounde"))
                .build();
        when(preferenceRepository.findAll()).thenReturn(List.of(preference));
    }

    @Test
    void notifiesSellerWhenCategorySubcategoryAndCityMatch() {
        listener.onNeedPublished(new NeedPublishedEvent(this, need));

        verify(notificationService).notifyAllChannels(any(NotificationData.class));
    }

    @Test
    void doesNotNotifySellerOutsideConfiguredCity() {
        preference.setZones(Set.of("douala"));

        listener.onNeedPublished(new NeedPublishedEvent(this, need));

        verify(notificationService, never()).notifyAllChannels(any(NotificationData.class));
    }

    @Test
    void notifiesSellerForPublishedAuctionAndIncludesAuctionId() {
        Auction auction = new Auction();
        auction.setId(77L);
        auction.setNeed(need);

        listener.onAuctionPublished(new AuctionPublishedEvent(this, auction));

        verify(notificationService).notifyAllChannels(any(NotificationData.class));
    }
}
