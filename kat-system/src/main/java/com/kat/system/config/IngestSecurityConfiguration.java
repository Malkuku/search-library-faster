package com.kat.system.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class IngestSecurityConfiguration {

    @Bean
    SecurityFilterChain ingestSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                // The first search-library phase has no authentication or authorization model.
                // Keep all API routes reachable until permissions are designed explicitly.
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .anyRequest().permitAll())
                .build();
    }
}
