package com.ecommerce.store.dto.request.engagement;

import jakarta.validation.constraints.NotNull;
import com.ecommerce.store.model.enums.ContactQueryStatus;

public record ContactQueryStatusRequest(@NotNull ContactQueryStatus status) {
}
