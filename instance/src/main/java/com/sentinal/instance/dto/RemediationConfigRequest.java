package com.sentinal.instance.dto;

import com.sentinal.instance.model.RemediationProfile;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record RemediationConfigRequest(
        boolean enabled,
        @NotNull RemediationProfile profile,
        @Size(max = 20, message = "At most 20 services can be allowlisted")
        Set<
                @Size(max = 100)
                @Pattern(
                        regexp = "[a-zA-Z0-9_.@-]+",
                        message = "Service names may only contain letters, numbers, dot, underscore, @, and hyphen"
                ) String
        > allowedSystemdServices
) {
}
