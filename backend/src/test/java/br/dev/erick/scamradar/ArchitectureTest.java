package br.dev.erick.scamradar;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.GeneralCodingRules;
import jakarta.persistence.Entity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.repository.Repository;
import org.springframework.web.bind.annotation.RestController;

/** Layering and naming rules from docs/04-code-standards.md (Modulith checks the module boundaries). */
@AnalyzeClasses(packages = "br.dev.erick.scamradar", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersDoNotReachRepositories = noClasses()
            .that()
            .resideInAPackage("..controller..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repository..")
            .because("controllers stay thin and talk to services");

    @ArchTest
    static final ArchRule modulesHaveNoCycles =
            slices().matching("br.dev.erick.scamradar.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule parsersAndSpiAreFrameworkFree = noClasses()
            .that()
            .resideInAnyPackage("..payment.boleto..", "..payment.pix..", "..analysis.spi..")
            .and()
            .doNotHaveSimpleName("package-info")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "jakarta.persistence..")
            .because("the boleto and Pix math and the detector contract are plain Java");

    @ArchTest
    static final ArchRule controllersAreNamedAndPlaced = classes()
            .that()
            .areAnnotatedWith(RestController.class)
            .should()
            .haveSimpleNameEndingWith("Controller")
            .andShould()
            .resideInAPackage("..controller..");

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
    static final ArchRule entitiesLiveInModel = classes()
            .that()
            .areAnnotatedWith(Entity.class)
            .should()
            .resideInAPackage("..model..");

    @ArchTest
    static final ArchRule constructorInjectionOnly = noFields()
            .should()
            .beAnnotatedWith(Autowired.class)
            .because("dependencies come through the constructor");

    @ArchTest
    static final ArchRule noStandardStreams = GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule noGenericExceptions = GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @ArchTest
    static final ArchRule noJavaUtilLogging = GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
}
