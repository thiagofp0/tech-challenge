package com.techchallenge.autorepair.infrastructure.plugin.config.core;

import java.time.Clock;

import com.techchallenge.autorepair.core.application.AuthApplication;
import com.techchallenge.autorepair.core.application.CustomerApplication;
import com.techchallenge.autorepair.core.application.InventoryItemApplication;
import com.techchallenge.autorepair.core.application.RepairJobApplication;
import com.techchallenge.autorepair.core.application.ServiceOrderApplication;
import com.techchallenge.autorepair.core.application.VehicleApplication;
import com.techchallenge.autorepair.core.services.AuthService;
import com.techchallenge.autorepair.core.services.CustomerService;
import com.techchallenge.autorepair.core.services.InventoryItemService;
import com.techchallenge.autorepair.core.services.CustomerNotificationService;
import com.techchallenge.autorepair.core.services.RepairJobService;
import com.techchallenge.autorepair.core.services.ServiceOrderService;
import com.techchallenge.autorepair.core.services.TransactionService;
import com.techchallenge.autorepair.core.services.VehicleService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registra como beans as Applications do core. O core não depende do Spring
 * (ADR-0002), por isso elas não têm anotações e são criadas aqui, com as
 * implementações dos Services (as classes {@code *ServiceImpl} da infraestrutura).
 */
@Configuration
public class CoreConfig {

	@Bean
	AuthApplication authApplication(AuthService authService) {
		return new AuthApplication(authService);
	}

	@Bean
	CustomerApplication customerApplication(CustomerService customerService) {
		return new CustomerApplication(customerService);
	}

	@Bean
	InventoryItemApplication inventoryItemApplication(InventoryItemService inventoryItemService) {
		return new InventoryItemApplication(inventoryItemService);
	}

	@Bean
	RepairJobApplication repairJobApplication(RepairJobService repairJobService) {
		return new RepairJobApplication(repairJobService);
	}

	/** A data de abertura e dos demais marcos da OS vem do relógio do sistema, em UTC. */
	@Bean
	ServiceOrderApplication serviceOrderApplication(ServiceOrderService serviceOrderService,
			CustomerService customerService, VehicleService vehicleService, RepairJobService repairJobService,
			InventoryItemService inventoryItemService, TransactionService transactionService,
			CustomerNotificationService customerNotificationService) {
		return new ServiceOrderApplication(serviceOrderService, customerService, vehicleService, repairJobService,
				inventoryItemService, transactionService, customerNotificationService, Clock.systemUTC());
	}

	@Bean
	VehicleApplication vehicleApplication(VehicleService vehicleService, CustomerService customerService) {
		return new VehicleApplication(vehicleService, customerService);
	}

}
