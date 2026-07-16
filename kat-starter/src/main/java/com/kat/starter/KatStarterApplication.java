package com.kat.starter;

import com.kat.system.storage.LocalPdfStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

import java.net.URL;
import java.security.CodeSource;

@SpringBootApplication
@ComponentScan(basePackages = {"com.kat"})
@MapperScan("com.kat.system.mapper")
public class KatStarterApplication {

    private static final Logger log = LoggerFactory.getLogger(KatStarterApplication.class);
    private static final String RUNTIME_VERSION_MARKER = "storage-read-diagnostic-v2-2026-07-16";

    public static void main(String[] args) {
        SpringApplication.run(KatStarterApplication.class, args);
    }

    @Bean
    ApplicationRunner runtimeVersionLogger() {
        return args -> log.info("Search Library backend runtime marker={}, starterCodeSource={}, systemCodeSource={}",
                RUNTIME_VERSION_MARKER,
                codeSource(KatStarterApplication.class),
                codeSource(LocalPdfStorage.class));
    }

    private static String codeSource(Class<?> type) {
        CodeSource codeSource = type.getProtectionDomain().getCodeSource();
        if (codeSource == null) {
            return "unknown";
        }
        URL location = codeSource.getLocation();
        return location == null ? "unknown" : location.toString();
    }

}
