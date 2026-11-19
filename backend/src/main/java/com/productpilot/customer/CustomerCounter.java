package com.productpilot.customer;

import java.util.Collection;
import java.util.Objects;
import java.util.UUID;

public final class CustomerCounter {
    private CustomerCounter() {}

    public static int distinct(Collection<UUID> customerIds) {
        if (customerIds == null) {
            return 0;
        }
        return (int) customerIds.stream().filter(Objects::nonNull).distinct().count();
    }
}
