package tn.esprit.challengehub.talent.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import tn.esprit.challengehub.talent.dto.UtilisateurResponse;

@Service
public class MailService {

    private final JavaMailSender mailSender;
    private final String sender;

    public MailService(JavaMailSender mailSender, @Value("${app.mail.from}") String sender) {
        this.mailSender = mailSender;
        this.sender = sender;
    }

    public void sendPreselectionEmail(UtilisateurResponse candidat, Long hackathonId) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(candidat.email());
        message.setSubject("Présélection ChallengeHub");
        message.setText("Bonjour " + candidat.nom()
                + ",\n\nVous avez été présélectionné(e) pour le hackathon "
                + hackathonId + ".\n\nL'équipe ChallengeHub");
        mailSender.send(message);
    }
}