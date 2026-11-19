package com.productpilot.customer;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomerCounterTest {
    @Test
    void repeatedSubmissionsFromOneCustomerCountOnce() {
        UUID maya = UUID.randomUUID();
        UUID owen = UUID.randomUUID();
        assertEquals(2, CustomerCounter.distinct(Arrays.asList(maya, maya, owen, null)));
        assertEquals(0, CustomerCounter.distinct(List.of()));
    }
}
