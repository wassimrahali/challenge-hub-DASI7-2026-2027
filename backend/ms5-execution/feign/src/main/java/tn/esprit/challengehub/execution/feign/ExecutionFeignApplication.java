package tn.esprit.challengehub.execution.feign;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class ExecutionFeignApplication {
    public static void main(String[] args) {
        SpringApplication.run(ExecutionFeignApplication.class, args);
    }
}
