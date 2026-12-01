package br.com.autorepair.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI autoRepairShopOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Auto Repair Shop API")
                .description("Service order, customer, vehicle and inventory management for an auto repair shop.")
                .version("v1"));
    }
}
