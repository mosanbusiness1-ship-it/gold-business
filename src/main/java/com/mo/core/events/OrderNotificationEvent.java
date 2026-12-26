package com.mo.core.events;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.context.ApplicationEvent;

import com.mo.core.enums.Currency;
import com.mo.core.enums.OrderStatus;

import lombok.Getter;

@Getter
public class OrderNotificationEvent extends ApplicationEvent {

    private static final long serialVersionUID = 1L;

    private final Long orderId;
    private final String action;
    private final String reason;
    private final OrderStatus status;
    private final BigDecimal totalAmount;
    private final Currency currency;
    private final List<OrderNotificationRecipient> recipients;

    public OrderNotificationEvent(Object source, Long orderId, String action, String reason,
                                  OrderStatus status, BigDecimal totalAmount, Currency currency,
                                  List<OrderNotificationRecipient> recipients) {
        super(source);
        this.orderId = orderId;
        this.action = action;
        this.reason = reason;
        this.status = status;
        this.totalAmount = totalAmount;
        this.currency = currency;
        this.recipients = recipients == null ? new ArrayList<>() : List.copyOf(recipients);
    }

    @Getter
    public static class OrderNotificationRecipient {
        private final String partyType;
        private final String name;
        private final String email;
        private final String phoneNumber;
        private final String language;

        public OrderNotificationRecipient(String partyType, String name, String email, String phoneNumber, String language) {
            this.partyType = partyType;
            this.name = name;
            this.email = email;
            this.phoneNumber = phoneNumber;
            this.language = language;
        }
    }
}
