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
 * Comprueba la migración V16 con datos de antes: crea una base en la versión 15, mete tres salidas iguales
 * con reservas repartidas, y migra.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DuplicateDeparturesMigrationTest {

    private static final String DATABASE = "migration_v16";

    @Autowired
    private PostgreSQLContainer postgres;

    @Autowired
    private V11__fill_occurrence_time_zones timeZonesMigration;

    @Autowired
    private JdbcTemplate mainDatabase;

    @Test
    @DisplayName("Debe unir las salidas repetidas en la más antigua sin perder ninguna reserva")
    void shouldMergeDuplicateDeparturesKeepingEveryBooking() {
        mainDatabase.execute("CREATE DATABASE " + DATABASE);
        var dataSource = new DriverManagerDataSource(
                postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + DATABASE),
                postgres.getUsername(),
                postgres.getPassword()
        );
        FluentConfiguration flyway = Flyway.configure()
                .dataSource(dataSource)
                .javaMigrations(timeZonesMigration);
        flyway.target("15").load().migrate();

        var jdbc = new JdbcTemplate(dataSource);
        // Las tres primeras salidas son la misma. La cuarta es a otra hora y no se toca.
        jdbc.execute("""
                INSERT INTO users (id, username, first_name, last_name, email, password_hash, role)
                VALUES ('00000000-0000-0000-0000-000000000001', 'autor', 'A', 'B', 'a@example.com', 'x', 'TRAVELER'),
                       ('00000000-0000-0000-0000-000000000002', 'viajero', 'A', 'B', 'v@example.com', 'x', 'TRAVELER');

                INSERT INTO tours (id, author_id, author_role, name, description, price, duration_seconds, location, capacity)
                VALUES ('00000000-0000-0000-0000-00000000000a', '00000000-0000-0000-0000-000000000001', 'TRAVELER',
                        'Madrid', 'd', 10, 3600, ST_SetSRID(ST_MakePoint(-3.7038, 40.4168), 4326), 5);

                INSERT INTO tour_occurrences (id, tour_id, occurrence_date, start_time, end_time, capacity, time_zone)
                VALUES ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-00000000000a',
                        '2027-06-01', '10:00', '12:00', 5, 'Europe/Madrid'),
                       ('00000000-0000-0000-0000-0000000000a2', '00000000-0000-0000-0000-00000000000a',
                        '2027-06-01', '10:00', '12:00', 5, 'Europe/Madrid'),
                       ('00000000-0000-0000-0000-0000000000a3', '00000000-0000-0000-0000-00000000000a',
                        '2027-06-01', '10:00', '12:00', 5, 'Europe/Madrid'),
                       ('00000000-0000-0000-0000-0000000000a4', '00000000-0000-0000-0000-00000000000a',
                        '2027-06-01', '17:00', '19:00', 5, 'Europe/Madrid');

                INSERT INTO bookings (id, tour_id, occurrence_id, user_id, seats, total_price, status)
                VALUES ('00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-00000000000a',
                        '00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-000000000002', 2, 20, 'CONFIRMED'),
                       ('00000000-0000-0000-0000-0000000000c2', '00000000-0000-0000-0000-00000000000a',
                        '00000000-0000-0000-0000-0000000000a2', '00000000-0000-0000-0000-000000000002', 4, 40, 'CONFIRMED'),
                       ('00000000-0000-0000-0000-0000000000c3', '00000000-0000-0000-0000-00000000000a',
                        '00000000-0000-0000-0000-0000000000a2', '00000000-0000-0000-0000-000000000002', 5, 50, 'CANCELLED');
                """);

        flyway.target("latest").load().migrate();

        assertThat(jdbc.queryForList("SELECT right(id::text, 2) FROM tour_occurrences ORDER BY id", String.class))
                .containsExactly("a1", "a4");
        assertThat(jdbc.queryForList(
                "SELECT right(id::text, 2) || ' ' || right(occurrence_id::text, 2) || ' ' || status FROM bookings ORDER BY id",
                String.class
        )).containsExactly("c1 a1 CONFIRMED", "c2 a1 CONFIRMED", "c3 a1 CANCELLED");
        // 2 + 4 plazas confirmadas no caben en 5: la salida crece hasta 6 para no dejar a nadie fuera.
        assertThat(jdbc.queryForList("SELECT capacity FROM tour_occurrences ORDER BY id", Integer.class))
                .containsExactly(6, 5);
    }
}
