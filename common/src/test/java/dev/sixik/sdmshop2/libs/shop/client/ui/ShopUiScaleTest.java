package dev.sixik.sdmshop2.libs.shop.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Нормализация пользовательского масштаба магазина: диапазон, шаг и некорректные значения.
 */
class ShopUiScaleTest {

    @Test
    void clampsToRange() {
        assertEquals(ShopUiScale.MIN, ShopUiScale.normalize(0.1f), 1e-6);
        assertEquals(ShopUiScale.MAX, ShopUiScale.normalize(10.0f), 1e-6);
    }

    @Test
    void roundsToStep() {
        assertEquals(0.8f, ShopUiScale.normalize(0.81f), 1e-6);
        assertEquals(0.85f, ShopUiScale.normalize(0.83f), 1e-6);
    }

    @Test
    void invalidValueFallsBackToDefault() {
        assertEquals(ShopUiScale.DEFAULT, ShopUiScale.normalize(Float.NaN), 1e-6);
        assertEquals(ShopUiScale.DEFAULT, ShopUiScale.normalize(Float.POSITIVE_INFINITY), 1e-6);
    }

    @Test
    void percentLabel() {
        assertEquals("100%", ShopUiScale.percent(1.0f));
        assertEquals("65%", ShopUiScale.percent(0.65f));
        assertEquals("50%", ShopUiScale.percent(0.2f));
    }
}
