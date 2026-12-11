package com.github.biczomate.radracerdriver.systemone;

import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;
import com.github.biczomate.radracerdriver.systemone.response.SystemOneResponse;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * {@link SystemOneClient} calling any jev-style System One endpoint ({@code POST /v1/systemone}).
 * When an API key is given, every request carries {@code Authorization: Bearer <key>}.
 */
public class SystemOneClientImpl implements SystemOneClient {
    private static final String ENDPOINT_PATH = "/v1/systemone";

    private final URI endpoint;
    private final CloseableHttpClient httpClient;
    private final @Nullable String authorization;
    private final JsonMapper jsonMapper;

    /**
     * @param baseUrl base URL of the System One server, e.g. {@code https://api.typesafe.ai}
     * @param apiKey  API key sent as a Bearer token; {@code null} or blank sends no {@code Authorization} header
     */
    public SystemOneClientImpl(CloseableHttpClient httpClient, String baseUrl, @Nullable String apiKey, JsonMapper jsonMapper) {
        this.endpoint = URI.create(baseUrl.replaceAll("/+$", "") + ENDPOINT_PATH);
        this.httpClient = httpClient;
        this.authorization = apiKey == null || apiKey.isBlank() ? null : "Bearer " + apiKey.strip();
        this.jsonMapper = jsonMapper;
    }

    @Override
    public SystemOneResponse ask(SystemOneRequest request) throws IOException {
        var post = new HttpPost(endpoint);
        if (authorization != null) {
            post.setHeader(HttpHeaders.AUTHORIZATION, authorization);
        }
        post.setEntity(new StringEntity(toJson(request), ContentType.APPLICATION_JSON));
        String body = httpClient.execute(post, response -> {
            String content = response.getEntity() == null ? ""
                    : EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
            if (response.getCode() < 200 || response.getCode() >= 300) {
                throw new IOException("System One endpoint answered " + response.getCode() + " on " + endpoint + ": " + content);
            }
            return content;
        });
        return fromJson(body);
    }

    @Override
    public void close() throws IOException {
        httpClient.close();
    }

    private String toJson(SystemOneRequest request) throws IOException {
        try {
            return jsonMapper.writeValueAsString(request);
        } catch (JacksonException e) {
            throw new IOException("Could not serialize request", e);
        }
    }

    private SystemOneResponse fromJson(String body) throws IOException {
        try {
            return jsonMapper.readValue(body, SystemOneResponse.class);
        } catch (JacksonException e) {
            throw new IOException("Could not parse response: " + body, e);
        }
    }
}
