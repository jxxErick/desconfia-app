package br.dev.erick.scamradar;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ScamRadarApplicationTests {

    @Test
    void contextLoads() {}
}
