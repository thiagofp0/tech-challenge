package com.techchallenge.autorepair.core.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;

import com.techchallenge.autorepair.core.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;

class PeriodTest {

	private static final LocalDate FIRST_DAY = LocalDate.of(2026, 12, 1);
	private static final LocalDate LAST_DAY = LocalDate.of(2026, 12, 31);

	@Test
	void shouldIncludeTheWholeFirstAndLastDaysInTheShopTimeZone() {
		Period period = new Period(FIRST_DAY, LAST_DAY);

		assertThat(period.startsAt()).contains(Instant.parse("2026-12-01T03:00:00Z"));
		assertThat(period.endsBefore()).contains(Instant.parse("2027-01-01T03:00:00Z"));
	}

	@Test
	void shouldAcceptASingleDay() {
		Period period = new Period(FIRST_DAY, FIRST_DAY);

		assertThat(period.startsAt()).contains(Instant.parse("2026-12-01T03:00:00Z"));
		assertThat(period.endsBefore()).contains(Instant.parse("2026-12-02T03:00:00Z"));
	}

	@Test
	void shouldStayOpenOnTheSideWithoutADate() {
		assertThat(new Period(null, LAST_DAY).startsAt()).isEmpty();
		assertThat(new Period(null, LAST_DAY).endsBefore()).isPresent();
		assertThat(new Period(FIRST_DAY, null).startsAt()).isPresent();
		assertThat(new Period(FIRST_DAY, null).endsBefore()).isEmpty();
	}

	@Test
	void shouldCoverEveryDateWithoutAnyDate() {
		Period period = new Period(null, null);

		assertThat(period.startsAt()).isEmpty();
		assertThat(period.endsBefore()).isEmpty();
	}

	@Test
	void shouldNotStartAfterItsEnd() {
		assertThatThrownBy(() -> new Period(LAST_DAY, FIRST_DAY)).isInstanceOf(DomainException.class)
			.hasMessage("Período inválido: a data inicial não pode ser depois da data final.");
	}

}
