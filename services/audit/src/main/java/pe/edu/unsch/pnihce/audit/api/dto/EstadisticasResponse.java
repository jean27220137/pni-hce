package pe.edu.unsch.pnihce.audit.api.dto;

public record EstadisticasResponse(
        long totalAccesos,
        long accesosHoy,
        long accesosExitosos,
        long accesosFallidos,
        double tasaExito
) {}
