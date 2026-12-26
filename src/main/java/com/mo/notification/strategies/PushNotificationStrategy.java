package com.mo.notification.strategies;

import org.springframework.stereotype.Service;

import com.mo.core.dtos.NotificationData;
import com.mo.notification.services.NotificationMessageLocalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class PushNotificationStrategy implements NotificationStrategy<NotificationData> {

    @Override
    public void send(NotificationData payload) {
        try {
        	log.warn("[PUSH] DEBUT DU TAITEMENT DE L'ENVOIE.");
            // Exemple simple avec un titre et un corps
            String title = NotificationMessageLocalizer.emailSubject(payload);
            String body = NotificationMessageLocalizer.whatsappOrSmsMessage(payload);

            // Ici tu dois construire le message via l’API Firebase
            log.info("[PUSH][FCM] Titre: {}, Message: {}", title, body);
            // sendToDevice(token, title, body); // méthode fictive
        } catch (Exception e) {
            log.error("[PUSH][FCM] Erreur lors de l'envoi de la notification push", e);
        }
    }

    @Override
    public String channel() {
        return "PUSH";
    }
    
    @Override
    public Class<NotificationData> getSupportedType() {
        return NotificationData.class;
    }
}

