package com.example.springdemo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/**
 * IPFS storage for task JSON documents.
 *
 * Real mode is enabled by configuring ipfs.api-url (env IPFS_API_URL) to a
 * Kubo-compatible HTTP API base URL, e.g. a pinning service or a self-hosted
 * node. ipfs.api-key (env IPFS_API_KEY) is sent as a bearer token when set.
 * Reads use ipfs.gateway-url (env IPFS_GATEWAY_URL) when configured,
 * otherwise the API /api/v0/cat endpoint.
 *
 * When no API URL is configured the service runs in explicit stub mode:
 * add() returns a clearly-marked mock CID and nothing is stored on IPFS.
 * Stub mode is for local development only, not a public launch.
 *
 * Production gate: set ipfs.required=true (env IPFS_REQUIRED=true) for any
 * public deployment. Startup then fails fast when no API URL is configured
 * instead of silently issuing mock CIDs, and IpfsHealthIndicator reports
 * DOWN for the readiness probe if required IPFS is unavailable.
 */
@Service
public class IpfsService {

    private static final Logger log = LoggerFactory.getLogger(IpfsService.class);

    private final String apiUrl;
    private final String apiKey;
    private final String gatewayUrl;
    private final boolean required;
    /** Transport seam so tests can fake the IPFS API without sockets. */
    interface Transport {
        HttpResponse<String> send(HttpRequest request) throws Exception;
    }

    private final Transport transport;
    private final ObjectMapper mapper = new ObjectMapper();

    public IpfsService(@Value("${ipfs.api-url:}") String apiUrl,
                       @Value("${ipfs.api-key:}") String apiKey,
                       @Value("${ipfs.gateway-url:}") String gatewayUrl,
                       @Value("${ipfs.required:false}") boolean required) {
        this(apiUrl, apiKey, gatewayUrl, required, defaultTransport());
    }

    private static Transport defaultTransport() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        return request -> client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    IpfsService(String apiUrl, String apiKey, String gatewayUrl, Transport transport) {
        this(apiUrl, apiKey, gatewayUrl, false, transport);
    }

    IpfsService(String apiUrl, String apiKey, String gatewayUrl, boolean required, Transport transport) {
        this.apiUrl = trimTrailingSlash(apiUrl);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.gatewayUrl = trimTrailingSlash(gatewayUrl);
        this.required = required;
        this.transport = transport;
        if (!isRealMode() && required) {
            // Fail fast: a public deployment must never issue mock CIDs.
            throw new IllegalStateException(
                    "IPFS_REQUIRED=true but IPFS_API_URL is not configured; "
                    + "refusing to start in stub mode. Configure a real IPFS "
                    + "API URL or unset IPFS_REQUIRED for local development.");
        }
        if (!isRealMode()) {
            log.warn("IPFS_API_URL is not configured: IpfsService is in STUB mode, "
                    + "task CIDs are mock values and nothing is stored on IPFS. "
                    + "Set IPFS_REQUIRED=true in production to fail startup instead.");
        }
    }

    public boolean isRequired() {
        return required;
    }

    public boolean isRealMode() {
        return apiUrl != null && !apiUrl.isBlank();
    }

    public String add(String content) throws Exception {
        if (!isRealMode()) {
            return "mock-" + UUID.randomUUID();
        }
        String boundary = "gittasker-" + UUID.randomUUID();
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"task.json\"\r\n"
                + "Content-Type: application/json\r\n\r\n"
                + content + "\r\n"
                + "--" + boundary + "--\r\n";
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl + "/api/v0/add?pin=true"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        if (!apiKey.isBlank()) {
            builder.header("Authorization", "Bearer " + apiKey);
        }
        HttpResponse<String> response = transport.send(builder.build());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("IPFS add failed with HTTP " + response.statusCode());
        }
        JsonNode node = mapper.readTree(response.body());
        String hash = node.path("Hash").asText("");
        if (hash.isBlank()) {
            throw new IOException("IPFS add response did not contain a Hash/CID");
        }
        return hash;
    }

    public String get(String cid) throws Exception {
        if (!isRealMode()) {
            return "{}";
        }
        HttpRequest.Builder builder;
        if (gatewayUrl != null && !gatewayUrl.isBlank()) {
            builder = HttpRequest.newBuilder()
                    .uri(URI.create(gatewayUrl + "/ipfs/" + URLEncoder.encode(cid, StandardCharsets.UTF_8)))
                    .GET();
        } else {
            builder = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl + "/api/v0/cat?arg=" + URLEncoder.encode(cid, StandardCharsets.UTF_8)))
                    .POST(HttpRequest.BodyPublishers.noBody());
            if (!apiKey.isBlank()) {
                builder.header("Authorization", "Bearer " + apiKey);
            }
        }
        HttpResponse<String> response = transport.send(
                builder.timeout(Duration.ofSeconds(30)).build());
        if (response.statusCode() / 100 != 2) {
            throw new IOException("IPFS get failed with HTTP " + response.statusCode());
        }
        return response.body();
    }

    private static String trimTrailingSlash(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
