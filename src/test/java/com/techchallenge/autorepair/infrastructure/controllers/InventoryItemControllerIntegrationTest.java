package com.techchallenge.autorepair.infrastructure.controllers;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.enums.EmployeeRole;
import com.techchallenge.autorepair.core.domain.enums.InventoryItemType;
import com.techchallenge.autorepair.core.domain.enums.UnitOfMeasure;
import com.techchallenge.autorepair.infrastructure.plugin.config.database.PostgresTestcontainersConfig;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.ServiceOrderTestFixtures;
import com.techchallenge.autorepair.infrastructure.plugin.repositories.SqlFiles;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * CRUD de peças e insumos de ponta a ponta (issue #21): API, Application e banco real
 * (Testcontainers). O token é simulado com {@code jwt()} do spring-security-test, porque a
 * validação do JWT emitido no login entra na issue #16. Os nomes levam um prefixo único,
 * porque o banco é compartilhado entre os testes e as gravações não são desfeitas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainersConfig.class)
class InventoryItemControllerIntegrationTest {

	private static final String PATH = "/inventory-items";
	private static final String RESERVE_SQL = SqlFiles.load(InventoryItemControllerIntegrationTest.class,
			"sql/reserve_inventory_item.sql");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	private String prefix;

	@BeforeEach
	void uniquePrefix() {
		prefix = "it" + UUID.randomUUID().toString().substring(0, 8) + " ";
	}

