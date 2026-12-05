package com.athilaf.flagplatform.flags;

import java.util.Map;

public record FlagDefinition(
        String key,
        boolean enabled,
        int rolloutPercentage,
        Map<String, Boolean> tenantOverrides
) {
    public FlagDefinition {
        if (rolloutPercentage < 0 || rolloutPercentage > 100) {
            throw new IllegalArgumentException("rolloutPercentage must be between 0 and 100");
        }
        tenantOverrides = Map.copyOf(tenantOverrides);
    }
}
