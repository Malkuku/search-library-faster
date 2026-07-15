package com.kat.starter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"com.kat"})
public class KatStarterApplication {

    public static void main(String[] args) {
        SpringApplication.run(KatStarterApplication.class, args);
    }

}
