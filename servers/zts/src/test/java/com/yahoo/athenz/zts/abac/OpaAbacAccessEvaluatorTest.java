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

import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.testng.annotations.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.testng.Assert.*;

public class OpaAbacAccessEvaluatorTest {

    @Test
    public void testExplicitOpaAllowAndDeny() throws Exception {
        HttpClient client = Mockito.mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<String> response = Mockito.mock(HttpResponse.class);
        Mockito.when(client.send(any(HttpRequest.class),
                org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(response);
        Mockito.when(response.statusCode()).thenReturn(200);

        OpaAbacAccessEvaluator evaluator = new OpaAbacAccessEvaluator(client,
                URI.create("http://127.0.0.1:8181/v1/data/athenz/authz/allow"));
        Map<String, Object> input = Map.of("action", "read", "resource", "sports:table");

        Mockito.when(response.body()).thenReturn("{\"result\":true}");
        assertTrue(evaluator.evaluate(input));
        ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        Mockito.verify(client).send(requestCaptor.capture(),
                org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any());
        assertEquals(requestCaptor.getValue().method(), "POST");
        assertEquals(requestCaptor.getValue().uri().getPath(), "/v1/data/athenz/authz/allow");

        Mockito.when(response.body()).thenReturn("{\"result\":false}");
        assertFalse(evaluator.evaluate(input));
        Mockito.when(response.body()).thenReturn("{\"result\":\"true\"}");
        assertFalse(evaluator.evaluate(input));
        Mockito.when(response.body()).thenReturn("{}");
        assertFalse(evaluator.evaluate(input));
    }

    @Test
    public void testOpaFailureDenies() throws Exception {
        HttpClient client = Mockito.mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<String> response = Mockito.mock(HttpResponse.class);
        Mockito.when(client.send(any(HttpRequest.class),
                org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(response);
        OpaAbacAccessEvaluator evaluator = new OpaAbacAccessEvaluator(client,
                URI.create("http://127.0.0.1:8181/v1/data/athenz/authz/allow"));

        Mockito.when(response.statusCode()).thenReturn(503);
        assertFalse(evaluator.evaluate(Map.of("action", "read")));
        Mockito.when(response.statusCode()).thenReturn(200);
        Mockito.when(response.body()).thenReturn("not json");
        assertFalse(evaluator.evaluate(Map.of("action", "read")));
        Mockito.when(client.send(any(HttpRequest.class),
                org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenThrow(new IOException("unavailable"));
        assertFalse(evaluator.evaluate(Map.of("action", "read")));
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void testInvalidDecisionUrl() {
        new OpaAbacAccessEvaluator("file:///tmp/decision");
    }
}
