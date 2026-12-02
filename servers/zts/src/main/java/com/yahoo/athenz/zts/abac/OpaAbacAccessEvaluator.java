/*
 * Copyright The Athenz Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.yahoo.athenz.zts.abac;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Calls a configured OPA Data API decision endpoint. Missing or invalid decisions deny access. */
public class OpaAbacAccessEvaluator implements AbacAccessEvaluator {

    private static final Logger LOGGER = LoggerFactory.getLogger(OpaAbacAccessEvaluator.class);
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(2);

    private final HttpClient client;
    private final URI decisionUri;

    public OpaAbacAccessEvaluator(String decisionUrl) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build(), URI.create(decisionUrl));
    }

    OpaAbacAccessEvaluator(HttpClient client, URI decisionUri) {
        String scheme = decisionUri.getScheme();
        if (decisionUri.getHost() == null || decisionUri.getUserInfo() != null
                || decisionUri.getFragment() != null
                || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Invalid ABAC OPA decision URL");
        }
        this.client = client;
        this.decisionUri = decisionUri;
    }

    @Override
    public boolean evaluate(Map<String, Object> input) {
        try {
            String body = JSON_MAPPER.writeValueAsString(Map.of("input", input));
            HttpRequest request = HttpRequest.newBuilder(decisionUri)
                    .header("Content-Type", "application/json")
                    .timeout(REQUEST_TIMEOUT)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                LOGGER.warn("ABAC decision endpoint returned HTTP {}", response.statusCode());
                return false;
            }
            JsonNode result = JSON_MAPPER.readTree(response.body()).path("result");
            return result.isBoolean() && result.booleanValue();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            LOGGER.warn("ABAC decision request interrupted", ex);
        } catch (IOException | RuntimeException ex) {
            LOGGER.warn("ABAC decision request failed", ex);
        }
        return false;
    }
}
