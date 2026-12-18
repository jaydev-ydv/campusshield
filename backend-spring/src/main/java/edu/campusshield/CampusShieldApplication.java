package edu.campusshield;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CampusShieldApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusShieldApplication.class, args);
    }
}
