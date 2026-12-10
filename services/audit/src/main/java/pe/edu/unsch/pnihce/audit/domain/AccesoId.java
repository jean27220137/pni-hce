package pe.edu.unsch.pnihce.audit.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AccesoId implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private UUID id;
    private OffsetDateTime creadoEn;
}
