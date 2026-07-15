package com.kat.starter;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"com.kat"})
@MapperScan("com.kat.system.mapper")
public class KatStarterApplication {

    public static void main(String[] args) {
        SpringApplication.run(KatStarterApplication.class, args);
    }

}
