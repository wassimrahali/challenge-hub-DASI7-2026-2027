package tn.esprit.challengehub.soumission.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.challengehub.soumission.document.Soumission;

import java.time.LocalDateTime;

@Component
public class SoumissionRetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(SoumissionRetryScheduler.class);

    private final SoumissionService soumissionService;
    private final long minimumAgeSeconds;

    public SoumissionRetryScheduler(SoumissionService soumissionService,
                                    @Value("${soumission.retry.minimum-age}") long minimumAgeSeconds) {
        this.soumissionService = soumissionService;
        this.minimumAgeSeconds = minimumAgeSeconds;
    }

    @Scheduled(fixedDelayString = "${soumission.retry.fixed-delay}")
    public void retryPendingSubmissions() {
        for (Soumission soumission : soumissionService.findPendingSubmissions(
                LocalDateTime.now().minusSeconds(minimumAgeSeconds))) {
            try {
                soumissionService.retryDispatch(soumission);
            } catch (RuntimeException exception) {
                log.error("Failed to retry execution for submission {}", soumission.getId(), exception);
            }
        }
    }
}