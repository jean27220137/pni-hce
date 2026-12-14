package pe.edu.unsch.pnihce.gateway.usuarios;

import java.util.List;

/** GW-RF-14/15: representación de un usuario del portal para las vistas de administración. */
public record UsuarioResponse(
        String id,
        String username,
        String nombreCompleto,
        String email,
        List<String> roles,
        String establecimiento,
        String cmp,
        String dniMasked,
        boolean habilitado,
        Long creadoEnMs
) {}
