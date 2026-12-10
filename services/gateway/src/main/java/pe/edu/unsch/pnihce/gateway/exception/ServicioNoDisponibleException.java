package pe.edu.unsch.pnihce.gateway.exception;

public class ServicioNoDisponibleException extends RuntimeException {
    public ServicioNoDisponibleException(String servicio) {
        super("Servicio no disponible: " + servicio);
    }
}
