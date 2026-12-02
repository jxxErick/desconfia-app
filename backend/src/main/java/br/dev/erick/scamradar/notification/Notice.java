package br.dev.erick.scamradar.notification;

/**
 * A short plain-text notice for one person. It never carries the analyzed message itself, only who asked and where
 * to look.
 */
public record Notice(String to, String subject, String text) {

    /** Without the address: logs never show e-mails (docs/02-design.md §15). */
    @Override
    public String toString() {
        return "Notice[subject=" + subject + "]";
    }
}
