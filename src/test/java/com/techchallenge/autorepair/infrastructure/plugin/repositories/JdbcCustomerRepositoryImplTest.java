package com.techchallenge.autorepair.infrastructure.plugin.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Persistência do cliente num PostgreSQL real (Testcontainers). Cada teste roda numa
 * transação desfeita no fim; mesmo assim, os nomes levam um prefixo único e os CPFs são
 * aleatórios, porque outros testes gravam clientes no mesmo banco.
 */
@DataJdbcTest
@Import({ PostgresTestcontainersConfig.class, JdbcCustomerRepositoryImpl.class })
class JdbcCustomerRepositoryImplTest {

	private static final Email EMAIL = Email.of("maria@exemplo.com");
	private static final PhoneNumber PHONE = PhoneNumber.of("(11) 98765-4321");

	@Autowired
	private JdbcCustomerRepositoryImpl repository;

	@Autowired
	private JdbcClient jdbcClient;

	private String prefix;

	@BeforeEach
	void uniquePrefix() {
		prefix = "t" + UUID.randomUUID().toString().substring(0, 8) + " ";
	}

	@Test
	void shouldInsertANewCustomerWithVersionZeroAndFindIt() {
		CustomerDocument cpf = randomCpf();
		Customer customer = Customer.register(prefix + "Maria Silva", cpf, EMAIL, PHONE);

		assertThat(repository.save(customer).getVersion()).isZero();

		Customer found = repository.findById(customer.getId()).orElseThrow();
		assertThat(found.getName()).isEqualTo(prefix + "Maria Silva");
		assertThat(found.getDocument()).isEqualTo(cpf);
		assertThat(found.getEmail()).isEqualTo(EMAIL);
		assertThat(found.getPhone()).isEqualTo(PHONE);
		assertThat(found.getVersion()).isZero();
	}

	@Test
	void shouldStoreAnAlphanumericCnpj() {
		CustomerDocument cnpj = CustomerDocument.of(DocumentType.CNPJ, "12.ABC.345/01DE-35");
		Customer saved = repository.save(Customer.register(prefix + "Oficina", cnpj, EMAIL, PHONE));

		assertThat(repository.findById(saved.getId()).orElseThrow().getDocument()).isEqualTo(cnpj);
	}

	@Test
	void shouldNotFindAnUnknownCustomer() {
		assertThat(repository.findById(UUID.randomUUID())).isEmpty();
	}

	@Test
	void shouldUpdateAndIncrementTheVersion() {
		Customer saved = repository.save(customer("Maria Silva"));
		CustomerDocument otherCpf = randomCpf();
		Customer changed = new Customer(saved.getId(), prefix + "Maria Silva ME", otherCpf,
				Email.of("contato@exemplo.com"), PhoneNumber.of("1133334444"), saved.getVersion());

		assertThat(repository.save(changed).getVersion()).isEqualTo(1L);

		Customer found = repository.findById(saved.getId()).orElseThrow();
		assertThat(found.getName()).isEqualTo(prefix + "Maria Silva ME");
		assertThat(found.getDocument()).isEqualTo(otherCpf);
		assertThat(found.getEmail()).isEqualTo(Email.of("contato@exemplo.com"));
		assertThat(found.getPhone()).isEqualTo(PhoneNumber.of("1133334444"));
		assertThat(found.getVersion()).isEqualTo(1L);
	}

	@Test
	void shouldNotUpdateFromAStaleVersion() {
		Customer saved = repository.save(customer("Maria Silva"));
		repository.save(saved);

		assertThatThrownBy(() -> repository.save(saved)).isInstanceOf(OptimisticLockingFailureException.class);
	}

	@Test
	void shouldDeleteTheCustomer() {
		Customer saved = repository.save(customer("Maria Silva"));

		repository.delete(saved);

		assertThat(repository.findById(saved.getId())).isEmpty();
	}

	@Test
	void shouldNotDeleteFromAStaleVersion() {
		Customer saved = repository.save(customer("Maria Silva"));
		repository.save(saved);

		assertThatThrownBy(() -> repository.delete(saved)).isInstanceOf(OptimisticLockingFailureException.class);
		assertThat(repository.findById(saved.getId())).isPresent();
	}

