package com.mo.core.events;

import org.springframework.context.ApplicationEvent;

import com.mo.core.model.needs.AbstractUserNeed;

import lombok.Getter;

@Getter
public class NeedPublishedEvent extends ApplicationEvent {

    private static final long serialVersionUID = 1L;
    private final AbstractUserNeed need;

    public NeedPublishedEvent(Object source, AbstractUserNeed need) {
        super(source);
        this.need = need;
    }
}
