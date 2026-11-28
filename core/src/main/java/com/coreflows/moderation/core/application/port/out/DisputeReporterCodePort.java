package com.coreflows.moderation.core.application.port.out;

import java.util.Optional;
import java.util.UUID;

public interface DisputeReporterCodePort {

    Optional<String> findCodeByUserId(UUID userId);
}
