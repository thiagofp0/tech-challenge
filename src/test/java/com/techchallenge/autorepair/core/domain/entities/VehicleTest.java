package com.techchallenge.autorepair.core.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.LicensePlate;
import com.techchallenge.autorepair.core.domain.valueobjects.ModelYear;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class VehicleTest {

	private static final UUID ID = UUID.randomUUID();
	private static final UUID CUSTOMER_ID = UUID.randomUUID();
	private static final LicensePlate PLATE = LicensePlate.of("ABC1D23");
	private static final ModelYear YEAR = ModelYear.of(2022);

	@Test
	void shouldRegisterWithANewIdAndNoVersion() {
		Vehicle vehicle = Vehicle.register(CUSTOMER_ID, PLATE, " Fiat ", " Argo ", YEAR);

		assertThat(vehicle.getId()).isNotNull();
		assertThat(vehicle.getCustomerId()).isEqualTo(CUSTOMER_ID);
		assertThat(vehicle.getLicensePlate()).isEqualTo(PLATE);
		assertThat(vehicle.getBrand()).isEqualTo("Fiat");
		assertThat(vehicle.getModel()).isEqualTo("Argo");
		assertThat(vehicle.getModelYear()).isEqualTo(YEAR);
		assertThat(vehicle.getVersion()).isNull();
		assertThat(Vehicle.register(CUSTOMER_ID, PLATE, "Fiat", "Argo", YEAR).getId()).isNotEqualTo(vehicle.getId());
	}

	@Test
	void shouldKeepTheStoredVersion() {
		assertThat(new Vehicle(ID, CUSTOMER_ID, PLATE, "Fiat", "Argo", YEAR, 4L).getVersion()).isEqualTo(4L);
	}

	@Test
	void shouldBeEqualById() {
		Vehicle vehicle = new Vehicle(ID, CUSTOMER_ID, PLATE, "Fiat", "Argo", YEAR, 1L);

		assertThat(new Vehicle(ID, UUID.randomUUID(), LicensePlate.of("XYZ9876"), "VW", "Gol", YEAR, 2L))
			.isEqualTo(vehicle)
			.hasSameHashCodeAs(vehicle);
		assertThat(Vehicle.register(CUSTOMER_ID, PLATE, "Fiat", "Argo", YEAR)).isNotEqualTo(vehicle);
	}

	@Test
	void shouldRequireTheIdTheOwnerThePlateAndTheYear() {
		assertThatThrownBy(() -> new Vehicle(null, CUSTOMER_ID, PLATE, "Fiat", "Argo", YEAR, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O identificador do veículo é obrigatório.");
		assertThatThrownBy(() -> new Vehicle(ID, null, PLATE, "Fiat", "Argo", YEAR, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O cliente dono do veículo é obrigatório.");
		assertThatThrownBy(() -> new Vehicle(ID, CUSTOMER_ID, null, "Fiat", "Argo", YEAR, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A placa do veículo é obrigatória.");
		assertThatThrownBy(() -> new Vehicle(ID, CUSTOMER_ID, PLATE, "Fiat", "Argo", null, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O ano do modelo é obrigatório.");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "  ")
	void shouldRequireTheBrandAndTheModel(String text) {
		assertThatThrownBy(() -> new Vehicle(ID, CUSTOMER_ID, PLATE, text, "Argo", YEAR, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A marca do veículo é obrigatória.");
		assertThatThrownBy(() -> new Vehicle(ID, CUSTOMER_ID, PLATE, "Fiat", text, YEAR, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O modelo do veículo é obrigatório.");
	}

	@Test
	void shouldLimitTheBrandAndTheModelLength() {
		Vehicle longest = new Vehicle(ID, CUSTOMER_ID, PLATE, "b".repeat(50), "m".repeat(80), YEAR, null);
		assertThat(longest.getBrand()).hasSize(50);
		assertThat(longest.getModel()).hasSize(80);

		assertThatThrownBy(() -> new Vehicle(ID, CUSTOMER_ID, PLATE, "b".repeat(51), "Argo", YEAR, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("A marca do veículo deve ter no máximo 50 caracteres.");
		assertThatThrownBy(() -> new Vehicle(ID, CUSTOMER_ID, PLATE, "Fiat", "m".repeat(81), YEAR, null))
			.isInstanceOf(DomainException.class)
			.hasMessage("O modelo do veículo deve ter no máximo 80 caracteres.");
	}

}
