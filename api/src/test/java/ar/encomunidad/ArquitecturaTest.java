package ar.encomunidad;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import ar.encomunidad.directorio.EdicionDelDirectorio;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Los límites entre módulos del monolito (ADR 2). Si una clase los cruza, falla la compilación y no la revisión. */
@AnalyzeClasses(packages = "ar.encomunidad", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule LA_RED_NO_DEPENDE_DE_NADA = classes().that().resideInAPackage("ar.encomunidad.red..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("ar.encomunidad.red..", "java..");

    @ArchTest
    static final ArchRule EL_DIRECTORIO_NO_USA_FRAMEWORKS = classes().that().resideInAPackage("ar.encomunidad.directorio")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("ar.encomunidad.directorio", "ar.encomunidad.red", "java..");

    @ArchTest
    static final ArchRule LAS_CUENTAS_NO_USAN_FRAMEWORKS = classes().that().resideInAPackage("ar.encomunidad.cuentas")
            .should().onlyDependOnClassesThat().resideInAnyPackage("ar.encomunidad.cuentas", "java..");

    @ArchTest
    static final ArchRule LAS_PROPUESTAS_NO_USAN_FRAMEWORKS = classes().that().resideInAPackage("ar.encomunidad.propuestas")
            .should().onlyDependOnClassesThat().resideInAnyPackage("ar.encomunidad.propuestas", "ar.encomunidad.auditoria", "ar.encomunidad.cuentas",
                    "ar.encomunidad.directorio", "ar.encomunidad.red", "java..");

    @ArchTest
    static final ArchRule EL_HISTORIAL_NO_USA_FRAMEWORKS = classes().that().resideInAPackage("ar.encomunidad.auditoria")
            .should().onlyDependOnClassesThat().resideInAnyPackage("ar.encomunidad.auditoria", "ar.encomunidad.cuentas",
                    "ar.encomunidad.directorio", "java..");

    @ArchTest
    static final ArchRule LOS_RECORRIDOS_NO_USAN_FRAMEWORKS = classes().that().resideInAPackage("ar.encomunidad.recorridos")
            .should().onlyDependOnClassesThat().resideInAnyPackage("ar.encomunidad.recorridos", "ar.encomunidad.auditoria",
                    "ar.encomunidad.cuentas", "ar.encomunidad.directorio", "ar.encomunidad.red", "java..");

    /** Un recorrido lee el directorio. El directorio no sabe que hay recorridos. */
    @ArchTest
    static final ArchRule SOLO_LA_WEB_USA_LOS_RECORRIDOS = noClasses()
            .that().resideOutsideOfPackages("ar.encomunidad.recorridos..", "ar.encomunidad.web..")
            .should().dependOnClassesThat().resideInAPackage("ar.encomunidad.recorridos..");

    /** Los acuerdos los deciden las partes: no pasan por las propuestas ni cambian el directorio. */
    @ArchTest
    static final ArchRule LOS_ACUERDOS_NO_USAN_FRAMEWORKS = classes().that().resideInAPackage("ar.encomunidad.acuerdos")
            .should().onlyDependOnClassesThat().resideInAnyPackage("ar.encomunidad.acuerdos", "ar.encomunidad.auditoria",
                    "ar.encomunidad.cuentas", "ar.encomunidad.directorio", "ar.encomunidad.red", "java..");

    @ArchTest
    static final ArchRule SOLO_LA_WEB_USA_LOS_ACUERDOS = noClasses()
            .that().resideOutsideOfPackages("ar.encomunidad.acuerdos..", "ar.encomunidad.web..")
            .should().dependOnClassesThat().resideInAPackage("ar.encomunidad.acuerdos..");

    /** Consultar no puede terminar en un registro: la consulta no llega al historial ni a las cuentas (ADR 12). */
    @ArchTest
    static final ArchRule LA_CONSULTA_NO_CONOCE_CUENTAS_NI_HISTORIAL = noClasses()
            .that().haveSimpleNameStartingWith("ConsultaDeRecorrido").or().haveSimpleName("RecorridosController")
            .should().dependOnClassesThat().resideInAPackage("ar.encomunidad.auditoria..")
            .orShould().dependOnClassesThat().haveSimpleName("EdicionDeRecorridos");

    /** Todo cambio al directorio entra como propuesta: no hay otra ruta de escritura. */
    @ArchTest
    static final ArchRule SOLO_LA_REVISION_EDITA_EL_DIRECTORIO = noClasses()
            .that().doNotHaveSimpleName("RevisionDePropuestas")
            // Quien la implementa y quien se la entrega a la revisión.
            .and().doNotHaveSimpleName("EdicionEnPostgres").and().doNotHaveSimpleName("ConfiguracionDePropuestas")
            .should().dependOnClassesThat().areAssignableTo(EdicionDelDirectorio.class);

    @ArchTest
    static final ArchRule SIN_CICLOS_ENTRE_MODULOS =
            slices().matching("ar.encomunidad.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule SIN_CICLOS_EN_EL_DIRECTORIO =
            slices().matching("ar.encomunidad.directorio.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule LA_WEB_NO_CONOCE_LA_BASE = noClasses().that().resideInAPackage("ar.encomunidad.web..")
            .should().dependOnClassesThat().resideInAnyPackage("ar.encomunidad.*.postgres..", "jakarta.persistence..");
}
