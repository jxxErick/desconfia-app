package br.dev.erick.scamradar.analysis.repository;

import br.dev.erick.scamradar.analysis.model.DetectorSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DetectorSettingRepository extends JpaRepository<DetectorSetting, String> {}
