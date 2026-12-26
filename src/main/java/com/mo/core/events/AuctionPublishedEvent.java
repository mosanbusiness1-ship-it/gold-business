package com.mo.core.events;

import org.springframework.context.ApplicationEvent;

import com.mo.core.model.auctions.Auction;

import lombok.Getter;

@Getter
public class AuctionPublishedEvent extends ApplicationEvent {

    private static final long serialVersionUID = 1L;
    private final Auction auction;

    public AuctionPublishedEvent(Object source, Auction auction) {
        super(source);
        this.auction = auction;
    }
}
