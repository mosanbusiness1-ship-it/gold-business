package com.mo.notification.listeners;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.mo.core.dtos.NotificationData;
import com.mo.core.events.OrderNotificationEvent;
import com.mo.notification.services.NotificationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNotificationListener {

    private final NotificationService notificationService;

    @Async("taskExecutor")
    @EventListener
    public void onOrderNotification(OrderNotificationEvent event) {
        for (OrderNotificationEvent.OrderNotificationRecipient recipient : event.getRecipients()) {
            NotificationData data = new NotificationData();
            data.setUserName(recipient.getName());
            data.setUserFullName(recipient.getName());
            data.setUserEmail(recipient.getEmail());
            data.setUserPhoneNumber(recipient.getPhoneNumber());
            data.setUserLanguage(recipient.getLanguage());
            data.setProductName(orderLabel(event.getOrderId(), recipient.getLanguage()));
            data.setProductQuantity(1);
            data.setProductAmount(event.getTotalAmount());
            data.setProductCurrency(event.getCurrency());
            data.setEventType("order_event");
            data.setMatchType(event.getStatus().name());
            data.setDetails(buildDetails(event, recipient.getPartyType(), recipient.getLanguage()));

            notificationService.notifyAllChannels(data);
        }

        log.info("[ORDER NOTIFICATION] Événement {} traité pour la commande #{}", event.getAction(), event.getOrderId());
    }

    private String buildDetails(OrderNotificationEvent event, String partyType, String language) {
        String tag = language == null ? "fr" : language.toLowerCase(java.util.Locale.ROOT).split("[-_]", 2)[0];

        if ("en".equals(tag)) {
            StringBuilder details = new StringBuilder()
                    .append("Order #").append(event.getOrderId())
                    .append(" — Action: ").append(event.getAction())
                    .append(" — Status: ").append(event.getStatus());
            if (event.getReason() != null && !event.getReason().isBlank()) {
                details.append(" — Reason: ").append(event.getReason());
            }
            details.append(" — Recipient: ").append(partyType);
            return details.toString();
        }

        if ("es".equals(tag)) {
            StringBuilder details = new StringBuilder()
                    .append("Pedido #").append(event.getOrderId())
                    .append(" — Acción: ").append(event.getAction())
                    .append(" — Estado: ").append(event.getStatus());
            if (event.getReason() != null && !event.getReason().isBlank()) {
                details.append(" — Motivo: ").append(event.getReason());
            }
            details.append(" — Destinatario: ").append(partyType);
            return details.toString();
        }

        StringBuilder details = new StringBuilder()
                .append("Commande #").append(event.getOrderId())
                .append(" — Action: ").append(event.getAction())
                .append(" — Statut: ").append(event.getStatus());
        if (event.getReason() != null && !event.getReason().isBlank()) {
            details.append(" — Motif: ").append(event.getReason());
        }
        details.append(" — Destinataire: ").append(partyType);
        return details.toString();
    }

    private String orderLabel(Long orderId, String language) {
        String tag = language == null ? "fr" : language.toLowerCase(java.util.Locale.ROOT).split("[-_]", 2)[0];
        if ("en".equals(tag)) return "Order #" + orderId;
        if ("es".equals(tag)) return "Pedido #" + orderId;
        return "Commande #" + orderId;
    }
}
