package com.example.quizlet.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;

import java.util.List;
import java.util.stream.Stream;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackages;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/**
 * Hexagonal/DDD rule enforcement for the four bounded contexts
 * (identity, catalog, study, review) + shared kernel.
 *
 * Documents the AS-BUILT seams — including the two deliberate, documented
 * exceptions (see development-guidelines.md / refactoring-report.md §6):
 *   1. persistence adapters FK-join identity's UserEntity (partner tables)
 *   2. web adapters unwrap the identity UserPrincipal (principal convention)
 */
@AnalyzeClasses(packages = "com.example.quizlet", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final List<String> CONTEXTS =
            List.of("identity", "catalog", "study", "review");

    private static final String ROOT = "com.example.quizlet.";

    // ------------------------------------------------------------------
    // 1. Domain purity — domain models depend on NOTHING but the JDK/Lombok.
    //    No Spring, JPA, Hibernate, jakarta, javax anywhere.
    // ------------------------------------------------------------------
    @ArchTest
    static final ArchRule domainModelsArePure = ArchRuleDefinition.noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..",
                    "org.hibernate..",
                    "jakarta..",
                    "javax..")
            .because("domain models are the pure center of each context");

    @ArchTest
    static final ArchRule domainDependsOnNoInternalLayer = ArchRuleDefinition.noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..application..", "..infrastructure..")
            .because("domain is the innermost layer");

    // ------------------------------------------------------------------
    // 2. Application independence — use cases speak to ports only, never
    //    to infrastructure adapters (their own or any other context's).
    // ------------------------------------------------------------------
    @ArchTest
    static final ArchRule applicationDoesNotDependOnInfrastructure = ArchRuleDefinition.noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
            .because("hexagonal: application core is framework-free; ports face out");

    // ------------------------------------------------------------------
    // 3. Web adapters are thin — controllers use port/in interfaces and
    //    DTOs; they must not touch persistence adapters or service impls.
    // ------------------------------------------------------------------
    @ArchTest
    static final ArchRule webAdaptersUsePortsNotImplementations = ArchRuleDefinition.noClasses()
            .that().resideInAPackage("..adapter.in.web..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "..adapter.out.persistence..", "..application.service..")
            // the identity adapter.out.security wrapper (UserPrincipal) is the
            // documented principal-unwrap seam and stays allowed here
            .because("controllers depend on the use-case interface, not the impl");

    // ------------------------------------------------------------------
    // 4. Cross-context isolation — a context reaches another context ONLY
    //    via its application layer (port.in / port.out / dto) or shared.
    //    Other contexts' domain and infrastructure are off-limits, with
    //    the documented identity exceptions carved out below.
    // ------------------------------------------------------------------

    /** identity infrastructure that is deliberately reachable:
     *  persistence (FK joins on users) + security (UserPrincipal unwrap). */
    private static final DescribedPredicate<JavaClass> IDENTITY_INFRA_EXCEPT_DOCUMENTED =
            resideInAPackage(ROOT + "identity.infrastructure..")
                    .and(resideOutsideOfPackages(
                            ROOT + "identity.infrastructure.adapter.out.persistence",
                            ROOT + "identity.infrastructure.adapter.out.security"));

    @ArchTest
    static void contextsReachEachOtherOnlyThroughApplicationOrShared(JavaClasses classes) {
        for (String ctx : CONTEXTS) {
            for (String other : CONTEXTS) {
                if (other.equals(ctx)) {
                    continue;
                }
                // "Internals" of another context = its domain, its service impls and
                // its infrastructure. For identity, the infrastructure part carries
                // the two documented seams as carve-outs.
                DescribedPredicate<JavaClass> otherInternals =
                        resideInAPackage(ROOT + other + ".domain..")
                                .or(resideInAPackage(ROOT + other + ".application.service.."));
                if (other.equals("identity")) {
                    otherInternals = otherInternals.or(IDENTITY_INFRA_EXCEPT_DOCUMENTED);
                } else {
                    otherInternals = otherInternals
                            .or(resideInAPackage(ROOT + other + ".infrastructure.."));
                }

                ArchRuleDefinition.noClasses()
                        .that().resideInAPackage(ROOT + ctx + "..")
                        .should().dependOnClassesThat(otherInternals)
                        .because("contexts communicate only through application ports/dto or shared")
                        .check(classes);
            }
        }
    }

    // ------------------------------------------------------------------
    // 5. Layer skeleton — domain → application ← infrastructure (adapters
    //    point inward); shared is importable by everyone.
    // ------------------------------------------------------------------
    @ArchTest
    static final ArchRule hexagonalLayering = layeredArchitecture().consideringOnlyDependenciesInLayers()
            .layer("Domain").definedBy("..domain..")
            .layer("Application").definedBy("..application..")
            .layer("Infrastructure").definedBy("..infrastructure..")
            .whereLayer("Domain").mayOnlyBeAccessedByLayers("Application", "Infrastructure")
            .whereLayer("Application").mayOnlyBeAccessedByLayers("Infrastructure")
            .whereLayer("Infrastructure").mayNotBeAccessedByAnyLayer();
}
