package br.dev.erick.scamradar;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.modulith.Modulithic;

@SpringBootApplication
@ConfigurationPropertiesScan
@Modulithic(systemName = "Desconfia", sharedModules = "shared")
public class ScamRadarApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScamRadarApplication.class, args);
    }
}
