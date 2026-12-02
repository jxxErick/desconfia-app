package br.dev.erick.scamradar.notification.service;

import br.dev.erick.scamradar.notification.Notice;
import br.dev.erick.scamradar.notification.Notifier;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Hands each notice to every channel that is on; with none on, the notice is only logged (without the address). */
@Service
public class NotificationService implements Notifier {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final List<NotificationChannel> channels;

    public NotificationService(List<NotificationChannel> channels) {
        this.channels = List.copyOf(channels);
    }

    @Override
    public void send(Notice notice) {
        if (channels.isEmpty()) {
            log.info("No notification channel is on; skipped {}", notice);
            return;
        }
        for (NotificationChannel channel : channels) {
            channel.deliver(notice);
            log.info("Sent {} by {}", notice, channel.name());
        }
    }
}
