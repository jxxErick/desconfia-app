package br.dev.erick.scamradar.link.service;

import java.util.List;

/** A blocklist of known malicious links (Google Safe Browsing today). */
public interface UrlReputation {

    boolean isOn();

    /** The links of the list that are known as malicious. */
    List<String> flagged(List<String> urls);
}
