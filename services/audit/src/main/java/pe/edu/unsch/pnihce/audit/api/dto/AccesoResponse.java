package pe.edu.unsch.pnihce.audit.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AccesoResponse(
        UUID id,
        String dniMasked,
        String usuario,
        String establecimientoOrigen,
        String renipressConsultado,
        String operacion,
        boolean exitoso,
        String detalle,
        OffsetDateTime creadoEn
) {}
