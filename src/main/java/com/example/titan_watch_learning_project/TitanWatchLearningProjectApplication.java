
package com.example.titan_watch_learning_project;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TitanWatchLearningProjectApplication {
    public static void main(String[] args) {


        // ════════════════════════════════════════════════════════
        System.setProperty("java.net.preferIPv4Stack", "true");

        SpringApplication.run(TitanWatchLearningProjectApplication.class, args);
    }
}