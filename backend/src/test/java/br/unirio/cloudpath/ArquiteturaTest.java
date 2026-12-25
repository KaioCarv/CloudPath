package br.unirio.cloudpath;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.stream.Collectors;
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
                        RAIZ + ".assessment..", RAIZ + ".review..", RAIZ + ".audit..", RAIZ + ".retention..")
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
                        RAIZ + ".assessment.web..", RAIZ + ".review.web..")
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

    /** A revisão lê a avaliação; a avaliação não conhece a revisão, e por isso não pode ser alterada por ela. */
    @Test
    void revisaoFicaAcimaDaAvaliacao() {
        noClasses().that().resideOutsideOfPackage(RAIZ + ".review..")
                .should().dependOnClassesThat().resideInAPackage(RAIZ + ".review..")
                .check(CLASSES);
        noClasses().that().resideInAPackage(RAIZ + ".review..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        RAIZ + ".identity..", RAIZ + ".assessment.infrastructure..", RAIZ + ".inventory.infrastructure..",
                        RAIZ + ".decisionmodel.infrastructure..")
                .check(CLASSES);
    }

    /** A limpeza apaga por funções do banco: não usa os outros módulos nem é usada por eles. */
    @Test
    void retencaoSoConheceAuditoria() {
        noClasses().that().resideOutsideOfPackage(RAIZ + ".retention..")
                .should().dependOnClassesThat().resideInAPackage(RAIZ + ".retention..")
                .check(CLASSES);
        noClasses().that().resideInAPackage(RAIZ + ".retention..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        RAIZ + ".identity..", RAIZ + ".inventory..", RAIZ + ".decisionmodel..", RAIZ + ".assessment..",
                        RAIZ + ".review..")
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

    /** No contrato OpenAPI, dois corpos com o mesmo nome simples viram um só, e uma das rotas fica descrita errada. */
    @Test
    void corposDaApiTemNomesUnicos() {
        var repetidos = CLASSES.stream()
                .filter(c -> c.getSimpleName().endsWith("Requisicao") || c.getSimpleName().endsWith("Resposta"))
                .collect(Collectors.groupingBy(JavaClass::getSimpleName, Collectors.counting()));
        assertThat(repetidos).isNotEmpty().allSatisfy((nome, total) -> assertThat(total).as(nome).isEqualTo(1));
    }

    @Test
    void modulosNaoTemCiclos() {
        slices().matching(RAIZ + ".(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
