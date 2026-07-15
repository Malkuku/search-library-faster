package com.kat.starter;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"com.kat"})
@MapperScan("com.kat.*.mapper") //mybatis和spring的扫描并不是共享的
public class KatStarterApplication {

    public static void main(String[] args) {
        SpringApplication.run(KatStarterApplication.class, args);
    }

}
