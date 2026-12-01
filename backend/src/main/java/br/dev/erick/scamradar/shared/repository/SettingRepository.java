package br.dev.erick.scamradar.shared.repository;

import br.dev.erick.scamradar.shared.model.Setting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingRepository extends JpaRepository<Setting, String> {}
