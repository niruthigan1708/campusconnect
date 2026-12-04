package com.campusconnect.dto.event;

import org.springframework.data.domain.Sort;

/**
 * Orderings offered by the public event listing. Sorting has to happen in the
 * database: sorting one page in the browser only reorders the 12 events on it.
 * Every order ends with {@code id} so events sharing a date and start time keep
 * a stable position and never repeat or disappear between pages.
 */
public enum EventOrder {
    /** Soonest first (default). */
    DATE_ASC(Sort.by(Sort.Order.asc("eventDate"), Sort.Order.asc("startTime"), Sort.Order.asc("id"))),
    /** Furthest in the future first. */
    DATE_DESC(Sort.by(Sort.Order.desc("eventDate"), Sort.Order.desc("startTime"), Sort.Order.desc("id")));

    private final Sort sort;

    EventOrder(Sort sort) {
        this.sort = sort;
    }

    public Sort toSort() {
        return sort;
    }
}
