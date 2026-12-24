package br.unirio.cloudpath;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Fronteiras do ADR 0002. */
@Tag("unitario")
class ArquiteturaTest {

    private static final String RAIZ = "br.unirio.cloudpath";
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(RAIZ);

    @Test
    void compartilhadoNaoConheceModulosDeNegocio() {
        noClasses().that().resideInAPackage(RAIZ + ".shared..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        RAIZ + ".identity..", RAIZ + ".inventory..", RAIZ + ".decisionmodel..",
                        RAIZ + ".assessment..", RAIZ + ".audit..")
                .check(CLASSES);
    }

    @Test
    void dominioNaoDependeDoSpringNemDasOutrasCamadas() {
        noClasses().that().resideInAPackage(RAIZ + ".*.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", RAIZ + ".*.application..", RAIZ + ".*.infrastructure..", RAIZ + ".*.web..")
                .check(CLASSES);
    }

    @Test
    void webNaoAcessaPersistencia() {
        noClasses().that().resideInAPackage(RAIZ + ".*.web..")
                .should().dependOnClassesThat().resideInAPackage(RAIZ + ".*.infrastructure..")
                .check(CLASSES);
    }

    @Test
    void casosDeUsoNaoConhecemWeb() {
        noClasses().that().resideInAPackage(RAIZ + ".*.application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        RAIZ + ".identity.web..", RAIZ + ".inventory.web..", RAIZ + ".decisionmodel.web..",
                        RAIZ + ".assessment.web..")
                .check(CLASSES);
    }

    @Test
    void inventarioNaoConheceIdentidade() {
        noClasses().that().resideInAPackage(RAIZ + ".inventory..")
                .should().dependOnClassesThat().resideInAPackage(RAIZ + ".identity..")
                .check(CLASSES);
    }

    /** A avaliação usa o inventário e o motor; nunca o contrário. */
    @Test
    void avaliacaoFicaAcimaDoInventarioEDoMotor() {
        noClasses().that().resideInAnyPackage(RAIZ + ".inventory..", RAIZ + ".decisionmodel..", RAIZ + ".identity..")
                .should().dependOnClassesThat().resideInAPackage(RAIZ + ".assessment..")
                .check(CLASSES);
        noClasses().that().resideInAPackage(RAIZ + ".assessment..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        RAIZ + ".identity..", RAIZ + ".inventory.infrastructure..", RAIZ + ".decisionmodel.infrastructure..")
                .check(CLASSES);
    }

    /** O motor é dado e regra pura: não depende de persistência nem de outros módulos de negócio. */
    @Test
    void motorDeDecisaoEIndependente() {
        noClasses().that().resideInAPackage(RAIZ + ".decisionmodel.domain..")
                .should().dependOnClassesThat().resideOutsideOfPackages("java..", RAIZ + ".decisionmodel.domain..")
                .check(CLASSES);
        noClasses().that().resideInAPackage(RAIZ + ".decisionmodel..")
                .should().dependOnClassesThat().resideInAnyPackage(RAIZ + ".identity..", RAIZ + ".inventory..")
                .check(CLASSES);
    }

    @Test
    void modulosNaoTemCiclos() {
        slices().matching(RAIZ + ".(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
