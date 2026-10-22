package com.mindbridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class MindbridgeServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(MindbridgeServerApplication.class, args);
    }

}

