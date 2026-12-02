package pe.edu.unsch.pnihce.mpi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.edu.unsch.pnihce.mpi.domain.VinculoPaciente;
import pe.edu.unsch.pnihce.mpi.domain.VinculoPacienteId;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VinculoPacienteRepository extends JpaRepository<VinculoPaciente, VinculoPacienteId> {

    List<VinculoPaciente> findByDniOrderByUltimaAtencionDesc(String dni);

    Optional<VinculoPaciente> findByDniAndEstablecimientoId(String dni, UUID establecimientoId);

    @Query("SELECT COUNT(DISTINCT v.dni) FROM VinculoPaciente v")
    long countDistinctDni();

    long countByUltimaAtencionAfter(LocalDate fecha);
}
