package com.showtime.catalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class CatalogServiceApplication {

    public static void main(String[] args) {
        // Run the JVM in UTC so behaviour doesn't depend on the machine's time zone
        // (Windows reports "Asia/Calcutta", which Postgres 18 rejects).
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(CatalogServiceApplication.class, args);
    }
}
