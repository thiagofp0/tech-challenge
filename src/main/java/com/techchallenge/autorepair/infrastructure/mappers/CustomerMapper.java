package com.techchallenge.autorepair.infrastructure.mappers;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.customer.ChangeCustomerDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.DeleteCustomerCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.RegisterCustomerCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.SearchCustomersCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.ViewCustomerDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.enums.DocumentType;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.domain.valueobjects.Email;
import com.techchallenge.autorepair.core.domain.valueobjects.PhoneNumber;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.CustomerDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.CustomerResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.CustomerDbModel;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Conversões do cliente: o corpo e os parâmetros das requisições viram os comandos do
 * core (ADR-0017), com o documento, o e-mail e o telefone já como value objects, que se
 * validam ao serem criados; o {@link Customer} vira o corpo da resposta, e a linha de
 * {@code customer} vira o {@link Customer}.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CustomerMapper {

	public static RegisterCustomerCommand toRegisterCommand(CustomerDetailsRequestModel request) {
		return new RegisterCustomerCommand(request.name(),
				CustomerDocument.of(request.documentType(), request.documentNumber()), Email.of(request.email()),
				PhoneNumber.of(request.phone()));
	}

	public static ChangeCustomerDetailsCommand toChangeDetailsCommand(UUID id, CustomerDetailsRequestModel request) {
		return new ChangeCustomerDetailsCommand(id, request.name(),
				CustomerDocument.of(request.documentType(), request.documentNumber()), Email.of(request.email()),
				PhoneNumber.of(request.phone()));
	}

	public static ViewCustomerDetailsCommand toViewDetailsCommand(UUID id) {
		return new ViewCustomerDetailsCommand(id);
	}

	public static DeleteCustomerCommand toDeleteCommand(UUID id) {
		return new DeleteCustomerCommand(id);
	}

	/**
	 * Sem tipo nem número, não há filtro de documento. Com só um dos dois, o
	 * {@link CustomerDocument} recusa o valor incompleto, com a mesma mensagem do cadastro.
	 */
	public static SearchCustomersCommand toSearchCommand(String name, DocumentType documentType,
			String documentNumber, int page, int size) {
		boolean noDocument = documentType == null && (documentNumber == null || documentNumber.isBlank());
		CustomerDocument document = noDocument ? null : CustomerDocument.of(documentType, documentNumber);
		return new SearchCustomersCommand(name, document, new Pagination(page, size));
	}

	public static CustomerResponseModel toResponse(Customer customer) {
		return new CustomerResponseModel(customer.getId(), customer.getName(), customer.getDocument().type(),
				customer.getDocument().number(), customer.getEmail().value(), customer.getPhone().value());
	}

	public static Customer toDomain(CustomerDbModel row) {
		return new Customer(row.id(), row.name(), CustomerDocument.of(row.documentType(), row.documentNumber()),
				Email.of(row.email()), PhoneNumber.of(row.phone()), row.version());
	}

}
