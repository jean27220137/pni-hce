package pe.edu.unsch.pnihce.gateway.usuarios;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Entrada del endpoint de registro de usuario.
 * El CMP es obligatorio solo si el rol es MEDICO; se valida en el servicio.
 */
public record RegistroUsuarioRequest(
        @NotBlank
        @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos")
        String dni,

        String cmp,

        @NotBlank @Email
        String email,

        @NotBlank
        String rol,

        String codigoRenipress,

        @NotBlank
        String password
) {}
