package com.techchallenge.autorepair.infrastructure.mappers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ChangeRepairJobDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.RegisterRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.SearchRepairJobsCommand;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.infrastructure.dto.api.requestmodel.RepairJobDetailsRequestModel;
import com.techchallenge.autorepair.infrastructure.dto.api.responsemodel.RepairJobResponseModel;
import com.techchallenge.autorepair.infrastructure.dto.database.RepairJobDbModel;
import org.junit.jupiter.api.Test;

class RepairJobMapperTest {

	private static final UUID ID = UUID.randomUUID();
	private static final RepairJobDetailsRequestModel DETAILS = new RepairJobDetailsRequestModel(" Troca de óleo ",
			"Inclui a mão de obra", new BigDecimal("150.5"));

	@Test
	void shouldMapTheDetailsToTheRegisterAndChangeCommands() {
		RegisterRepairJobCommand register = RepairJobMapper.toRegisterCommand(DETAILS);
		ChangeRepairJobDetailsCommand change = RepairJobMapper.toChangeDetailsCommand(ID, DETAILS);

		assertThat(register.name()).isEqualTo("Troca de óleo");
		assertThat(register.description()).isEqualTo("Inclui a mão de obra");
		assertThat(register.price()).isEqualTo(Money.of(new BigDecimal("150.5")));
		assertThat(change.repairJobId()).isEqualTo(ID);
		assertThat(change.name()).isEqualTo("Troca de óleo");
		assertThat(change.price()).isEqualTo(Money.of(new BigDecimal("150.5")));
	}

	@Test
	void shouldMapTheOtherCommands() {
		assertThat(RepairJobMapper.toViewDetailsCommand(ID).repairJobId()).isEqualTo(ID);
		assertThat(RepairJobMapper.toDeleteCommand(ID).repairJobId()).isEqualTo(ID);
		assertThat(RepairJobMapper.toActivateCommand(ID).repairJobId()).isEqualTo(ID);
		SearchRepairJobsCommand search = RepairJobMapper.toSearchCommand("óleo", false, 2, 10);
		assertThat(search.nameContains()).isEqualTo("óleo");
		assertThat(search.active()).isFalse();
		assertThat(search.pagination()).isEqualTo(new Pagination(2, 10));
	}

	@Test
	void shouldLetTheCommandRejectInvalidValues() {
		assertThatThrownBy(() -> RepairJobMapper
			.toRegisterCommand(new RepairJobDetailsRequestModel(" ", null, BigDecimal.ONE)))
			.isInstanceOf(DomainException.class);
	}

	@Test
	void shouldMapTheRepairJobToTheResponse() {
		RepairJobResponseModel response = RepairJobMapper
			.toResponse(new RepairJob(ID, "Troca de óleo", null, Money.of(new BigDecimal("150.5")), false, 3L));

		assertThat(response.id()).isEqualTo(ID);
		assertThat(response.name()).isEqualTo("Troca de óleo");
		assertThat(response.description()).isNull();
		assertThat(response.price().amount()).isEqualByComparingTo("150.5");
		assertThat(response.price().currency()).isEqualTo("BRL");
		assertThat(response.active()).isFalse();
	}

	@Test
	void shouldMapTheRowToTheDomain() {
		RepairJob repairJob = RepairJobMapper
			.toDomain(new RepairJobDbModel(ID, "Alinhamento", "Dois eixos", new BigDecimal("80.000"), true, 2));

		assertThat(repairJob.getId()).isEqualTo(ID);
		assertThat(repairJob.getDescription()).isEqualTo("Dois eixos");
		assertThat(repairJob.getPrice()).isEqualTo(Money.of(new BigDecimal("80")));
		assertThat(repairJob.isActive()).isTrue();
		assertThat(repairJob.getVersion()).isEqualTo(2L);
	}

}
