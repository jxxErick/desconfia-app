package br.dev.erick.scamradar;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.GeneralCodingRules;
import jakarta.persistence.Entity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

/**
 * Inside every module: controller -> service -> repository, with model, dto, parser and config beside them
 * (docs/04-code-standards.md §1). Spring Modulith checks the boundaries between modules.
 */
@AnalyzeClasses(packages = "br.dev.erick.scamradar", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule layersPointDownwards = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Controller")
            .definedBy("..controller..")
            .layer("Service")
            .definedBy("..service..")
            .layer("Repository")
            .definedBy("..repository..")
            .layer("Config")
            .definedBy("..config..")
            .layer("Detector")
            .definedBy("..detector..")
            .whereLayer("Controller")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("Service")
            .mayOnlyBeAccessedByLayers("Controller", "Service", "Config", "Detector")
            .whereLayer("Repository")
            .mayOnlyBeAccessedByLayers("Service");

    @ArchTest
    static final ArchRule modulesHaveNoCycles =
            slices().matching("br.dev.erick.scamradar.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule parsersAndSpiArePlainJava = noClasses()
            .that()
            .resideInAnyPackage("..parser..", "..analysis.spi..")
            .and()
            .doNotHaveSimpleName("package-info")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "jakarta.persistence..")
            .because("the boleto and Pix math and the detector contract are plain Java");

    @ArchTest
    static final ArchRule modelDoesNotKnowSpring = noClasses()
            .that()
            .resideInAPackage("..model..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("org.springframework..")
            .because("the model is plain Java (JPA annotations allowed)");

    @ArchTest
    static final ArchRule modelDoesNotDependOnUpperLayers = noClasses()
            .that()
            .resideInAPackage("..model..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..controller..", "..service..", "..dto..");

    @ArchTest
    static final ArchRule controllersAreNamedAndPlaced = classes()
            .that()
            .areAnnotatedWith(RestController.class)
            .should()
            .haveSimpleNameEndingWith("Controller")
            .andShould()
            .resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule servicesAreNamedAndPlaced = classes()
            .that()
            .areAnnotatedWith(Service.class)
            .should()
            .haveSimpleNameEndingWith("Service")
            .andShould()
            .resideInAPackage("..service..");

    @ArchTest
    static final ArchRule repositoriesAreNamedAndPlaced = classes()
            .that()
            .areAssignableTo(Repository.class)
            .should()
            .haveSimpleNameEndingWith("Repository")
            .andShould()
            .resideInAPackage("..repository..");

    @ArchTest
    static final ArchRule detectorsAreNamed = classes()
            .that()
            .implement("br.dev.erick.scamradar.analysis.spi.SignalDetector")
            .should()
            .haveSimpleNameEndingWith("Detector");

    @ArchTest
    static final ArchRule entitiesLiveInModel =
            classes().that().areAnnotatedWith(Entity.class).should().resideInAPackage("..model..");

    @ArchTest
    static final ArchRule constructorInjectionOnly =
            noFields().should().beAnnotatedWith(Autowired.class).because("dependencies come through the constructor");

    @ArchTest
    static final ArchRule noStandardStreams = GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule noGenericExceptions = GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @ArchTest
    static final ArchRule noJavaUtilLogging = GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
}
