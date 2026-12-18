package com.techchallenge.autorepair.infrastructure.plugin.services;

import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.entities.Customer;
import com.techchallenge.autorepair.core.domain.valueobjects.CustomerDocument;
import com.techchallenge.autorepair.core.repositories.CustomerRepository;
import com.techchallenge.autorepair.core.services.CustomerService;
import org.springframework.stereotype.Component;

/**
 * Operações técnicas do cliente (ADR-0016). Por enquanto todas vão ao
 * {@link CustomerRepository}; cada uma é um único comando SQL, atômico por si só. Se um
 * veículo ou uma OS for gravado entre a conferência e a exclusão, a FK {@code RESTRICT}
 * impede a exclusão (409 na API).
 */
@Component
public class CustomerServiceImpl implements CustomerService {

	private final CustomerRepository customerRepository;

	public CustomerServiceImpl(CustomerRepository customerRepository) {
		this.customerRepository = customerRepository;
	}

	@Override
	public Optional<Customer> findCustomer(UUID id) {
		return customerRepository.findById(id);
	}

	@Override
	public Optional<UUID> findCustomerIdByDocument(CustomerDocument document) {
		return customerRepository.findIdByDocument(document);
	}

	@Override
	public boolean hasAnyServiceOrder(UUID id) {
		return customerRepository.hasAnyServiceOrder(id);
	}

	@Override
	public boolean hasAnyVehicle(UUID id) {
		return customerRepository.hasAnyVehicle(id);
	}

	@Override
	public Customer save(Customer customer) {
		return customerRepository.save(customer);
	}

	@Override
	public void delete(Customer customer) {
		customerRepository.delete(customer);
	}

	@Override
	public Page<Customer> search(String nameContains, CustomerDocument document, Pagination pagination) {
		return customerRepository.search(nameContains, document, pagination);
	}

}
