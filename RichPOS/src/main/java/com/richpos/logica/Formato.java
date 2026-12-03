package com.richpos.logica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formato colombiano para los mensajes: $13.400 y 8,7 %. */
public final class Formato {

    private static final DecimalFormatSymbols CO = new DecimalFormatSymbols(Locale.forLanguageTag("es-CO"));

    static {
        CO.setGroupingSeparator('.');
        CO.setDecimalSeparator(',');
    }

    private Formato() {
    }

    public static String pesos(BigDecimal v) {
        if (v == null) {
            return "";
        }
        String t = "$" + new DecimalFormat("#,##0", CO).format(v.setScale(0, RoundingMode.HALF_UP).abs());
        return v.setScale(0, RoundingMode.HALF_UP).signum() < 0 ? "−" + t : t;
    }

    public static String pct(BigDecimal v) {
        return v == null ? "" : new DecimalFormat("0.0", CO).format(v) + " %";
    }
}
