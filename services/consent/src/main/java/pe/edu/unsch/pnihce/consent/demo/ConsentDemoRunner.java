package pe.edu.unsch.pnihce.consent.demo;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import pe.edu.unsch.pnihce.consent.util.DniHasher;

@Component
@Profile("dev")
public class ConsentDemoRunner implements CommandLineRunner {

    private final JdbcTemplate jdbc;
    private final DniHasher dniHasher;

    public ConsentDemoRunner(JdbcTemplate jdbc, DniHasher dniHasher) {
        this.jdbc = jdbc;
        this.dniHasher = dniHasher;
    }

    @Override
    public void run(String... args) {
        insertar("71234567", "GRANTED", "POSTA0001");
        insertar("45678901", "GRANTED", "POSTA0001");
        insertar("48900123", "GRANTED", "CLINI0001");
        insertar("70111222", "REVOKED", "POSTA0001");
    }

    private void insertar(String dni, String estado, String origen) {
        jdbc.update("""
                INSERT INTO consent.consentimiento (dni_hash, estado, establecimiento_origen)
                VALUES (?, ?, ?)
                ON CONFLICT (dni_hash) DO NOTHING
                """, dniHasher.hash(dni), estado, origen);
    }
}
