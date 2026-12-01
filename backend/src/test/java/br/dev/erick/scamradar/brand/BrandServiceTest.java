package br.dev.erick.scamradar.brand;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.IntegrationTest;
import br.dev.erick.scamradar.brand.repository.BrandRepository;
import br.dev.erick.scamradar.brand.service.BrandService;
import br.dev.erick.scamradar.brand.service.CatalogBrands;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class BrandServiceTest {

    @Autowired
    BrandService brands;

    @Autowired
    BrandRepository repository;

    @Test
    void seedsTheTableFromTheCatalogOnStart() {
        assertThat(repository.count()).isEqualTo(CatalogBrands.definitions().size());
    }

    @Test
    void readsBrandsBackFromTheDatabase() {
        brands.reload();

        assertThat(brands.mentionsIn("Itaú: seu acesso será bloqueado"))
                .extracting(mention -> mention.brand().name())
                .containsExactly("Itaú");
        assertThat(brands.byBankCode("237")).get().extracting(BrandInfo::name).isEqualTo("Bradesco");
    }

    @Test
    void seedingTwiceAddsNothing() {
        long before = repository.count();

        brands.seedAndReload();

        assertThat(repository.count()).isEqualTo(before);
    }
}