	@Test
	void shouldRegisterAddStockViewChangeListAndDeleteAnItem() throws Exception {
		String location = perform(post(PATH), details("Óleo 5W30", InventoryItemType.SUPPLY, UnitOfMeasure.LITER, "42.5"))
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", startsWith(PATH + "/")))
			.andExpect(jsonPath("$.name").value(prefix + "Óleo 5W30"))
			.andExpect(jsonPath("$.unitPrice.amount").value(42.5))
			.andExpect(jsonPath("$.unitPrice.currency").value("BRL"))
			.andExpect(jsonPath("$.onHandQuantity").value(0))
			.andExpect(jsonPath("$.availableQuantity").value(0))
			.andReturn()
			.getResponse()
			.getHeader("Location");

		perform(post(location + "/stock-entries"), "{\"quantity\": 4.5}").andExpect(status().isOk())
			.andExpect(jsonPath("$.onHandQuantity").value(4.5))
			.andExpect(jsonPath("$.reservedQuantity").value(0))
			.andExpect(jsonPath("$.availableQuantity").value(4.5));

		mockMvc.perform(get(location).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.type").value("SUPPLY"))
			.andExpect(jsonPath("$.unitOfMeasure").value("LITER"))
			.andExpect(jsonPath("$.onHandQuantity").value(4.5));

		perform(put(location), details("Óleo sintético", InventoryItemType.SUPPLY, UnitOfMeasure.LITER, "45"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value(prefix + "Óleo sintético"))
			.andExpect(jsonPath("$.unitPrice.amount").value(45))
			.andExpect(jsonPath("$.onHandQuantity").value(4.5));

		mockMvc.perform(get(PATH).param("name", prefix).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].name").value(containsInAnyOrder(prefix + "Óleo sintético")))
			.andExpect(jsonPath("$.totalItems").value(1));

		mockMvc.perform(delete(location).with(token())).andExpect(status().isNoContent());
		mockMvc.perform(get(location).with(token())).andExpect(status().isNotFound());
	}

	@Test
	void shouldListFilteringByTypeAndNameWithPagination() throws Exception {
		register("Filtro de óleo", InventoryItemType.PART, UnitOfMeasure.UNIT);
		register("Filtro de ar", InventoryItemType.PART, UnitOfMeasure.UNIT);
		register("Fluido de freio", InventoryItemType.SUPPLY, UnitOfMeasure.LITER);

		mockMvc.perform(get(PATH).param("name", prefix + "filtro").param("size", "1").param("page", "1").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].name").value(prefix + "Filtro de óleo"))
			.andExpect(jsonPath("$.page").value(1))
			.andExpect(jsonPath("$.size").value(1))
			.andExpect(jsonPath("$.totalItems").value(2))
			.andExpect(jsonPath("$.totalPages").value(2));

		mockMvc.perform(get(PATH).param("name", prefix).param("type", "SUPPLY").with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].name").value(containsInAnyOrder(prefix + "Fluido de freio")));
	}

	@Test
	void shouldRequireAToken() throws Exception {
		mockMvc.perform(get(PATH))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content(details("Filtro", InventoryItemType.PART, UnitOfMeasure.UNIT, "10")))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void shouldListTheInvalidFieldsOfTheBody() throws Exception {
		perform(post(PATH), "{\"name\": \" \", \"unitPrice\": -1}")
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Requisição inválida"))
			.andExpect(jsonPath("$.errors[*].field")
				.value(containsInAnyOrder("name", "type", "unitOfMeasure", "unitPrice")));
	}

	@Test
	void shouldRejectAnUnknownEnumValue() throws Exception {
		perform(post(PATH), "{\"name\": \"Filtro\", \"type\": \"TOOL\", \"unitOfMeasure\": \"UNIT\", \"unitPrice\": 1}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Corpo da requisição inválido"));
	}

	@Test
	void shouldRejectInvalidListingParameters() throws Exception {
		mockMvc.perform(get(PATH).param("size", "101").with(token()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("size")));
		mockMvc.perform(get(PATH).param("type", "TOOL").with(token()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Parâmetro inválido"));
		mockMvc.perform(get(PATH + "/nao-e-um-uuid").with(token())).andExpect(status().isBadRequest());
	}

	@Test
	void shouldAnswerNotFoundForAnUnknownItem() throws Exception {
		String unknown = PATH + "/" + UUID.randomUUID();

		mockMvc.perform(get(unknown).with(token()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Peça/insumo não encontrada."))
			.andExpect(jsonPath("$.instance").value(unknown));
		perform(put(unknown), details("Filtro", InventoryItemType.PART, UnitOfMeasure.UNIT, "10"))
			.andExpect(status().isNotFound());
		perform(post(unknown + "/stock-entries"), "{\"quantity\": 1}").andExpect(status().isNotFound());
		mockMvc.perform(delete(unknown).with(token())).andExpect(status().isNotFound());
	}

	@Test
	void shouldNotRegisterTwoItemsWithTheSameNameIgnoringCase() throws Exception {
		register("Filtro de óleo", InventoryItemType.PART, UnitOfMeasure.UNIT);

		expectBusinessRuleViolation(
				perform(post(PATH), details("FILTRO DE ÓLEO", InventoryItemType.PART, UnitOfMeasure.UNIT, "10")),
				"Já existe uma peça/insumo com o nome \"" + prefix + "FILTRO DE ÓLEO\".");
	}

	@Test
	void shouldNotRenameAnItemToTheNameOfAnother() throws Exception {
		register("Filtro de óleo", InventoryItemType.PART, UnitOfMeasure.UNIT);
		String location = register("Filtro de ar", InventoryItemType.PART, UnitOfMeasure.UNIT);

		expectBusinessRuleViolation(
				perform(put(location), details("Filtro de óleo", InventoryItemType.PART, UnitOfMeasure.UNIT, "10")),
				"Já existe uma peça/insumo com o nome \"" + prefix + "Filtro de óleo\".");
	}

	@Test
	void shouldNotChangeTheUnitOfMeasureOfAnItemWithStock() throws Exception {
		String location = register("Óleo 5W30", InventoryItemType.SUPPLY, UnitOfMeasure.LITER);
		perform(post(location + "/stock-entries"), "{\"quantity\": 2}").andExpect(status().isOk());

		expectBusinessRuleViolation(
				perform(put(location), details("Óleo 5W30", InventoryItemType.SUPPLY, UnitOfMeasure.KILOGRAM, "10")),
				"A unidade de medida só pode ser alterada quando o item não tem quantidade em mãos nem reservada.");
	}

	@Test
	void shouldNotAddFractionalStockToAnItemControlledByUnit() throws Exception {
		String location = register("Filtro de óleo", InventoryItemType.PART, UnitOfMeasure.UNIT);

		expectBusinessRuleViolation(perform(post(location + "/stock-entries"), "{\"quantity\": 1.5}"),
				"Itens controlados por unidade só aceitam quantidades inteiras.");
	}

	@Test
	void shouldRejectAStockEntryThatIsNotPositive() throws Exception {
		String location = register("Filtro de óleo", InventoryItemType.PART, UnitOfMeasure.UNIT);

		perform(post(location + "/stock-entries"), "{\"quantity\": 0}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("quantity")));
	}

	@Test
	void shouldNotDeleteAnItemWithReservations() throws Exception {
		String location = register("Pastilha de freio", InventoryItemType.PART, UnitOfMeasure.UNIT);
		perform(post(location + "/stock-entries"), "{\"quantity\": 4}").andExpect(status().isOk());
		jdbcClient.sql(RESERVE_SQL).param("id", idOf(location)).param("reservedQuantity", BigDecimal.ONE).update();

		expectBusinessRuleViolation(mockMvc.perform(delete(location).with(token())),
				"A peça/insumo não pode ser excluída porque tem quantidade reservada para OS.");
		mockMvc.perform(get(location).with(token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.reservedQuantity").value(1))
			.andExpect(jsonPath("$.availableQuantity").value(3));
	}

	@Test
	void shouldNotDeleteAnItemThatIsInAServiceOrder() throws Exception {
		String location = register("Palheta", InventoryItemType.PART, UnitOfMeasure.UNIT);
		ServiceOrderTestFixtures.insertServiceOrderWithInventoryItem(jdbcClient, idOf(location));

		expectBusinessRuleViolation(mockMvc.perform(delete(location).with(token())),
				"A peça/insumo não pode ser excluída porque aparece em uma ou mais OS.");
	}

	private String register(String name, InventoryItemType type, UnitOfMeasure unit) throws Exception {
		return perform(post(PATH), details(name, type, unit, "10")).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getHeader("Location");
	}

	private ResultActions perform(MockHttpServletRequestBuilder request, String body) throws Exception {
		return mockMvc.perform(request.with(token()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static void expectBusinessRuleViolation(ResultActions result, String detail) throws Exception {
		result.andExpect(status().isUnprocessableContent())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.title").value("Regra de negócio violada"))
			.andExpect(jsonPath("$.detail").value(detail));
	}

	private String details(String name, InventoryItemType type, UnitOfMeasure unit, String unitPrice) {
		return """
				{"name": "%s", "description": "Item de teste", "type": "%s", "unitOfMeasure": "%s", "unitPrice": %s}
				""".formatted(prefix + name, type.name(), unit.name(), unitPrice);
	}

	private static UUID idOf(String location) {
		return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
	}

	/** Token de um administrador, simulado (a validação do JWT real entra na issue #16). */
	private static RequestPostProcessor token() {
		return jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
			.claim("role", EmployeeRole.ADMINISTRATOR.name()));
	}

}
