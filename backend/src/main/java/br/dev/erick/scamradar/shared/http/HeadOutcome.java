package br.dev.erick.scamradar.shared.http;

import java.util.Optional;

/** What a HEAD request to a user-supplied URL gave back. */
public sealed interface HeadOutcome {

    /** The server answered; redirects are reported, never followed. */
    record Reached(int status, Optional<String> location) implements HeadOutcome {}

    /** Refused before any packet left: bad scheme, credentials in the URL, or a private/internal address. */
    record Blocked(String reason) implements HeadOutcome {}

    /** DNS failure, timeout or connection error. */
    record Unreachable(String reason) implements HeadOutcome {}
}
