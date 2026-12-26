package com.mo.notification.strategies;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.mo.core.dtos.NotificationData;
import com.mo.notification.services.NotificationMessageLocalizer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class WhatsAppNotificationStrategy implements NotificationStrategy<NotificationData> {

    private final RestTemplate restTemplate;

    @Value("${notification.whatsapp.enabled:false}")
    private boolean enabled;

    @Value("${notification.whatsapp.phone-number-id:}")
    private String phoneNumberId;

    @Value("${notification.whatsapp.access-token:}")
    private String accessToken;

    @Value("${notification.whatsapp.api-version:v22.0}")
    private String apiVersion;

    @Override
    public void send(NotificationData payload) {
        if (!enabled) {
            log.debug("[WHATSAPP] Notification désactivée");
            return;
        }

        String to = normalizePhone(payload.getUserPhoneNumber());
        if (to.isEmpty()) {
            log.warn("[WHATSAPP] Aucun numéro WhatsApp valide défini");
            return;
        }

        if (phoneNumberId == null || phoneNumberId.isBlank()
                || accessToken == null || accessToken.isBlank()
                || accessToken.equals("change-me")) {
            log.warn("[WHATSAPP] Configuration Cloud API incomplète");
            return;
        }

        String body = buildMessage(payload);
        Map<String, Object> text = new LinkedHashMap<>();
        text.put("preview_url", true);
        text.put("body", body);

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("messaging_product", "whatsapp");
        request.put("recipient_type", "individual");
        request.put("to", to);
        request.put("type", "text");
        request.put("text", text);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(accessToken);

        String url = "https://graph.facebook.com/"
                + apiVersion + "/" + phoneNumberId + "/messages";

        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    url,
                    new HttpEntity<>(request, headers),
                    String.class
            );
            log.info("[WHATSAPP][Cloud API] Message envoyé à {} : status={}", to, response.getStatusCode().value());
        } catch (Exception e) {
            log.error("[WHATSAPP][Cloud API] Erreur lors de l'envoi du message", e);
        }
    }

    private String buildMessage(NotificationData payload) {
        return NotificationMessageLocalizer.whatsappOrSmsMessage(payload);
    }

    private String normalizePhone(String phone) {
        if (phone == null) {
            return "";
        }
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.startsWith("00") && digits.length() > 2) {
            digits = digits.substring(2);
        }
        return digits;
    }

    @Override
    public String channel() {
        return "WHATSAPP";
    }

    @Override
    public Class<NotificationData> getSupportedType() {
        return NotificationData.class;
    }
}
