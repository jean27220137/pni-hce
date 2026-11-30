package pe.edu.unsch.pnihce.audit.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import pe.edu.unsch.pnihce.audit.domain.Acceso;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface AccesoRepository extends JpaRepository<Acceso, UUID>, JpaSpecificationExecutor<Acceso> {

    long countByCreadoEnAfter(OffsetDateTime desde);

    long countByExitoso(boolean exitoso);
}
