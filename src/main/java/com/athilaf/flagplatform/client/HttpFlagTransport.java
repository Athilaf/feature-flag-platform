package com.athilaf.flagplatform.client;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.RequestEntity;
import org.springframework.web.client.RestTemplate;

import java.net.URI;

/** Real HTTP implementation other services would use against the running flag service. */
public class HttpFlagTransport implements FlagTransport {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String apiKey;

    public HttpFlagTransport(RestTemplate restTemplate, String baseUrl, String apiKey) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
    }

    @Override
    public boolean fetch(String flagKey, String tenantId, String userId) throws FlagTransportException {
        try {
            URI uri = URI.create(baseUrl + "/api/flags/" + flagKey + "/evaluate?userId=" + userId);
            var request = RequestEntity.method(HttpMethod.GET, uri)
                    .header("X-Api-Key", apiKey)
                    .header("X-Tenant-Id", tenantId)
                    .build();
            var response = restTemplate.exchange(request, EvaluationBody.class);
            var body = response.getBody();
            if (body == null) {
                throw new FlagTransportException("empty response body from flag service");
            }
            return body.enabled();
        } catch (Exception e) {
            throw new FlagTransportException("failed to reach flag service for " + flagKey, e);
        }
    }

    private record EvaluationBody(String flagKey, boolean enabled) {
    }
}
