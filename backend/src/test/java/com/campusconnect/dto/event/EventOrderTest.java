package com.campusconnect.dto.event;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventOrderTest {

    /**
     * Pagination is only stable if the ORDER BY is unique. Tied rows come back
     * in whatever order the database likes, which can differ between the
     * queries for page 1 and page 2. On small tables PostgreSQL happens to
     * return ties in id order, so EventListingIntegrationTest can't catch a
     * missing tie-breaker; this test does.
     */
    @ParameterizedTest
    @EnumSource(EventOrder.class)
    void everyOrderEndsWithTheUniqueIdAsTieBreaker(EventOrder order) {
        List<Sort.Order> orders = order.toSort().toList();
        assertThat(orders.getLast().getProperty()).isEqualTo("id");
        // Same direction as the rest, so DATE_DESC is a true reverse of DATE_ASC.
        assertThat(orders).extracting(Sort.Order::getDirection).containsOnly(orders.getFirst().getDirection());
    }
}
