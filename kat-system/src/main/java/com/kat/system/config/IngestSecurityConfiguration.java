package com.kat.system.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class IngestSecurityConfiguration {

    @Bean
    SecurityFilterChain ingestSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.ignoringRequestMatchers("/documents"))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, "/documents").permitAll()
                        .requestMatchers(HttpMethod.GET, "/jobs/**").permitAll()
                        .anyRequest().denyAll())
                .build();
    }
}
