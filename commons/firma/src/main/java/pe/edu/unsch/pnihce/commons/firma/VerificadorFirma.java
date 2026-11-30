package pe.edu.unsch.pnihce.commons.firma;

/**
 * Contrato único de verificación de firma JWS.
 *
 * <p>Permite dos implementaciones intercambiables (ADR-0010):
 * <ul>
 *   <li>{@link VerificadorLocal}: CA propia del prototipo.</li>
 *   <li>{@code VerificadorFirmaPeru} (producción): llama al Validador Firma Perú de RENIEC.</li>
 * </ul>
 *
 * <p>Los microservicios dependen de esta interfaz, nunca de la implementación concreta.
 */
public interface VerificadorFirma {

    /**
     * Verifica una firma JWS RS256 sobre el payload esperado.
     *
     * @param jwsCompacto JWS en formato compacto (3 segmentos base64url separados por '.')
     * @return resultado inmutable con el estado y, si es válida, los datos del firmante
     */
    ResultadoVerificacion verificar(String jwsCompacto);
}
