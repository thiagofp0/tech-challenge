package com.techchallenge.autorepair;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.techchallenge.autorepair.core.domain.enums.ServiceOrderStatus;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Regras de arquitetura verificadas no bytecode de produção (ADR-0029).
 */
@AnalyzeClasses(packages = "com.techchallenge.autorepair", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

	private static final String CORE = "com.techchallenge.autorepair.core..";

	/**
	 * Arquitetura hexagonal (ADR-0002): o {@code core} só conhece o JDK e a si mesmo, nunca
	 * a {@code infrastructure}, o Spring, o Jakarta ou um framework de persistência. Do
	 * Lombok, que o domínio usa para os getters, só o {@code @lombok.Generated} chega ao
	 * bytecode (marca o código gerado para o JaCoCo ignorar) e é aceito.
	 */
	@ArchTest
	static final ArchRule coreDependsOnlyOnTheJdkAndOnItself = classes().that()
		.resideInAPackage(CORE)
		.should()
		.onlyDependOnClassesThat(resideInAnyPackage("java..", CORE).or(name("lombok.Generated")))
		.because("o core não pode depender da infrastructure nem de frameworks (ADR-0002)");

	/** O JDBC é do JDK, mas é persistência: fica na {@code infrastructure} (ADR-0003). */
	@ArchTest
	static final ArchRule coreDoesNotUseJdbc = noClasses().that()
		.resideInAPackage(CORE)
		.should()
		.dependOnClassesThat()
		.resideInAPackage("java.sql..")
		.because("a persistência fica na infrastructure (ADR-0003)");

	/**
	 * O status da OS só muda pela política da ação (ADR-0006, issue #34): nenhum corpo de
	 * requisição pode trazer o status.
	 */
	@ArchTest
	static final ArchRule requestModelsDoNotCarryTheServiceOrderStatus = noClasses().that()
		.resideInAPackage("..infrastructure.dto.api.requestmodel..")
		.should()
		.dependOnClassesThat()
		.areAssignableTo(ServiceOrderStatus.class)
		.because("nenhuma API define o status da OS diretamente (ADR-0006)");

	/**
	 * Nenhum comando de negócio recebe o status da OS: ele vem do
	 * {@code ServiceOrderAction} na Application (ADR-0006, issue #34).
	 */
	@ArchTest
	static final ArchRule commandsDoNotCarryTheServiceOrderStatus = noClasses().that()
		.resideInAPackage("..core.domain.commands..")
		.should()
		.dependOnClassesThat()
		.areAssignableTo(ServiceOrderStatus.class)
		.because("o status resulta da ação, não de quem a pede (ADR-0006)");

}
