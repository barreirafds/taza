package app.taza.mail;

import app.taza.config.TazaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final TazaProperties properties;
    private final JavaMailSender mailSender;

    public MailService(TazaProperties properties, ObjectProvider<JavaMailSender> mailSender) {
        this.properties = properties;
        this.mailSender = mailSender.getIfAvailable();
    }

    public void send(String to, String subject, String body) {
        if (!properties.mail().smtpConfigured() || mailSender == null) {
            log.info("Email not sent because SMTP is not configured. to={} subject={}", to, subject);
            log.debug("Email body for {}: {}", to, body);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mail().from());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
