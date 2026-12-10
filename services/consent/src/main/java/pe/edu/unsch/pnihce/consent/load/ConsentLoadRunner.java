package pe.edu.unsch.pnihce.consent.load;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import pe.edu.unsch.pnihce.consent.util.DniHasher;

import java.util.ArrayList;
import java.util.List;

/**
 * Genera consentimientos para los mismos 100,000 DNIs cargados en MPI:
 * 90% GRANTED, 10% REVOKED.
 * Solo se activa con el perfil "load" — nunca en dev ni en prod.
 */
@Component
@Profile("load")
@Slf4j
public class ConsentLoadRunner implements CommandLineRunner {

    private static final int BATCH_SIZE = 500;
    // Misma distribución que MpiLoadDataRunner
    private static final int[] BASES  = {       1, 40_000_001, 70_000_001 };

    private final JdbcTemplate jdbc;
    private final DniHasher dniHasher;
    private final int total;
    private final int porcentajeGranted;

    public ConsentLoadRunner(JdbcTemplate jdbc,
                             DniHasher dniHasher,
                             @Value("${app.load.total-consentimientos:100000}") int total,
                             @Value("${app.load.porcentaje-granted:90}") int porcentajeGranted) {
        this.jdbc = jdbc;
        this.dniHasher = dniHasher;
        this.total = total;
        this.porcentajeGranted = porcentajeGranted;
    }

    @Override
    public void run(String... args) {
        long existing = jdbc.queryForObject(
                "SELECT count(*) FROM consent.consentimiento", Long.class);

        if (existing >= total) {
            log.info("Datos de carga ya presentes ({} consentimientos), saltando", existing);
            return;
        }

        log.info("Generando {} consentimientos ({}% GRANTED)...", total, porcentajeGranted);
        long start = System.currentTimeMillis();

        int perPartition = total / 3;
        int[] counts = { perPartition, perPartition, total - 2 * perPartition };

        int global = 0;
        List<Object[]> batch = new ArrayList<>(BATCH_SIZE);

        for (int p = 0; p < 3; p++) {
            for (int i = 0; i < counts[p]; i++) {
                String dni = String.format("%08d", BASES[p] + i);
                String hash = dniHasher.hash(dni);
                String estado = (global % 100 < porcentajeGranted) ? "GRANTED" : "REVOKED";
                batch.add(new Object[]{ hash, estado });
                global++;

                if (batch.size() == BATCH_SIZE) {
                    flushBatch(batch);
                    batch.clear();
                }
            }
        }
        if (!batch.isEmpty()) {
            flushBatch(batch);
        }

        long elapsed = System.currentTimeMillis() - start;
        log.info("Consentimientos generados en {} ms (total={})", elapsed, total);
    }

    private void flushBatch(List<Object[]> batch) {
        jdbc.batchUpdate(
            """
            INSERT INTO consent.consentimiento
              (id, dni_hash, estado, establecimiento_origen, creado_en, actualizado_en)
            VALUES
              (gen_random_uuid(), ?, ?::varchar, 'LOAD', now(), now())
            ON CONFLICT (dni_hash) DO NOTHING
            """,
            batch);
    }
}
