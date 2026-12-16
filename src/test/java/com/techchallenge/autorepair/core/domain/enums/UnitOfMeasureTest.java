package com.techchallenge.autorepair.core.domain.enums;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import com.techchallenge.autorepair.core.domain.valueobjects.Quantity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class UnitOfMeasureTest {

	private static final Quantity FRACTION = Quantity.of(new BigDecimal("1.5"));

	@Test
	void unitShouldAcceptOnlyWholeQuantities() {
		assertThat(UnitOfMeasure.UNIT.accepts(Quantity.of(3))).isTrue();
		assertThat(UnitOfMeasure.UNIT.accepts(FRACTION)).isFalse();
	}

	@ParameterizedTest
	@EnumSource(value = UnitOfMeasure.class, names = "UNIT", mode = EnumSource.Mode.EXCLUDE)
	void otherUnitsShouldAcceptFractions(UnitOfMeasure unit) {
		assertThat(unit.accepts(FRACTION)).isTrue();
		assertThat(unit.accepts(Quantity.of(2))).isTrue();
	}

}
