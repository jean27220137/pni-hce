package pe.edu.unsch.pnihce.mpi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Punto de entrada del microservicio MPI (Master Patient Index).
// Expone /api/v1/mpi/* y publica métricas Micrometer para Azure Monitor.
// RF: MPI-RF-01..06 (ver docs/sprints/sprint-1/spec-mpi.md).
// Sprint 4: integración en pipeline Jenkins + SonarQube con smart deploy.
@SpringBootApplication
public class MpiApplication {

	public static void main(String[] args) {
		SpringApplication.run(MpiApplication.class, args);
	}

}