	@Test
	void shouldNotDeleteACustomerWithAVehicle() {
		Customer saved = repository.save(customer("Maria Silva"));
		ServiceOrderTestFixtures.insertVehicle(jdbcClient, saved.getId());

		assertThatThrownBy(() -> repository.delete(saved)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void shouldFindTheIdByDocument() {
		Customer saved = repository.save(customer("Maria Silva"));

		assertThat(repository.findIdByDocument(saved.getDocument())).contains(saved.getId());
		assertThat(repository.findIdByDocument(randomCpf())).isEmpty();
	}

	@Test
	void shouldNotInsertTwoCustomersWithTheSameDocument() {
		Customer saved = repository.save(customer("Maria Silva"));

		assertThatThrownBy(
				() -> repository.save(Customer.register(prefix + "Outra", saved.getDocument(), EMAIL, PHONE)))
			.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void shouldTellWhetherTheCustomerHasVehiclesOrServiceOrders() {
		Customer withOrder = repository.save(customer("Com OS"));
		Customer withVehicle = repository.save(customer("Com veículo"));
		Customer withNothing = repository.save(customer("Sem nada"));
		ServiceOrderTestFixtures.insertServiceOrder(jdbcClient, withOrder.getId());
		ServiceOrderTestFixtures.insertVehicle(jdbcClient, withVehicle.getId());

		assertThat(repository.hasAnyServiceOrder(withOrder.getId())).isTrue();
		assertThat(repository.hasAnyVehicle(withOrder.getId())).isTrue();
		assertThat(repository.hasAnyServiceOrder(withVehicle.getId())).isFalse();
		assertThat(repository.hasAnyVehicle(withVehicle.getId())).isTrue();
		assertThat(repository.hasAnyServiceOrder(withNothing.getId())).isFalse();
		assertThat(repository.hasAnyVehicle(withNothing.getId())).isFalse();
	}

	@Test
	void shouldSearchByNameIgnoringCaseOrderedByName() {
		repository.save(customer("Maria Souza"));
		repository.save(customer("João Lima"));
		repository.save(customer("maria Alves"));

		Page<Customer> page = repository.search(prefix + "MARIA", null, Pagination.firstPage());

		assertThat(page.items()).extracting(Customer::getName)
			.containsExactly(prefix + "maria Alves", prefix + "Maria Souza");
		assertThat(page.totalItems()).isEqualTo(2);
	}

	@Test
	void shouldSearchByTheExactDocument() {
		Customer maria = repository.save(customer("Maria"));
		repository.save(customer("João"));

		Page<Customer> byDocument = repository.search(null, maria.getDocument(), Pagination.firstPage());

		assertThat(byDocument.items()).containsExactly(maria);
		assertThat(byDocument.totalItems()).isEqualTo(1);
		assertThat(repository.search(prefix + "João", maria.getDocument(), Pagination.firstPage()).items()).isEmpty();
		assertThat(repository.search(null, randomCpf(), Pagination.firstPage()).totalItems()).isZero();
	}

	@Test
	void shouldPaginateKeepingTheTotal() {
		for (String name : new String[] { "A", "B", "C", "D", "E" }) {
			repository.save(customer(name));
		}

		Page<Customer> secondPage = repository.search(prefix, null, new Pagination(1, 2));

		assertThat(secondPage.items()).extracting(Customer::getName).containsExactly(prefix + "C", prefix + "D");
		assertThat(secondPage.totalItems()).isEqualTo(5);
		assertThat(secondPage.totalPages()).isEqualTo(3);
	}

	@Test
	void shouldTreatLikeWildcardsAsLiteralText() {
		repository.save(customer("Ana_Maria"));
		repository.save(customer("AnaXMaria"));

		assertThat(repository.search(prefix + "Ana_", null, Pagination.firstPage()).items())
			.extracting(Customer::getName)
			.containsExactly(prefix + "Ana_Maria");
	}

	private Customer customer(String name) {
		return Customer.register(prefix + name, randomCpf(), EMAIL, PHONE);
	}

	private static CustomerDocument randomCpf() {
		return CustomerDocument.of(DocumentType.CPF, ServiceOrderTestFixtures.randomCpf());
	}

}
