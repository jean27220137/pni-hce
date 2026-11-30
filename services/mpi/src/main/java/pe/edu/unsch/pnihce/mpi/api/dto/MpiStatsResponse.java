package pe.edu.unsch.pnihce.mpi.api.dto;

public record MpiStatsResponse(
        long establecimientosActivos,
        long pacientesIndexados,
        long atencionesUltimos7Dias
) {}
