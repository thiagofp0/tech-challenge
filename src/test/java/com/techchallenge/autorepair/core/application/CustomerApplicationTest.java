package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.customer.ChangeCustomerDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.DeleteCustomerCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.RegisterCustomerCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.SearchCustomersCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.ViewCustomerDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.core.services.CustomerService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerApplicationTest {

	private static final UUID ID = UUID.randomUUID();
	private static final CustomerDocument CPF = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final CustomerDocument CNPJ = CustomerDocument.of(DocumentType.CNPJ, "11222333000181");
	private static final Email EMAIL = Email.of("maria@exemplo.com");
	private static final Email NEW_EMAIL = Email.of("maria.silva@exemplo.com");
	private static final PhoneNumber PHONE = PhoneNumber.of("11987654321");
	private static final PhoneNumber NEW_PHONE = PhoneNumber.of("1133334444");

	@Mock
	private CustomerService customerService;

	@InjectMocks
	private CustomerApplication application;

	private static Customer maria() {
		return new Customer(ID, "Maria Silva", CPF, EMAIL, PHONE, 3L);
	}

	private void givenSavedAsIs() {
		when(customerService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Nested
	class RegisterCustomer {

		@Test
		void shouldRegisterTheCustomer() {
			when(customerService.findCustomerIdByDocument(CPF)).thenReturn(Optional.empty());
			givenSavedAsIs();

			Customer customer = application
				.registerCustomer(new RegisterCustomerCommand("Maria Silva", CPF, EMAIL, PHONE));

			assertThat(customer.getId()).isNotNull();
			assertThat(customer.getName()).isEqualTo("Maria Silva");
			assertThat(customer.getDocument()).isEqualTo(CPF);
			assertThat(customer.getEmail()).isEqualTo(EMAIL);
			assertThat(customer.getPhone()).isEqualTo(PHONE);
			assertThat(customer.getVersion()).isNull();
		}

		@Test
		void shouldNotRegisterWhenTheDocumentBelongsToAnotherCustomer() {
			when(customerService.findCustomerIdByDocument(CNPJ)).thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(
					() -> application.registerCustomer(new RegisterCustomerCommand("Oficina", CNPJ, EMAIL, PHONE)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe um cliente com este CNPJ.");
			verify(customerService, never()).save(any());
		}

	}

	@Nested
	class ViewCustomerDetails {

		@Test
		void shouldReturnTheCustomer() {
			Customer customer = maria();
			when(customerService.findCustomer(ID)).thenReturn(Optional.of(customer));

			assertThat(application.viewCustomerDetails(new ViewCustomerDetailsCommand(ID))).isSameAs(customer);
		}

		@Test
		void shouldNotFindAnUnknownCustomer() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.viewCustomerDetails(new ViewCustomerDetailsCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado.");
		}

	}

	@Nested
	class SearchCustomers {

		@Test
		void shouldSearchWithTheFiltersOfTheCommand() {
			Pagination pagination = new Pagination(1, 10);
			Page<Customer> page = new Page<>(List.of(maria()), pagination, 11);
			when(customerService.search("Maria", CPF, pagination)).thenReturn(page);

			assertThat(application.searchCustomers(new SearchCustomersCommand(" Maria ", CPF, pagination)))
				.isSameAs(page);
		}

	}

	@Nested
	class ChangeCustomerDetails {

		@Test
		void shouldChangeTheDetailsKeepingTheIdAndVersion() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.of(maria()));
			when(customerService.findCustomerIdByDocument(CNPJ)).thenReturn(Optional.empty());
			givenSavedAsIs();

			Customer changed = application.changeCustomerDetails(
					new ChangeCustomerDetailsCommand(ID, "Maria Silva ME", CNPJ, NEW_EMAIL, NEW_PHONE));

			assertThat(changed.getId()).isEqualTo(ID);
			assertThat(changed.getName()).isEqualTo("Maria Silva ME");
			assertThat(changed.getDocument()).isEqualTo(CNPJ);
			assertThat(changed.getEmail()).isEqualTo(NEW_EMAIL);
			assertThat(changed.getPhone()).isEqualTo(NEW_PHONE);
			assertThat(changed.getVersion()).isEqualTo(3L);
		}

		@Test
		void shouldKeepItsOwnDocument() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.of(maria()));
			when(customerService.findCustomerIdByDocument(CPF)).thenReturn(Optional.of(ID));
			givenSavedAsIs();

			assertThat(application
				.changeCustomerDetails(new ChangeCustomerDetailsCommand(ID, "Maria S.", CPF, EMAIL, PHONE))
				.getName()).isEqualTo("Maria S.");
		}

		@Test
		void shouldNotTakeTheDocumentOfAnotherCustomer() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.of(maria()));
			when(customerService.findCustomerIdByDocument(CNPJ)).thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(() -> application
				.changeCustomerDetails(new ChangeCustomerDetailsCommand(ID, "Maria", CNPJ, EMAIL, PHONE)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe um cliente com este CNPJ.");
			verify(customerService, never()).save(any());
		}

		@Test
		void shouldNotChangeAnUnknownCustomer() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.changeCustomerDetails(new ChangeCustomerDetailsCommand(ID, "Maria", CPF, EMAIL, PHONE)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado.");
			verify(customerService, never()).save(any());
		}

	}

	@Nested
	class DeleteCustomer {

		@Test
		void shouldDeleteACustomerWithoutServiceOrdersOrVehicles() {
			Customer customer = maria();
			when(customerService.findCustomer(ID)).thenReturn(Optional.of(customer));
			when(customerService.hasAnyServiceOrder(ID)).thenReturn(false);
			when(customerService.hasAnyVehicle(ID)).thenReturn(false);

			application.deleteCustomer(new DeleteCustomerCommand(ID));

			verify(customerService).delete(customer);
		}

		@Test
		void shouldNotDeleteACustomerWithAServiceOrder() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.of(maria()));
			when(customerService.hasAnyServiceOrder(ID)).thenReturn(true);

			assertThatThrownBy(() -> application.deleteCustomer(new DeleteCustomerCommand(ID)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Não é possível excluir o cliente porque ele tem OS associada.");
			verify(customerService, never()).delete(any());
		}

		@Test
		void shouldNotDeleteACustomerWithVehicles() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.of(maria()));
			when(customerService.hasAnyServiceOrder(ID)).thenReturn(false);
			when(customerService.hasAnyVehicle(ID)).thenReturn(true);

			assertThatThrownBy(() -> application.deleteCustomer(new DeleteCustomerCommand(ID)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Não é possível excluir o cliente porque ele tem veículos cadastrados. "
						+ "Exclua os veículos antes.");
			verify(customerService, never()).delete(any());
		}

		@Test
		void shouldNotDeleteAnUnknownCustomer() {
			when(customerService.findCustomer(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.deleteCustomer(new DeleteCustomerCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Cliente não encontrado.");
			verify(customerService, never()).delete(any());
		}

	}

}
