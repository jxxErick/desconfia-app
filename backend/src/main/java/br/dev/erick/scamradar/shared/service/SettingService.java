package br.dev.erick.scamradar.shared.service;

import br.dev.erick.scamradar.shared.model.Setting;
import br.dev.erick.scamradar.shared.repository.SettingRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Key/value settings any module can keep (AI on/off, retention days, signing keys). */
@Service
public class SettingService {

    private final SettingRepository repository;
    private final Clock clock;

    public SettingService(SettingRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Optional<String> find(String key) {
        return repository.findById(key).map(Setting::value);
    }

    @Transactional(readOnly = true)
    public boolean flag(String key, boolean fallback) {
        return find(key).map(Boolean::parseBoolean).orElse(fallback);
    }

    @Transactional(readOnly = true)
    public int number(String key, int fallback) {
        return find(key).map(Integer::parseInt).orElse(fallback);
    }

    @Transactional
    public void put(String key, String value) {
        repository
                .findById(key)
                .ifPresentOrElse(
                        setting -> setting.change(value, clock.instant()),
                        () -> repository.save(new Setting(key, value, clock.instant())));
    }

    /** Returns the stored value, creating it on first use (e.g. a random signing key). */
    @Transactional
    public String getOrCreate(String key, Supplier<String> initialValue) {
        return repository
                .findById(key)
                .map(Setting::value)
                .orElseGet(() -> repository
                        .save(new Setting(key, initialValue.get(), clock.instant()))
                        .value());
    }
}
