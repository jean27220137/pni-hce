package pe.edu.unsch.pnihce.mpi.load;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import pe.edu.unsch.pnihce.mpi.repository.EstablecimientoRepository;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Genera 100,000 vínculos distribuidos en las 3 particiones por rango de DNI.
 * Solo se activa con el perfil "load" — nunca en dev ni en prod.
 */
@Component
@Profile("load")
@Slf4j
public class LoadDataRunner implements CommandLineRunner {

    private static final int BATCH_SIZE = 500;

    private final JdbcTemplate jdbc;
    private final EstablecimientoRepository estRepo;
    private final int totalVinculos;
    private final String csvOutput;

    public LoadDataRunner(JdbcTemplate jdbc,
                          EstablecimientoRepository estRepo,
                          @Value("${app.load.total-vinculos:100000}") int totalVinculos,
                          @Value("${app.load.csv-output:tests/load/data/dnis.csv}") String csvOutput) {
        this.jdbc = jdbc;
        this.estRepo = estRepo;
        this.totalVinculos = totalVinculos;
        this.csvOutput = csvOutput;
    }

    @Override
    public void run(String... args) throws Exception {
        long existing = jdbc.queryForObject(
                "SELECT count(*) FROM mpi.vinculo_paciente", Long.class);

        if (existing >= totalVinculos) {
            log.info("Datos de carga ya presentes ({} vínculos), saltando generación", existing);
            exportCsv();
            return;
        }

        List<UUID> estIds = estRepo.findByActivoTrueOrderByNombre()
                .stream().map(e -> e.getId()).toList();

        if (estIds.isEmpty()) {
            log.error("No hay establecimientos activos — ejecutar primero Flyway seed");
            return;
        }

        log.info("Generando {} vínculos de carga en 3 particiones...", totalVinculos);
        long start = System.currentTimeMillis();

        // Distribución en 3 particiones por rango de DNI:
        // p0: 00000001-39999999, p1: 40000001-69999999, p2: 70000001-99999999
        int perPartition = totalVinculos / 3;
        int[] bases    = {       1, 40_000_001, 70_000_001 };
        int[] counts   = { perPartition, perPartition, totalVinculos - 2 * perPartition };

        int estSize = estIds.size();
        for (int p = 0; p < 3; p++) {
            insertarParticion(bases[p], counts[p], estIds, estSize, p);
        }

        long elapsed = System.currentTimeMillis() - start;
        log.info("Generación completada en {} ms", elapsed);
        exportCsv();
    }

    private void insertarParticion(int base, int count, List<UUID> estIds, int estSize, int partition) {
        List<Object[]> batch = new ArrayList<>(BATCH_SIZE);
        for (int i = 0; i < count; i++) {
            String dni    = String.format("%08d", base + i);
            UUID estId    = estIds.get(i % estSize);
            String idLocal = "LOAD-P" + partition + "-" + String.format("%06d", i + 1);
            batch.add(new Object[]{ dni, estId, idLocal });

            if (batch.size() == BATCH_SIZE) {
                flushBatch(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            flushBatch(batch);
        }
        log.info("Partición p{}: {} vínculos insertados", partition, count);
    }

    private void flushBatch(List<Object[]> batch) {
        jdbc.batchUpdate(
            """
            INSERT INTO mpi.vinculo_paciente
              (id, dni, establecimiento_id, id_local, primera_atencion, ultima_atencion)
            VALUES
              (gen_random_uuid(), ?, ?, ?, current_date - 730, current_date)
            ON CONFLICT (dni, establecimiento_id) DO NOTHING
            """,
            batch);
    }

    private void exportCsv() throws IOException {
        Path csvPath = Path.of(csvOutput);
        Files.createDirectories(csvPath.getParent());

        // Exportar los primeros 5,000 DNIs distintos para usar en k6
        List<String> dnis = jdbc.queryForList(
            "SELECT DISTINCT dni FROM mpi.vinculo_paciente ORDER BY dni LIMIT 5000",
            String.class);

        try (FileWriter fw = new FileWriter(csvPath.toFile())) {
            fw.write("dni\n");
            for (String dni : dnis) {
                fw.write(dni + "\n");
            }
        }
        log.info("CSV exportado a {} ({} DNIs)", csvPath.toAbsolutePath(), dnis.size());
    }
}
