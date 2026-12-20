package com.techchallenge.autorepair.infrastructure.mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.customer.ChangeCustomerDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.RegisterCustomerCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.SearchCustomersCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.CustomerDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.CustomerResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.CustomerDbModel;
import org.junit.jupiter.api.Test;

class CustomerMapperTest {

	private static final UUID ID = UUID.randomUUID();
	private static final CustomerDocument CPF = CustomerDocument.of(DocumentType.CPF, "52998224725");
	private static final CustomerDetailsRequestModel DETAILS = new CustomerDetailsRequestModel(" Maria Silva ",
			DocumentType.CPF, "529.982.247-25", " maria@EXEMPLO.com ", "(11) 98765-4321");

	@Test
	void shouldMapTheDetailsToTheRegisterAndChangeCommands() {
		RegisterCustomerCommand register = CustomerMapper.toRegisterCommand(DETAILS);
		ChangeCustomerDetailsCommand change = CustomerMapper.toChangeDetailsCommand(ID, DETAILS);

		assertThat(register.name()).isEqualTo("Maria Silva");
		assertThat(register.document()).isEqualTo(CPF);
		assertThat(register.email()).isEqualTo(Email.of("maria@exemplo.com"));
		assertThat(register.phone()).isEqualTo(PhoneNumber.of("11987654321"));
		assertThat(change.customerId()).isEqualTo(ID);
		assertThat(change.document()).isEqualTo(CPF);
		assertThat(change.phone()).isEqualTo(PhoneNumber.of("11987654321"));
	}

	@Test
	void shouldLetTheValueObjectsRejectInvalidValues() {
		assertThatThrownBy(() -> CustomerMapper.toRegisterCommand(
				new CustomerDetailsRequestModel("Maria", DocumentType.CPF, "529.982.247-26", "maria@exemplo.com",
						"11987654321")))
			.isInstanceOf(DomainException.class)
			.hasMessage("CPF inválido.");
		assertThatThrownBy(() -> CustomerMapper.toChangeDetailsCommand(ID,
				new CustomerDetailsRequestModel("Maria", DocumentType.CPF, "52998224725", "maria", "11987654321")))
			.isInstanceOf(DomainException.class)
			.hasMessage("E-mail inválido.");
	}

	@Test
	void shouldMapTheCommandsById() {
		assertThat(CustomerMapper.toViewDetailsCommand(ID).customerId()).isEqualTo(ID);
		assertThat(CustomerMapper.toDeleteCommand(ID).customerId()).isEqualTo(ID);
	}

	@Test
	void shouldMapTheSearchWithAndWithoutTheDocument() {
		SearchCustomersCommand byDocument = CustomerMapper.toSearchCommand("Maria", DocumentType.CPF,
				"529.982.247-25", 2, 10);
		SearchCustomersCommand withoutDocument = CustomerMapper.toSearchCommand(null, null, " ", 0, 20);

		assertThat(byDocument.nameContains()).isEqualTo("Maria");
		assertThat(byDocument.document()).isEqualTo(CPF);
		assertThat(byDocument.pagination()).isEqualTo(new Pagination(2, 10));
		assertThat(withoutDocument.document()).isNull();
	}

	@Test
	void shouldRejectAnIncompleteDocumentInTheSearch() {
		assertThatThrownBy(() -> CustomerMapper.toSearchCommand(null, DocumentType.CPF, null, 0, 20))
			.isInstanceOf(DomainException.class)
			.hasMessage("O número do documento é obrigatório.");
		assertThatThrownBy(() -> CustomerMapper.toSearchCommand(null, null, "52998224725", 0, 20))
			.isInstanceOf(DomainException.class)
			.hasMessage("O tipo do documento é obrigatório.");
	}

	@Test
	void shouldMapTheCustomerToTheResponse() {
		CustomerResponseModel response = CustomerMapper.toResponse(new Customer(ID, "Maria Silva", CPF,
				Email.of("maria@exemplo.com"), PhoneNumber.of("(11) 98765-4321"), 3L));

		assertThat(response.id()).isEqualTo(ID);
		assertThat(response.name()).isEqualTo("Maria Silva");
		assertThat(response.documentType()).isEqualTo(DocumentType.CPF);
		assertThat(response.documentNumber()).isEqualTo("52998224725");
		assertThat(response.email()).isEqualTo("maria@exemplo.com");
		assertThat(response.phone()).isEqualTo("11987654321");
	}

	@Test
	void shouldMapTheRowToTheDomain() {
		Customer customer = CustomerMapper.toDomain(new CustomerDbModel(ID, "Oficina Ltda", DocumentType.CNPJ,
				"11222333000181", "contato@oficina.com", "1133334444", 2));

		assertThat(customer.getId()).isEqualTo(ID);
		assertThat(customer.getName()).isEqualTo("Oficina Ltda");
		assertThat(customer.getDocument()).isEqualTo(CustomerDocument.of(DocumentType.CNPJ, "11222333000181"));
		assertThat(customer.getEmail()).isEqualTo(Email.of("contato@oficina.com"));
		assertThat(customer.getPhone()).isEqualTo(PhoneNumber.of("1133334444"));
		assertThat(customer.getVersion()).isEqualTo(2L);
	}

}
