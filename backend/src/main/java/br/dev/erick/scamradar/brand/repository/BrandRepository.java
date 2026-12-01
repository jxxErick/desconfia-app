package br.dev.erick.scamradar.brand.repository;

import br.dev.erick.scamradar.brand.model.Brand;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BrandRepository extends JpaRepository<Brand, Long> {}
