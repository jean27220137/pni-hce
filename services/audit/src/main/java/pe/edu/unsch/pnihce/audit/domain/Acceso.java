package pe.edu.unsch.pnihce.audit.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "acceso", schema = "audit")
@IdClass(AccesoId.class)
@Getter
@Setter
public class Acceso {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "dni_masked", nullable = false)
    private String dniMasked;

    /** HMAC-SHA256 del DNI real; permite consulta por el paciente sin exponer el DNI (AUD-RF-06). */
    @Column(name = "dni_hmac", length = 64)
    private String dniHmac;

    /** Nombre de usuario del portal (JWT preferred_username) que originó el acceso (AUD-RF-04). */
    @Column(name = "usuario")
    private String usuario;

    @Column(name = "establecimiento_origen")
    private String establecimientoOrigen;

    @Column(name = "renipress_consultado", nullable = false)
    private String renipressConsultado;

    @Column(nullable = false)
    private String operacion;

    @Column(nullable = false)
    private boolean exitoso;

    private String detalle;

    // Parte de la PK compuesta (AUD-RNF-02): requerido por particionamiento por rango
    @Id
    @Column(name = "creado_en", nullable = false, updatable = false)
    private OffsetDateTime creadoEn;

    @PrePersist
    void prePersist() { creadoEn = OffsetDateTime.now(); }
}
