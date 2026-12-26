package com.mo.notification.observers;

import org.springframework.context.ApplicationListener;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.mo.core.dtos.NotificationData;
import com.mo.notification.events.NotificationEvent;
import com.mo.notification.strategies.WhatsAppNotificationStrategy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@Order(4)
@RequiredArgsConstructor
public class WhatsAppObserver implements ApplicationListener<NotificationEvent> {

    private final WhatsAppNotificationStrategy whatsappStrategy;

    @Async("taskExecutor")
    @Override
    public void onApplicationEvent(NotificationEvent event) {
        Object rawData = event.getData();

        try {
            if (rawData instanceof NotificationData data) {
                log.debug("[WHATSAPP OBSERVER] Début d'envoi pour user={}", data.getUserName());
                whatsappStrategy.send(data);
                log.debug("[WHATSAPP OBSERVER] Traitement terminé");
            } else {
                log.warn("[WHATSAPP OBSERVER] Type de données non supporté : {}", rawData.getClass().getName());
            }
        } catch (Exception e) {
            log.error("[WHATSAPP OBSERVER] Erreur lors de l'envoi WhatsApp", e);
        }
    }
}
