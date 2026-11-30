package pe.edu.unsch.pnihce.audit.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.edu.unsch.pnihce.audit.domain.Acceso;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface AccesoRepository extends JpaRepository<Acceso, UUID> {

    @Query("""
            SELECT a FROM Acceso a
            WHERE (:desde IS NULL OR a.creadoEn >= :desde)
              AND (:hasta IS NULL OR a.creadoEn <= :hasta)
              AND (:operacion IS NULL OR a.operacion = :operacion)
              AND (:exitoso IS NULL OR a.exitoso = :exitoso)
            ORDER BY a.creadoEn DESC
            """)
    Page<Acceso> buscar(OffsetDateTime desde, OffsetDateTime hasta,
                        String operacion, Boolean exitoso, Pageable pageable);

    long countByCreadoEnAfter(OffsetDateTime desde);

    long countByExitoso(boolean exitoso);
}
