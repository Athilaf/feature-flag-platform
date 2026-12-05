package com.athilaf.flagplatform.api;

import java.util.Map;

public record FlagUpsertRequest(boolean enabled, int rolloutPercentage, Map<String, Boolean> tenantOverrides) {
    public FlagUpsertRequest {
        if (tenantOverrides == null) {
            tenantOverrides = Map.of();
        }
    }
}
