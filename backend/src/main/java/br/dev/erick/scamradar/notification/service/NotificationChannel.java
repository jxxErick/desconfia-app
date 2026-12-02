package br.dev.erick.scamradar.notification.service;

import br.dev.erick.scamradar.notification.Notice;

/** One way of reaching people: e-mail now; Web Push or Telegram later are new implementations (RF34-RF36). */
public interface NotificationChannel {

    String name();

    void deliver(Notice notice);
}
