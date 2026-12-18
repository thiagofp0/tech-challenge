package com.techchallenge.autorepair.infrastructure.dto.database;

import java.util.UUID;

/** Linha da tabela {@code vehicle}, que guarda o {@code Vehicle} do domínio. */
public record VehicleDbModel(UUID id, UUID customerId, String licensePlate, String brand, String model,
		int modelYear, long version) {
}
