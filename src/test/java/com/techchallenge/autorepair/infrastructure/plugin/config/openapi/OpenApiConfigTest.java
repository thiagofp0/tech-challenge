package com.techchallenge.autorepair.infrastructure.plugin.config.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import com.techchallenge.autorepair.core.application.AuthApplication;
import com.techchallenge.autorepair.core.application.CustomerApplication;
import com.techchallenge.autorepair.core.application.DiagnosisApplication;
import com.techchallenge.autorepair.core.application.ExecutionApplication;
import com.techchallenge.autorepair.core.application.InventoryItemApplication;
import com.techchallenge.autorepair.core.application.QuoteApplication;
import com.techchallenge.autorepair.core.application.RepairJobApplication;
import com.techchallenge.autorepair.core.application.ServiceOrderApplication;
import com.techchallenge.autorepair.core.application.VehicleApplication;
import com.techchallenge.autorepair.infrastructure.plugin.config.security.ApiSecurityConfig;
import com.techchallenge.autorepair.infrastructure.plugin.config.security.JwtConfig;
import com.techchallenge.autorepair.infrastructure.plugin.config.security.TokenEndpointSecurityConfig;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest
@Import({ OpenApiConfig.class, OpenApiSecurityConfig.class, ApiSecurityConfig.class, JwtConfig.class,
		TokenEndpointSecurityConfig.class })
@ImportAutoConfiguration({ SpringDocConfiguration.class, SpringDocConfigProperties.class,
		SpringDocWebMvcConfiguration.class, SwaggerConfig.class, SwaggerUiConfigProperties.class,
		SwaggerUiOAuthProperties.class })
@TestPropertySource(properties = { "app.openapi.title=Autorepair API", "app.openapi.version=1.2.3" })
class OpenApiConfigTest {

	@Autowired
	private MockMvc mockMvc;

	/** O {@code @WebMvcTest} carrega todos os controllers; as Applications de que dependem são mocks. */
	@MockitoBean
	private AuthApplication authApplication;

	@MockitoBean
	private CustomerApplication customerApplication;

	@MockitoBean
	private DiagnosisApplication diagnosisApplication;

	@MockitoBean
	private ExecutionApplication executionApplication;

	@MockitoBean
	private InventoryItemApplication inventoryItemApplication;

	@MockitoBean
	private QuoteApplication quoteApplication;

	@MockitoBean
	private RepairJobApplication repairJobApplication;

	@MockitoBean
	private ServiceOrderApplication serviceOrderApplication;

	@MockitoBean
	private VehicleApplication vehicleApplication;

