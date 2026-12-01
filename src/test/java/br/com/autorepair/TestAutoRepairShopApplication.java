package br.com.autorepair;

import org.springframework.boot.SpringApplication;

public class TestAutoRepairShopApplication {

	public static void main(String[] args) {
		SpringApplication.from(AutoRepairShopApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
