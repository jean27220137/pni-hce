package pe.edu.unsch.pnihce.consent.api.dto;

import pe.edu.unsch.pnihce.consent.domain.EstadoConsentimiento;

import java.io.Serial;
import java.io.Serializable;
import java.time.OffsetDateTime;

public record ConsentimientoResponse(
    EstadoConsentimiento estado,
    OffsetDateTime actualizadoEn
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
