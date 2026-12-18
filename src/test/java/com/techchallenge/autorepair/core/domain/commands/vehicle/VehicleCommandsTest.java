package com.techchallenge.autorepair.core.domain.commands.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Regras de construção dos comandos do veículo (ADR-0017, ADR-0019). */
class VehicleCommandsTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");
	private static final ModelYear YEAR = ModelYear.of(2022);

	@Nested
	class RegisterVehicle {

		@Test
		void shouldTrimTheBrandAndTheModel() {
			RegisterVehicleCommand command = new RegisterVehicleCommand(CUSTOMER_ID, PLATE, " Fiat ", " Argo ", YEAR);

			assertThat(command.customerId()).isEqualTo(CUSTOMER_ID);
			assertThat(command.licensePlate()).isEqualTo(PLATE);
			assertThat(command.brand()).isEqualTo("Fiat");
			assertThat(command.model()).isEqualTo("Argo");
			assertThat(command.modelYear()).isEqualTo(YEAR);
		}

		@Test
		void shouldRequireTheOwnerThePlateAndTheYear() {
			assertThatThrownBy(() -> new RegisterVehicleCommand(null, PLATE, "Fiat", "Argo", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("O cliente dono do veículo é obrigatório.");
			assertThatThrownBy(() -> new RegisterVehicleCommand(CUSTOMER_ID, null, "Fiat", "Argo", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("A placa do veículo é obrigatória.");
			assertThatThrownBy(() -> new RegisterVehicleCommand(CUSTOMER_ID, PLATE, "Fiat", "Argo", null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O ano do modelo é obrigatório.");
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "  ")
		void shouldRequireTheBrandAndTheModel(String text) {
			assertThatThrownBy(() -> new RegisterVehicleCommand(CUSTOMER_ID, PLATE, text, "Argo", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("A marca do veículo é obrigatória.");
			assertThatThrownBy(() -> new RegisterVehicleCommand(CUSTOMER_ID, PLATE, "Fiat", text, YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("O modelo do veículo é obrigatório.");
		}

		@Test
		void shouldLimitTheBrandAndTheModelLength() {
			assertThatThrownBy(() -> new RegisterVehicleCommand(CUSTOMER_ID, PLATE, "b".repeat(51), "Argo", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("A marca do veículo deve ter no máximo 50 caracteres.");
			assertThatThrownBy(() -> new RegisterVehicleCommand(CUSTOMER_ID, PLATE, "Fiat", "m".repeat(81), YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("O modelo do veículo deve ter no máximo 80 caracteres.");
		}

	}

	@Nested
	class ChangeVehicleDetails {

		@Test
		void shouldKeepTheRequestedDetails() {
			ChangeVehicleDetailsCommand command = new ChangeVehicleDetailsCommand(ID, PLATE, " VW ", " Gol ", YEAR);

			assertThat(command.vehicleId()).isEqualTo(ID);
			assertThat(command.licensePlate()).isEqualTo(PLATE);
			assertThat(command.brand()).isEqualTo("VW");
			assertThat(command.model()).isEqualTo("Gol");
			assertThat(command.modelYear()).isEqualTo(YEAR);
		}

		@Test
		void shouldApplyTheSameRulesAsTheRegistration() {
			assertThatThrownBy(() -> new ChangeVehicleDetailsCommand(null, PLATE, "Fiat", "Argo", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador do veículo é obrigatório.");
			assertThatThrownBy(() -> new ChangeVehicleDetailsCommand(ID, null, "Fiat", "Argo", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("A placa do veículo é obrigatória.");
			assertThatThrownBy(() -> new ChangeVehicleDetailsCommand(ID, PLATE, " ", "Argo", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("A marca do veículo é obrigatória.");
			assertThatThrownBy(() -> new ChangeVehicleDetailsCommand(ID, PLATE, "Fiat", "", YEAR))
				.isInstanceOf(DomainException.class)
				.hasMessage("O modelo do veículo é obrigatório.");
			assertThatThrownBy(() -> new ChangeVehicleDetailsCommand(ID, PLATE, "Fiat", "Argo", null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O ano do modelo é obrigatório.");
		}

	}

	@Nested
	class TransferVehicle {

		@Test
		void shouldKeepTheVehicleAndTheNewOwner() {
			TransferVehicleCommand command = new TransferVehicleCommand(ID, CUSTOMER_ID);

			assertThat(command.vehicleId()).isEqualTo(ID);
			assertThat(command.newCustomerId()).isEqualTo(CUSTOMER_ID);
		}

		@Test
		void shouldRequireTheVehicleAndTheNewOwner() {
			assertThatThrownBy(() -> new TransferVehicleCommand(null, CUSTOMER_ID))
				.isInstanceOf(DomainException.class)
				.hasMessage("O identificador do veículo é obrigatório.");
			assertThatThrownBy(() -> new TransferVehicleCommand(ID, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("O cliente dono do veículo é obrigatório.");
		}

	}

	@Test
	void shouldRequireTheIdToViewOrDelete() {
		assertThat(new ViewVehicleDetailsCommand(ID).vehicleId()).isEqualTo(ID);
		assertThat(new DeleteVehicleCommand(ID).vehicleId()).isEqualTo(ID);
		assertThatThrownBy(() -> new ViewVehicleDetailsCommand(null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador do veículo é obrigatório.");
		assertThatThrownBy(() -> new DeleteVehicleCommand(null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador do veículo é obrigatório.");
	}

	@Nested
	class SearchVehicles {

		@Test
		void shouldAcceptNoFilters() {
			SearchVehiclesCommand command = new SearchVehiclesCommand(null, null, Pagination.firstPage());

			assertThat(command.customerId()).isNull();
			assertThat(command.licensePlate()).isNull();
		}

		@Test
		void shouldKeepTheOwnerAndThePlate() {
			SearchVehiclesCommand command = new SearchVehiclesCommand(CUSTOMER_ID, PLATE, new Pagination(1, 5));

			assertThat(command.customerId()).isEqualTo(CUSTOMER_ID);
			assertThat(command.licensePlate()).isEqualTo(PLATE);
			assertThat(command.pagination()).isEqualTo(new Pagination(1, 5));
		}

		@Test
		void shouldRequireThePagination() {
			assertThatThrownBy(() -> new SearchVehiclesCommand(CUSTOMER_ID, PLATE, null))
				.isInstanceOf(DomainException.class)
				.hasMessage("A paginação é obrigatória.");
		}

	}

}
