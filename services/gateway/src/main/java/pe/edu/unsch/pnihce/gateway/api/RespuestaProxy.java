package pe.edu.unsch.pnihce.gateway.api;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.reactive.function.client.ClientResponse;
import reactor.core.publisher.Mono;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class RespuestaProxy {

    private static final Set<String> CABECERAS_DE_CONEXION = Set.of(
            "connection", "keep-alive", "proxy-connection", "proxy-authenticate",
            "proxy-authorization", "te", "trailer", "transfer-encoding", "upgrade", "content-length"
    );

    private RespuestaProxy() {}

    static Mono<ResponseEntity<byte[]>> conCuerpo(ClientResponse respuesta) {
        return respuesta.toEntity(byte[].class).map(RespuestaProxy::filtrar);
    }

    static Mono<ResponseEntity<Void>> sinCuerpo(ClientResponse respuesta) {
        return respuesta.toBodilessEntity().map(RespuestaProxy::filtrar);
    }

    private static <T> ResponseEntity<T> filtrar(ResponseEntity<T> respuesta) {
        var excluir = new HashSet<>(CABECERAS_DE_CONEXION);
        var opciones = respuesta.getHeaders().get(HttpHeaders.CONNECTION);
        if (opciones != null) {
            for (String valor : opciones) {
                for (String nombre : valor.split(",")) {
                    excluir.add(nombre.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        var headers = new HttpHeaders();
        respuesta.getHeaders().forEach((nombre, valores) -> {
            if (!excluir.contains(nombre.toLowerCase(Locale.ROOT))) {
                headers.addAll(nombre, valores);
            }
        });
        return new ResponseEntity<>(respuesta.getBody(), headers, respuesta.getStatusCode());
    }
}
