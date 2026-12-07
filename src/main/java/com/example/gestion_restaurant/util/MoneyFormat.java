package com.example.gestion_restaurant.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** Formats restaurant prices in ariary while keeping the MGA currency code visible. */
public final class MoneyFormat {
    private static final Locale MADAGASCAR = Locale.forLanguageTag("fr-MG");

    private MoneyFormat() { }

    public static String format(BigDecimal amount) {
        NumberFormat numbers = NumberFormat.getNumberInstance(MADAGASCAR);
        numbers.setMinimumFractionDigits(0);
        numbers.setMaximumFractionDigits(2);
        return "MGA " + numbers.format(amount == null ? BigDecimal.ZERO : amount);
    }
}
