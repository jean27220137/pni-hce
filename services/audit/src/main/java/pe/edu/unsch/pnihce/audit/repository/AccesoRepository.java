package pe.edu.unsch.pnihce.audit.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.unsch.pnihce.audit.domain.Acceso;
import pe.edu.unsch.pnihce.audit.domain.AccesoId;

import java.time.OffsetDateTime;
import java.util.List;

public interface AccesoRepository extends JpaRepository<Acceso, AccesoId>, JpaSpecificationExecutor<Acceso> {

    long countByCreadoEnAfter(OffsetDateTime desde);

    long countByExitoso(boolean exitoso);

    Page<Acceso> findByDniHmacOrderByCreadoEnDesc(String dniHmac, Pageable pageable);

    /** AUD-RF-08: conteo de consultas del día agrupado por usuario. Si estab es null no filtra. */
    @Query("""
            SELECT a.usuario, COUNT(a) FROM Acceso a
            WHERE a.creadoEn >= :desde
            AND (:estab IS NULL OR a.establecimientoOrigen = :estab)
            GROUP BY a.usuario
            ORDER BY COUNT(a) DESC
            """)
    List<Object[]> contarPorUsuario(@Param("desde") OffsetDateTime desde,
                                    @Param("estab") String estab);
}
