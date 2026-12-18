package com.techchallenge.autorepair.core.application;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.commands.customer.ChangeCustomerDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.DeleteCustomerCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.RegisterCustomerCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.SearchCustomersCommand;
import com.techchallenge.autorepair.core.domain.commands.customer.ViewCustomerDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.services.CustomerService;

/**
 * Casos de uso do cliente: a identificação e o cadastro do fluxo 1.1 do Event Storming,
 * mais os detalhes, a edição e a exclusão pedidos no enunciado.
 * <p>
 * Recebe os comandos já válidos (ADR-0017), com o CPF/CNPJ conferido pelo
 * {@link CustomerDocument}, e confere as regras que dependem dos dados gravados: o
 * cliente existe, o documento não é de outro cliente, e um cliente com OS ou com veículos
 * não é excluído. Como a entidade não tem operações (ADR-0019), a edição cria uma nova
 * instância, que o construtor do {@link Customer} revalida. Buscar e gravar fica com o
 * {@link CustomerService}.
 */
public class CustomerApplication {

	static final String NOT_FOUND_MESSAGE = "Cliente não encontrado.";
	static final String HAS_SERVICE_ORDERS_MESSAGE = "Não é possível excluir o cliente porque ele tem OS associada.";
	static final String HAS_VEHICLES_MESSAGE = "Não é possível excluir o cliente porque ele tem veículos "
			+ "cadastrados. Exclua os veículos antes.";

	private final CustomerService customerService;

	public CustomerApplication(CustomerService customerService) {
		this.customerService = customerService;
	}

	/** "Finaliza cadastro do cliente": o documento não pode ser de outro cliente. */
	public Customer registerCustomer(RegisterCustomerCommand command) {
		requireDocumentNotTaken(command.document(), null);
		return customerService
			.save(Customer.register(command.name(), command.document(), command.email(), command.phone()));
	}

	/** "Visualiza os dados do cliente". */
	public Customer viewCustomerDetails(ViewCustomerDetailsCommand command) {
		return findExisting(command.customerId());
	}

	/**
	 * "Pesquisa cadastro do cliente no sistema", na "Tela de listagem de clientes". Pelo
	 * documento, uma página vazia é o "Cliente não identificado".
	 */
	public Page<Customer> searchCustomers(SearchCustomersCommand command) {
		return customerService.search(command.nameContains(), command.document(), command.pagination());
	}

	/**
	 * "Altera os dados do cliente": nome, documento, e-mail e telefone. O documento novo
	 * não pode ser de outro cliente; o próprio cliente pode mantê-lo.
	 */
	public Customer changeCustomerDetails(ChangeCustomerDetailsCommand command) {
		Customer customer = findExisting(command.customerId());
		requireDocumentNotTaken(command.document(), customer.getId());
		return customerService.save(new Customer(customer.getId(), command.name(), command.document(),
				command.email(), command.phone(), customer.getVersion()));
	}

	/**
	 * "Exclui o cadastro do cliente". Um cliente que aparece em alguma OS não é excluído,
	 * porque a OS guarda quem foi atendido. Um cliente com veículos também não: o veículo
	 * é outro agregado e precisa ser excluído antes. Toda OS tem um veículo do cliente, por
	 * isso a OS é conferida primeiro, para a mensagem apontar o motivo principal.
	 */
	public void deleteCustomer(DeleteCustomerCommand command) {
		Customer customer = findExisting(command.customerId());
		if (customerService.hasAnyServiceOrder(customer.getId())) {
			throw new DomainException(HAS_SERVICE_ORDERS_MESSAGE);
		}
		if (customerService.hasAnyVehicle(customer.getId())) {
			throw new DomainException(HAS_VEHICLES_MESSAGE);
		}
		customerService.delete(customer);
	}

	private Customer findExisting(UUID id) {
		return customerService.findCustomer(id).orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
	}

	private void requireDocumentNotTaken(CustomerDocument document, UUID currentCustomerId) {
		customerService.findCustomerIdByDocument(document)
			.filter(ownerId -> !ownerId.equals(currentCustomerId))
			.ifPresent(ownerId -> {
				throw new DomainException("Já existe um cliente com este " + document.type() + ".");
			});
	}

}
