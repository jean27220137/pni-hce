package pe.edu.unsch.pnihce.mpi.api.dto;

import java.io.Serializable;

public record EstablecimientoVinculoDto(
        String codigoRenipress,
        String nombre,
        String tipo,
        String sector,
        String fhirBaseUrl,
        String idLocal,
        String ultimaAtencion
) implements Serializable {}
