package com.coreflows.moderation.core.application.port.out;

import java.util.Optional;

public interface BusinessProfileInternalPort {

    Optional<Resolved> findByCode(String code);

    record Resolved(String id, String companyName) {
    }
}