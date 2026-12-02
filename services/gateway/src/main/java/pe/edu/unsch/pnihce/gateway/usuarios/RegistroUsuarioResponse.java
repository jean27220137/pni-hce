package pe.edu.unsch.pnihce.gateway.usuarios;

public record RegistroUsuarioResponse(
        String usuario,
        String dni,
        String nombreCompleto,
        String rol,
        String establecimiento,
        String identityProviderUserId
) {}
