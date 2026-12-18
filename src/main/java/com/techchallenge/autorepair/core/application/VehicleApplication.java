package com.techchallenge.autorepair.core.application;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.commands.vehicle.ChangeVehicleDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.DeleteVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.RegisterVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.SearchVehiclesCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.TransferVehicleCommand;
import com.techchallenge.autorepair.core.domain.commands.vehicle.ViewVehicleDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.Vehicle;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.VehicleService;

/**
 * Casos de uso do veículo: a identificação e o cadastro do fluxo 1.2 do Event Storming,
 * mais os detalhes, a edição, a transferência para outro dono e a exclusão.
 * <p>
 * Recebe os comandos já válidos (ADR-0017), com a placa conferida pela
 * {@link LicensePlate}, e confere as regras que dependem dos dados gravados: o veículo e
 * o cliente dono existem, a placa não é de outro veículo (é única no sistema, não só
 * entre os veículos do cliente), a transferência vai para outro cliente, e um veículo com
 * OS não é excluído. O cliente é outro agregado e só é consultado pelo
 * {@link CustomerService}. Como a entidade não tem operações (ADR-0019), a edição e a
 * transferência criam uma nova instância, que o construtor do {@link Vehicle} revalida.
 */
public class VehicleApplication {

	static final String NOT_FOUND_MESSAGE = "Veículo não encontrado.";
	static final String CUSTOMER_NOT_FOUND_MESSAGE = "Cliente não encontrado.";
	static final String LICENSE_PLATE_TAKEN_MESSAGE = "Já existe um veículo com esta placa.";
	static final String SAME_OWNER_MESSAGE = "O veículo já pertence a este cliente.";
	static final String HAS_SERVICE_ORDERS_MESSAGE = "Não é possível excluir o veículo porque ele tem OS associada.";

	private final VehicleService vehicleService;
	private final CustomerService customerService;

	public VehicleApplication(VehicleService vehicleService, CustomerService customerService) {
		this.vehicleService = vehicleService;
		this.customerService = customerService;
	}

	/** "Finaliza cadastro do veículo": o dono existe e a placa não é de outro veículo. */
	public Vehicle registerVehicle(RegisterVehicleCommand command) {
		requireExistingCustomer(command.customerId());
		requireLicensePlateNotTaken(command.licensePlate(), null);
		return vehicleService.save(Vehicle.register(command.customerId(), command.licensePlate(), command.brand(),
				command.model(), command.modelYear()));
	}

	/** "Visualiza os dados do veículo". */
	public Vehicle viewVehicleDetails(ViewVehicleDetailsCommand command) {
		return findExisting(command.vehicleId());
	}

	/**
	 * "Pesquisa placa do veículo na lista de veículos do cliente", na "Tela de veículos do
	 * cliente". Filtrando por um cliente, ele precisa existir; com cliente e placa, uma
	 * página vazia é o "Veículo não identificado".
	 */
	public Page<Vehicle> searchVehicles(SearchVehiclesCommand command) {
		if (command.customerId() != null) {
			requireExistingCustomer(command.customerId());
		}
		return vehicleService.search(command.customerId(), command.licensePlate(), command.pagination());
	}

	/**
	 * "Altera os dados do veículo": placa, marca, modelo e ano. A placa nova não pode ser de
	 * outro veículo; o próprio veículo pode mantê-la. O dono não muda.
	 */
	public Vehicle changeVehicleDetails(ChangeVehicleDetailsCommand command) {
		Vehicle vehicle = findExisting(command.vehicleId());
		requireLicensePlateNotTaken(command.licensePlate(), vehicle.getId());
		return vehicleService.save(new Vehicle(vehicle.getId(), vehicle.getCustomerId(), command.licensePlate(),
				command.brand(), command.model(), command.modelYear(), vehicle.getVersion()));
	}

	/**
	 * "Transfere o veículo para outro cliente": o novo dono existe e é outro cliente. As OS
	 * já abertas guardam o cliente atendido nelas e não mudam; a consulta de status pelo
	 * cliente (ADR-0007) passa a valer só para o novo dono.
	 */
	public Vehicle transferVehicle(TransferVehicleCommand command) {
		Vehicle vehicle = findExisting(command.vehicleId());
		if (vehicle.getCustomerId().equals(command.newCustomerId())) {
			throw new DomainException(SAME_OWNER_MESSAGE);
		}
		requireExistingCustomer(command.newCustomerId());
		return vehicleService.save(new Vehicle(vehicle.getId(), command.newCustomerId(), vehicle.getLicensePlate(),
				vehicle.getBrand(), vehicle.getModel(), vehicle.getModelYear(), vehicle.getVersion()));
	}

	/**
	 * "Exclui o cadastro do veículo". Um veículo que aparece em alguma OS não é excluído,
	 * porque a OS guarda em qual veículo o serviço foi feito.
	 */
	public void deleteVehicle(DeleteVehicleCommand command) {
		Vehicle vehicle = findExisting(command.vehicleId());
		if (vehicleService.hasAnyServiceOrder(vehicle.getId())) {
			throw new DomainException(HAS_SERVICE_ORDERS_MESSAGE);
		}
		vehicleService.delete(vehicle);
	}

	private Vehicle findExisting(UUID id) {
		return vehicleService.findVehicle(id).orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));
	}

	private void requireExistingCustomer(UUID customerId) {
		if (customerService.findCustomer(customerId).isEmpty()) {
			throw new NotFoundException(CUSTOMER_NOT_FOUND_MESSAGE);
		}
	}

	private void requireLicensePlateNotTaken(LicensePlate licensePlate, UUID currentVehicleId) {
		vehicleService.findVehicleIdByLicensePlate(licensePlate)
			.filter(ownerId -> !ownerId.equals(currentVehicleId))
			.ifPresent(ownerId -> {
				throw new DomainException(LICENSE_PLATE_TAKEN_MESSAGE);
			});
	}

}
