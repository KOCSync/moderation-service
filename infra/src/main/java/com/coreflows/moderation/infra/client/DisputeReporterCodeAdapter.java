package com.coreflows.moderation.infra.client;

import com.coreflows.moderation.core.application.port.out.DisputeReporterCodePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Component
public class DisputeReporterCodeAdapter implements DisputeReporterCodePort {

    private final RestClient kocClient;
    private final RestClient identityClient;
    private final RestClient businessClient;

    public DisputeReporterCodeAdapter(
            @Value("${app.koc.base-url}") String kocUrl,
            @Value("${app.koc.internal-secret}") String kocSecret,
            @Value("${app.identity.base-url}") String identityUrl,
            @Value("${app.identity.internal-secret}") String identitySecret,
            @Value("${app.business.base-url}") String businessUrl,
            @Value("${app.business.internal-secret}") String businessSecret) {
        var requestFactory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(2));
        kocClient = client(kocUrl, kocSecret, requestFactory);
        identityClient = client(identityUrl, identitySecret, requestFactory);
        businessClient = client(businessUrl, businessSecret, requestFactory);
    }

    @Override
    public Optional<String> findCodeByUserId(UUID userId) {
        return read(kocClient, "/api/v1/internal/koc-profiles/by-user-id/{id}", userId, CodeResponse.class)
                .map(CodeResponse::code)
                .filter(code -> !code.isBlank())
                .or(() -> read(identityClient, "/api/v1/internal/users/{id}/business-profile", userId,
                        BusinessProfileReference.class)
                        .map(BusinessProfileReference::businessProfileId)
                        .flatMap(id -> read(businessClient, "/api/v1/internal/businesses/{id}/code", id,
                                CodeResponse.class))
                        .map(CodeResponse::code)
                        .filter(code -> !code.isBlank()));
    }

    private static RestClient client(String baseUrl, String secret, JdkClientHttpRequestFactory requestFactory) {
        if (secret.isBlank()) {
            return null;
        }
        return RestClient.builder().baseUrl(baseUrl)
                .defaultHeader("X-Internal-Secret", secret)
                .requestFactory(requestFactory)
                .build();
    }

    private static <T> Optional<T> read(RestClient client, String path, UUID id, Class<T> responseType) {
        if (client == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(client.get().uri(path, id).retrieve().body(responseType));
        } catch (RestClientException e) {
            return Optional.empty();
        }
    }

    private record CodeResponse(String code) {}

    private record BusinessProfileReference(UUID businessProfileId) {}
}
