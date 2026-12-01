package br.dev.erick.scamradar.link.repository;

import br.dev.erick.scamradar.link.model.DomainInfo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DomainInfoRepository extends JpaRepository<DomainInfo, String> {}
