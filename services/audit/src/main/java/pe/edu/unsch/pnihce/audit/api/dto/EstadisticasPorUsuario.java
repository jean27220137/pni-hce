package pe.edu.unsch.pnihce.audit.api.dto;

/** AUD-RF-08: conteo de consultas de historia del día por usuario (médico). */
public record EstadisticasPorUsuario(String usuario, long consultasHoy) {}
