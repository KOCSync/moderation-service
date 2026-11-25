package com.coreflows.moderation.infra.client;

import com.coreflows.moderation.core.application.port.out.KocProfileInternalPort;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

@Component
public class KocProfileInternalAdapter implements KocProfileInternalPort {

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public KocProfileInternalAdapter(
            @Value("${app.koc.base-url}") String baseUrl,
            @Value("${app.koc.internal-secret}") String internalSecret,
            ObjectMapper objectMapper) {
        if (internalSecret == null || internalSecret.isEmpty()) {
            throw new IllegalStateException("app.koc.internal-secret is required");
        }
        this.objectMapper = objectMapper;
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("X-Internal-Secret", internalSecret)
                .build();
    }

    @Override
    public Optional<Resolved> findByCode(String code) {
        try {
            String json = client.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/internal/koc-profiles/by-code/{code}").build(code))
                    .retrieve()
                    .body(String.class);
            if (json == null || json.isBlank()) return Optional.empty();
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});
            return Optional.of(new Resolved((String) map.get("id"), (String) map.get("fullName")));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}