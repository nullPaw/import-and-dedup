package com.example.importer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class RestTemplateConfig {

    @Value("${mycore.http.connect-timeout-ms:5000}")
    private long connectTimeoutMs;

    @Value("${mycore.http.read-timeout-ms:10000}")
    private long readTimeoutMs;

    /**
     * Defines a RestTemplate bean so you can @Autowired it in your services.
     * You can customize timeouts, message converters, interceptors, ecc. via RestTemplateBuilder.
     */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder
            .requestFactory(() -> {
                SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
                factory.setConnectTimeout(Math.toIntExact(connectTimeoutMs));
                factory.setReadTimeout(Math.toIntExact(readTimeoutMs));
                return factory;
            })
            .build();
    }
}
