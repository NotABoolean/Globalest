package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.migration;

import com.sebas.globalest.TestcontainersConfiguration;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba las migraciones V10 y V11 con datos de antes: crea una base en la versión 9, mete un tour en
 * Kioto, otro en Madrid y dos reservas, y migra.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BookingDeparturesMigrationTest {

    private static final String DATABASE = "migration_v10";

    @Autowired
    private PostgreSQLContainer postgres;

    @Autowired
    private V11__fill_occurrence_time_zones timeZonesMigration;

    @Autowired
    private JdbcTemplate mainDatabase;

    @Test
    @DisplayName("Debe cancelar las reservas sin fecha y poner a cada salida la zona de su tour")
    void shouldCancelOldBookingsAndFillTimeZones() {
        mainDatabase.execute("CREATE DATABASE " + DATABASE);
        var dataSource = new DriverManagerDataSource(
                postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + DATABASE),
                postgres.getUsername(),
                postgres.getPassword()
        );
        FluentConfiguration flyway = Flyway.configure()
                .dataSource(dataSource)
                .javaMigrations(timeZonesMigration);
        flyway.target("9").load().migrate();

        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                INSERT INTO users (id, username, first_name, last_name, email, password_hash, role)
                VALUES ('00000000-0000-0000-0000-000000000001', 'antiguo', 'A', 'B', 'a@example.com', 'x', 'TRAVELER');

                INSERT INTO tours (id, author_id, author_role, name, description, price, duration_seconds, location, capacity)
                VALUES ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-000000000001', 'TRAVELER',
                        'Kioto', 'd', 10, 3600, ST_SetSRID(ST_MakePoint(135.7681, 35.0116), 4326), 5),
                       ('00000000-0000-0000-0000-00000000000b', '00000000-0000-0000-0000-000000000001', 'TRAVELER',
                        'Madrid', 'd', 10, 3600, ST_SetSRID(ST_MakePoint(-3.7038, 40.4168), 4326), 5);

                INSERT INTO tour_occurrences (id, tour_id, occurrence_date, start_time, end_time, capacity)
                VALUES ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-00000000000a',
                        '2027-06-01', '10:00', '12:00', 5),
                       ('00000000-0000-0000-0000-0000000000b1', '00000000-0000-0000-0000-00000000000b',
                        '2027-06-01', '10:00', '12:00', 5);

                INSERT INTO bookings (id, tour_id, user_id, seats, total_price, status)
                VALUES ('00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-00000000000a',
                        '00000000-0000-0000-0000-000000000001', 2, 20, 'CONFIRMED'),
                       ('00000000-0000-0000-0000-0000000000c2', '00000000-0000-0000-0000-00000000000a',
                        '00000000-0000-0000-0000-000000000001', 1, 10, 'CANCELLED');
                """);

        flyway.target("latest").load().migrate();

        assertThat(jdbc.queryForList("SELECT DISTINCT status FROM bookings", String.class)).containsExactly("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM bookings WHERE occurrence_id IS NULL", Integer.class))
                .isEqualTo(2);
        assertThat(jdbc.queryForList(
                "SELECT o.time_zone FROM tour_occurrences o JOIN tours t ON t.id = o.tour_id ORDER BY t.name", String.class
        )).containsExactly("Asia/Tokyo", "Europe/Madrid");
    }
}
