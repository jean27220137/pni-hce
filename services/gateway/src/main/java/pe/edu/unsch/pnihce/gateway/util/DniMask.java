package pe.edu.unsch.pnihce.gateway.util;

public final class DniMask {

    private DniMask() {}

    /** GW-RF-06: formato `X***YYY` — 1 dígito inicial + *** + 3 últimos. */
    public static String mask(String dni) {
        if (dni == null || dni.length() < 4) return "****";
        return dni.charAt(0) + "***" + dni.substring(dni.length() - 3);
    }
}
