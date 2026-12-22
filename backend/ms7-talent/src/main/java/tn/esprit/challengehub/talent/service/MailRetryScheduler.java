package tn.esprit.challengehub.talent.service;

import java.time.LocalDateTime;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.*;
import org.slf4j.LoggerFactory;
import tn.esprit.challengehub.talent.client.UtilisateurClient;
import tn.esprit.challengehub.talent.document.*;

@Component
public class MailRetryScheduler {
    private final MongoTemplate mongo;
    private final UtilisateurClient users;
    private final MailService mail;
    public MailRetryScheduler(MongoTemplate mongo, UtilisateurClient users, MailService mail) {
        this.mongo=mongo;this.users=users;this.mail=mail;
    }
    @Scheduled(fixedDelayString="${talent.mail.retry-delay-ms:5000}")
    public void retry() {
        for(int i=0;i<20;i++) {
            var now=LocalDateTime.now();
            var criteria=Criteria.where("mailPending").is(true).and("mailNextAttempt").lte(now)
                    .orOperator(Criteria.where("mailLockedUntil").is(null),Criteria.where("mailLockedUntil").lte(now));
            var candidature=mongo.findAndModify(Query.query(criteria),new Update().set("mailLockedUntil",now.plusSeconds(90)),
                    FindAndModifyOptions.options().returnNew(true),Candidature.class);
            if(candidature==null) return;
            var key=Query.query(Criteria.where("id").is(candidature.getId()));
            try {
                var user=users.getUtilisateur(candidature.getUserId());
                if(user.email()==null || user.email().isBlank()) throw new IllegalStateException("Email absent de MS1");
                mail.sendPreselectionEmail(user,candidature.getHackathonId());
                mongo.updateFirst(key,new Update().set("statut",StatutCandidature.CONTACTE).set("dateContact",LocalDateTime.now())
                        .set("mailPending",false).unset("mailLockedUntil"),Candidature.class);
            } catch(Exception exception) {
                mongo.updateFirst(key,new Update().inc("mailAttempts",1).unset("mailLockedUntil")
                        .set("mailNextAttempt",LocalDateTime.now().plusSeconds(Math.min(300,5L << Math.min(6,candidature.getMailAttempts())))),Candidature.class);
                LoggerFactory.getLogger(getClass()).warn("Email de candidature {} reporté: {}",candidature.getId(),exception.getClass().getSimpleName());
            }
        }
    }
}
