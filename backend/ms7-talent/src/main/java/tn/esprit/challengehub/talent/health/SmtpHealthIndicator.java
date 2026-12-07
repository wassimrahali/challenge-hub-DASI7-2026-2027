package tn.esprit.challengehub.talent.health;

import jakarta.mail.MessagingException;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

@Component
public class SmtpHealthIndicator implements HealthIndicator {

    private final JavaMailSenderImpl mailSender;

    public SmtpHealthIndicator(JavaMailSenderImpl mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public Health health() {
        try {
            mailSender.testConnection();
            return Health.up().withDetail("smtp", mailSender.getHost() + ":" + mailSender.getPort()).build();
        } catch (MessagingException exception) {
            return Health.down(exception).withDetail("smtp", mailSender.getHost()).build();
        }
    }
}