package com.example.RAG;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class RagApplication {

    public static void main(String[] args) {
        // Avoid PostgreSQL JDBC driver rejecting deprecated JVM timezone aliases
        // (e.g. "Asia/Calcutta" instead of "Asia/Kolkata") during connection startup.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(RagApplication.class, args);
    }

}
