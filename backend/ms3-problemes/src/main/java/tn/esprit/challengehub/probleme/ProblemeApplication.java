package tn.esprit.challengehub.probleme;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableFeignClients
@EnableScheduling
public class ProblemeApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProblemeApplication.class, args);
    }
}