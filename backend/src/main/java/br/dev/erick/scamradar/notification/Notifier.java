package br.dev.erick.scamradar.notification;

/** Sends a notice through the channels that are on (public API of notification). */
public interface Notifier {

    /**
     * Throws when a channel that is on fails, so the event that caused the notice stays pending and is sent again on
     * restart.
     */
    void send(Notice notice);
}
