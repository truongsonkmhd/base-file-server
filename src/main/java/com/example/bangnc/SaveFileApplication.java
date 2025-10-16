package com.example.bangnc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SaveFileApplication {

    public static void main(String[] args) {
        SpringApplication.run(SaveFileApplication.class, args);
    }

}
