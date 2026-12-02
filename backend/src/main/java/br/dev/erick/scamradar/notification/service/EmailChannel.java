package br.dev.erick.scamradar.notification.service;

import br.dev.erick.scamradar.notification.Notice;
import br.dev.erick.scamradar.notification.config.NotificationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Plain-text e-mail through the configured SMTP server (RF34). Exists only with scamradar.notification.email-enabled. */
@Component
@ConditionalOnBooleanProperty("scamradar.notification.email-enabled")
public class EmailChannel implements NotificationChannel {

    private final JavaMailSender mail;
    private final NotificationProperties properties;

    public EmailChannel(JavaMailSender mail, NotificationProperties properties) {
        this.mail = mail;
        this.properties = properties;
    }

    @Override
    public String name() {
        return "e-mail";
    }

    @Override
    public void deliver(Notice notice) {
        var message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(notice.to());
        message.setSubject(notice.subject());
        message.setText(notice.text());
        mail.send(message);
    }
}
