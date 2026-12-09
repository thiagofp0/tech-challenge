package com.techchallenge.autorepair.infrastructure.plugin.config.openapi;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.techchallenge.autorepair.infrastructure.plugin.config.security.ApiSecurityConfig;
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
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest
@Import({ OpenApiConfig.class, OpenApiSecurityConfig.class, ApiSecurityConfig.class })
@ImportAutoConfiguration({ SpringDocConfiguration.class, SpringDocConfigProperties.class,
		SpringDocWebMvcConfiguration.class, SwaggerConfig.class, SwaggerUiConfigProperties.class,
		SwaggerUiOAuthProperties.class })
@TestPropertySource(properties = { "app.openapi.title=Autorepair API", "app.openapi.version=1.2.3" })
class OpenApiConfigTest {

	@Autowired
	private MockMvc mockMvc;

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
