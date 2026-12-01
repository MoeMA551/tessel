package com.moema.tessel.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GeoDistanceTest {

    @Test
    void samePointIsZero() {
        assertThat(GeoDistance.meters(52.5065, 13.4416, 52.5065, 13.4416)).isZero();
    }

    @Test
    void brandenburgGateToAlexanderplatzIsAboutTwoAndAHalfKilometres() {
        double meters = GeoDistance.meters(52.5163, 13.3777, 52.5219, 13.4132);
        assertThat(meters).isBetween(2_350.0, 2_550.0);
    }

    @Test
    void rejectsImpossibleCoordinates() {
        assertThat(GeoDistance.isValid(91, 0)).isFalse();
        assertThat(GeoDistance.isValid(0, 181)).isFalse();
        assertThat(GeoDistance.isValid(52.5, 13.4)).isTrue();
    }
}
