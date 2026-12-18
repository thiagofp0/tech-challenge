package com.techchallenge.autorepair.infrastructure.plugin.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.repositories.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** As operações técnicas do cliente vão ao repositório do agregado. */
@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

	private static final CustomerDocument CPF = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final Customer CUSTOMER = Customer.register("Maria Silva", CPF, Email.of("maria@exemplo.com"),
			PhoneNumber.of("11987654321"));

	@Mock
	private CustomerRepository repository;

	@InjectMocks
	private CustomerServiceImpl service;

	@Test
	void shouldFindTheCustomerAndTheIdByDocument() {
		when(repository.findById(CUSTOMER.getId())).thenReturn(Optional.of(CUSTOMER));
		when(repository.findIdByDocument(CPF)).thenReturn(Optional.of(CUSTOMER.getId()));

		assertThat(service.findCustomer(CUSTOMER.getId())).contains(CUSTOMER);
		assertThat(service.findCustomerIdByDocument(CPF)).contains(CUSTOMER.getId());
	}

	@Test
	void shouldTellWhetherTheCustomerHasServiceOrdersOrVehicles() {
		UUID id = UUID.randomUUID();
		when(repository.hasAnyServiceOrder(id)).thenReturn(true);
		when(repository.hasAnyVehicle(id)).thenReturn(false);

		assertThat(service.hasAnyServiceOrder(id)).isTrue();
		assertThat(service.hasAnyVehicle(id)).isFalse();
	}

	@Test
	void shouldSaveAndDelete() {
		when(repository.save(CUSTOMER)).thenReturn(CUSTOMER);

		assertThat(service.save(CUSTOMER)).isSameAs(CUSTOMER);
		service.delete(CUSTOMER);

		verify(repository).delete(CUSTOMER);
	}

	@Test
	void shouldSearch() {
		Page<Customer> page = new Page<>(List.of(CUSTOMER), Pagination.firstPage(), 1);
		when(repository.search("Maria", CPF, Pagination.firstPage())).thenReturn(page);

		assertThat(service.search("Maria", CPF, Pagination.firstPage())).isSameAs(page);
	}

}
