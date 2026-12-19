package com.locaflix.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LocaflixApplication {

    public static void main(final String[] args) {
        SpringApplication.run(LocaflixApplication.class, args);
    }
}
