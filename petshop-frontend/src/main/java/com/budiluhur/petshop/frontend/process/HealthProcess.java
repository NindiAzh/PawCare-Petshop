package com.budiluhur.petshop.frontend.process;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class HealthProcess {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public HealthProcess(
            RestTemplate restTemplate,
            @Value("${petshop.api.base-url}") String baseUrl) {

        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public String getBackendStatus() {
        return restTemplate.getForObject(
                baseUrl + "/health",
                String.class
        );
    }
}