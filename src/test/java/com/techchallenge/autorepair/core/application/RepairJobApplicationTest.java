package com.techchallenge.autorepair.core.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.techchallenge.autorepair.core.domain.base.query.pagination.Page;
import com.techchallenge.autorepair.core.domain.base.query.pagination.Pagination;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ActivateRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ChangeRepairJobDetailsCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.DeleteRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.RegisterRepairJobCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.SearchRepairJobsCommand;
import com.techchallenge.autorepair.core.domain.commands.repairjob.ViewRepairJobDetailsCommand;
import com.techchallenge.autorepair.core.domain.entities.RepairJob;
import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import com.techchallenge.autorepair.core.domain.exceptions.NotFoundException;
import com.techchallenge.autorepair.core.domain.valueobjects.Money;
import com.techchallenge.autorepair.core.services.RepairJobService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RepairJobApplicationTest {

	private static final UUID ID = UUID.randomUUID();
	private static final Money PRICE = Money.of(new BigDecimal("150"));
	private static final Money NEW_PRICE = Money.of(new BigDecimal("180.50"));

	@Mock
	private RepairJobService repairJobService;

	@InjectMocks
	private RepairJobApplication application;

	private static RepairJob oilChange(boolean active) {
		return new RepairJob(ID, "Troca de óleo", "Inclui a mão de obra", PRICE, active, 2L);
	}

	private void givenSavedAsIs() {
		when(repairJobService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
	}

	private RepairJob savedRepairJob() {
		ArgumentCaptor<RepairJob> captor = ArgumentCaptor.forClass(RepairJob.class);
		verify(repairJobService).save(captor.capture());
		return captor.getValue();
	}

	@Nested
	class RegisterRepairJob {

		@Test
		void shouldRegisterTheRepairJobAsActive() {
			when(repairJobService.findRepairJobIdByName("Troca de óleo")).thenReturn(Optional.empty());
			givenSavedAsIs();

			RepairJob repairJob = application
				.registerRepairJob(new RegisterRepairJobCommand("Troca de óleo", "Inclui a mão de obra", PRICE));

			assertThat(repairJob.getName()).isEqualTo("Troca de óleo");
			assertThat(repairJob.getDescription()).isEqualTo("Inclui a mão de obra");
			assertThat(repairJob.getPrice()).isEqualTo(PRICE);
			assertThat(repairJob.isActive()).isTrue();
			assertThat(repairJob.getVersion()).isNull();
		}

		@Test
		void shouldNotRegisterWhenTheNameIsTaken() {
			when(repairJobService.findRepairJobIdByName("Troca de óleo")).thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(
					() -> application.registerRepairJob(new RegisterRepairJobCommand("Troca de óleo", null, PRICE)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe um serviço com o nome \"Troca de óleo\".");
			verify(repairJobService, never()).save(any());
		}

	}

	@Nested
	class ViewRepairJobDetails {

		@Test
		void shouldReturnTheRepairJob() {
			RepairJob repairJob = oilChange(true);
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(repairJob));

			assertThat(application.viewRepairJobDetails(new ViewRepairJobDetailsCommand(ID))).isSameAs(repairJob);
		}

		@Test
		void shouldNotFindAnUnknownRepairJob() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.viewRepairJobDetails(new ViewRepairJobDetailsCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Serviço não encontrado.");
		}

	}

	@Nested
	class SearchRepairJobs {

		@Test
		void shouldSearchWithTheFiltersOfTheCommand() {
			Pagination pagination = new Pagination(1, 10);
			Page<RepairJob> page = new Page<>(List.of(oilChange(false)), pagination, 11);
			when(repairJobService.search("óleo", false, pagination)).thenReturn(page);

			assertThat(application.searchRepairJobs(new SearchRepairJobsCommand(" óleo ", false, pagination)))
				.isSameAs(page);
		}

	}

	@Nested
	class ChangeRepairJobDetails {

		@Test
		void shouldChangeTheDetailsKeepingTheSituationAndVersion() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(oilChange(false)));
			when(repairJobService.findRepairJobIdByName("Troca de óleo sintético")).thenReturn(Optional.empty());
			givenSavedAsIs();

			RepairJob changed = application.changeRepairJobDetails(
					new ChangeRepairJobDetailsCommand(ID, "Troca de óleo sintético", null, NEW_PRICE));

			assertThat(changed.getId()).isEqualTo(ID);
			assertThat(changed.getName()).isEqualTo("Troca de óleo sintético");
			assertThat(changed.getDescription()).isNull();
			assertThat(changed.getPrice()).isEqualTo(NEW_PRICE);
			assertThat(changed.isActive()).isFalse();
			assertThat(changed.getVersion()).isEqualTo(2L);
		}

		@Test
		void shouldKeepItsOwnName() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(oilChange(true)));
			when(repairJobService.findRepairJobIdByName("TROCA DE ÓLEO")).thenReturn(Optional.of(ID));
			givenSavedAsIs();

			assertThat(application
				.changeRepairJobDetails(new ChangeRepairJobDetailsCommand(ID, "TROCA DE ÓLEO", null, PRICE))
				.getName()).isEqualTo("TROCA DE ÓLEO");
		}

		@Test
		void shouldNotTakeTheNameOfAnotherRepairJob() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(oilChange(true)));
			when(repairJobService.findRepairJobIdByName("Alinhamento")).thenReturn(Optional.of(UUID.randomUUID()));

			assertThatThrownBy(() -> application
				.changeRepairJobDetails(new ChangeRepairJobDetailsCommand(ID, "Alinhamento", null, PRICE)))
				.isInstanceOf(DomainException.class)
				.hasMessage("Já existe um serviço com o nome \"Alinhamento\".");
			verify(repairJobService, never()).save(any());
		}

		@Test
		void shouldNotChangeAnUnknownRepairJob() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application
				.changeRepairJobDetails(new ChangeRepairJobDetailsCommand(ID, "Alinhamento", null, PRICE)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Serviço não encontrado.");
		}

	}

	@Nested
	class DeleteRepairJob {

		@Test
		void shouldDeleteARepairJobNeverUsedInAServiceOrder() {
			RepairJob repairJob = oilChange(true);
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(repairJob));
			when(repairJobService.isUsedInAnyServiceOrder(ID)).thenReturn(false);

			application.deleteRepairJob(new DeleteRepairJobCommand(ID));

			verify(repairJobService).delete(repairJob);
			verify(repairJobService, never()).save(any());
		}

		@Test
		void shouldDeactivateInsteadOfDeletingARepairJobUsedInAServiceOrder() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(oilChange(true)));
			when(repairJobService.isUsedInAnyServiceOrder(ID)).thenReturn(true);

			application.deleteRepairJob(new DeleteRepairJobCommand(ID));

			RepairJob saved = savedRepairJob();
			assertThat(saved.isActive()).isFalse();
			assertThat(saved.getName()).isEqualTo("Troca de óleo");
			assertThat(saved.getPrice()).isEqualTo(PRICE);
			assertThat(saved.getVersion()).isEqualTo(2L);
			verify(repairJobService, never()).delete(any());
		}

		@Test
		void shouldChangeNothingWhenTheUsedRepairJobIsAlreadyInactive() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(oilChange(false)));
			when(repairJobService.isUsedInAnyServiceOrder(ID)).thenReturn(true);

			application.deleteRepairJob(new DeleteRepairJobCommand(ID));

			verify(repairJobService, never()).save(any());
			verify(repairJobService, never()).delete(any());
		}

		@Test
		void shouldNotDeleteAnUnknownRepairJob() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.deleteRepairJob(new DeleteRepairJobCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Serviço não encontrado.");
			verify(repairJobService, never()).delete(any());
		}

	}

	@Nested
	class ActivateRepairJob {

		@Test
		void shouldActivateAnInactiveRepairJob() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(oilChange(false)));
			givenSavedAsIs();

			RepairJob activated = application.activateRepairJob(new ActivateRepairJobCommand(ID));

			assertThat(activated.isActive()).isTrue();
			assertThat(activated.getName()).isEqualTo("Troca de óleo");
			assertThat(activated.getVersion()).isEqualTo(2L);
		}

		@Test
		void shouldChangeNothingWhenTheRepairJobIsAlreadyActive() {
			RepairJob repairJob = oilChange(true);
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.of(repairJob));

			assertThat(application.activateRepairJob(new ActivateRepairJobCommand(ID))).isSameAs(repairJob);
			verify(repairJobService, never()).save(any());
		}

		@Test
		void shouldNotActivateAnUnknownRepairJob() {
			when(repairJobService.findRepairJob(ID)).thenReturn(Optional.empty());

			assertThatThrownBy(() -> application.activateRepairJob(new ActivateRepairJobCommand(ID)))
				.isInstanceOf(NotFoundException.class)
				.hasMessage("Serviço não encontrado.");
		}

	}

}
