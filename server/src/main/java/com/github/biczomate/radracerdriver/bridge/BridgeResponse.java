package com.github.biczomate.radracerdriver.bridge;

import lombok.Builder;

@Builder
public record BridgeResponse(boolean leftButton, boolean rightButton, boolean aButton, boolean bButton) {
}