	@Test
	void apiDocsArePublicAndDescribeTheBearerJwtScheme() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.info.title").value("Autorepair API"))
			.andExpect(jsonPath("$.info.version").value("1.2.3"))
			.andExpect(jsonPath("$.components.securitySchemes['bearer-jwt'].type").value("http"))
			.andExpect(jsonPath("$.components.securitySchemes['bearer-jwt'].scheme").value("bearer"))
			.andExpect(jsonPath("$.components.securitySchemes['bearer-jwt'].bearerFormat").value("JWT"))
			.andExpect(jsonPath("$.security[0]['bearer-jwt']").isArray());
	}

	@Test
	void loginOperationIsDocumentedWithoutBearerRequirement() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/auth/token'].post.tags[0]").value("Autenticação"))
			.andExpect(jsonPath("$.paths['/auth/token'].post.security").isEmpty())
			.andExpect(jsonPath("$.paths['/auth/token'].post.responses['401']").exists());
	}

	@Test
	void inventoryItemOperationsAreDocumentedWithTheBearerRequirement() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/inventory-items'].post.tags[0]").value("Peças e insumos"))
			.andExpect(jsonPath("$.paths['/inventory-items'].post.responses['201']").exists())
			.andExpect(jsonPath("$.paths['/inventory-items'].get.responses['200']").exists())
			.andExpect(jsonPath("$.paths['/inventory-items/{id}'].put.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/inventory-items/{id}'].delete.responses['204']").exists())
			.andExpect(jsonPath("$.paths['/inventory-items/{id}/stock-entries'].post.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/inventory-items'].post.security").doesNotExist());
	}

	@Test
	void repairJobOperationsAreDocumentedWithTheBearerRequirement() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/repair-jobs'].post.tags[0]").value("Catálogo de serviços"))
			.andExpect(jsonPath("$.paths['/repair-jobs'].post.responses['201']").exists())
			.andExpect(jsonPath("$.paths['/repair-jobs'].get.responses['200']").exists())
			.andExpect(jsonPath("$.paths['/repair-jobs/{id}'].get.responses['404']").exists())
			.andExpect(jsonPath("$.paths['/repair-jobs/{id}'].put.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/repair-jobs/{id}'].delete.responses['204']").exists())
			.andExpect(jsonPath("$.paths['/repair-jobs/{id}/activation'].post.responses['200']").exists())
			.andExpect(jsonPath("$.paths['/repair-jobs'].post.security").doesNotExist());
	}

	@Test
	void customerOperationsAreDocumentedWithTheBearerRequirement() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/customers'].post.tags[0]").value("Clientes"))
			.andExpect(jsonPath("$.paths['/customers'].post.responses['201']").exists())
			.andExpect(jsonPath("$.paths['/customers'].post.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/customers'].get.responses['200']").exists())
			.andExpect(jsonPath("$.paths['/customers/{id}'].get.responses['404']").exists())
			.andExpect(jsonPath("$.paths['/customers/{id}'].put.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/customers/{id}'].delete.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/customers'].post.security").doesNotExist());
	}

	@Test
	void vehicleOperationsAreDocumentedWithTheBearerRequirement() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/vehicles'].post.tags[0]").value("Veículos"))
			.andExpect(jsonPath("$.paths['/vehicles'].post.responses['201']").exists())
			.andExpect(jsonPath("$.paths['/vehicles'].post.responses['404']").exists())
			.andExpect(jsonPath("$.paths['/vehicles'].post.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/vehicles'].get.responses['200']").exists())
			.andExpect(jsonPath("$.paths['/vehicles/{id}'].get.responses['404']").exists())
			.andExpect(jsonPath("$.paths['/vehicles/{id}'].put.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/vehicles/{id}/transfer'].post.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/vehicles/{id}'].delete.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/vehicles'].post.security").doesNotExist());
	}

	@Test
	void serviceOrderOperationsAreDocumentedWithTheBearerRequirement() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/service-orders'].post.tags[0]").value("Ordens de serviço"))
			.andExpect(jsonPath("$.paths['/service-orders'].post.responses['201']").exists())
			.andExpect(jsonPath("$.paths['/service-orders'].post.responses['401']").exists())
			.andExpect(jsonPath("$.paths['/service-orders'].post.responses['404']").exists())
			.andExpect(jsonPath("$.paths['/service-orders'].post.responses['409']").exists())
			.andExpect(jsonPath("$.paths['/service-orders'].post.responses['422']").exists())
			.andExpect(jsonPath("$.paths['/service-orders'].post.security").doesNotExist());
	}

	/** ADR-0023: os schemas da API têm o nome das classes, com o sufixo da camada. */
	@Test
	void apiSchemasAreNamedAfterTheRequestAndResponseModels() throws Exception {
		String body = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
		Map<String, Object> schemas = JsonPath.read(body, "$.components.schemas");

		assertThat(schemas.keySet()).contains("CustomerDetailsRequestModel", "CustomerResponseModel",
				"MoneyResponseModel", "PageResponseModelCustomerResponseModel", "ServiceOrderResponseModel");
		assertThat(schemas.keySet()).filteredOn(name -> !name.equals("ProblemDetail"))
			.allMatch(name -> name.endsWith("RequestModel") || name.endsWith("ResponseModel"));
	}

	@Test
	void swaggerUiIsPublic() throws Exception {
		mockMvc.perform(get("/swagger-ui.html"))
			.andExpect(status().is3xxRedirection())
			.andExpect(header().string("Location", containsString("/swagger-ui/index.html")));

		mockMvc.perform(get("/swagger-ui/index.html"))
			.andExpect(status().isOk());
	}

	@Test
	void pathsOutsideTheDocsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/api/customers"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.title").value("Não autenticado"));
	}

}
