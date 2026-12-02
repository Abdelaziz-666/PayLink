package com.paylink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class PaylinkApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaylinkApplication.class, args);
    }
}