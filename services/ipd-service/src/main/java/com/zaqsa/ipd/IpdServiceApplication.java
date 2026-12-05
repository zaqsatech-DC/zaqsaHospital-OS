package com.zaqsa.ipd;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class IpdServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IpdServiceApplication.class, args);
    }
}
