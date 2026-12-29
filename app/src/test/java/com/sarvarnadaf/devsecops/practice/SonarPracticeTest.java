package com.sarvarnadaf.devsecops.practice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SonarPracticeTest {

    @Test
    void priceWithTaxAddsTaxAndShipping() {
        assertThat(new SonarPractice().priceWithTax(100, 2)).isEqualTo(270);
    }
}
