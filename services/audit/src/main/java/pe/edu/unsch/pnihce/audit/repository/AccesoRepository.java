package pe.edu.unsch.pnihce.audit.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import pe.edu.unsch.pnihce.audit.domain.Acceso;
import pe.edu.unsch.pnihce.audit.domain.AccesoId;

import java.time.OffsetDateTime;

public interface AccesoRepository extends JpaRepository<Acceso, AccesoId>, JpaSpecificationExecutor<Acceso> {

    long countByCreadoEnAfter(OffsetDateTime desde);

    long countByExitoso(boolean exitoso);

    Page<Acceso> findByDniHmacOrderByCreadoEnDesc(String dniHmac, Pageable pageable);
}
