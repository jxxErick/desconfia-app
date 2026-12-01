package br.dev.erick.scamradar;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;
import org.springframework.modulith.docs.Documenter.DiagramOptions;
import org.springframework.modulith.docs.Documenter.DiagramOptions.DiagramStyle;

/** Module boundaries (docs/02-design.md §3): the build breaks when a module reaches into another one's internals. */
class ModularityTest {

    private static final ApplicationModules MODULES = ApplicationModules.of(ScamRadarApplication.class);

    @Test
    void respectsModuleBoundaries() {
        MODULES.verify();
    }

    @Test
    void writesModuleDiagrams() {
        var diagrams = DiagramOptions.defaults().withStyle(DiagramStyle.UML);
        new Documenter(MODULES, Documenter.Options.defaults().withOutputFolder("../docs/modules"))
                .writeModulesAsPlantUml(diagrams)
                .writeIndividualModulesAsPlantUml(diagrams)
                .writeModuleCanvases();
    }
}
