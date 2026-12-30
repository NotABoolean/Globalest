package com.sebas.globalest.assistant.infrastructure.adapter.out.persistence;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.assistant.domain.exception.AssistantLimitException;
import com.sebas.globalest.assistant.domain.exception.AssistantLimitException.Scope;
import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.assistant.domain.model.ModelPrices;
import com.sebas.globalest.assistant.domain.model.Route;
import com.sebas.globalest.assistant.domain.model.UsageLimits;
import com.sebas.globalest.assistant.domain.model.UsageOutcome;
import com.sebas.globalest.assistant.domain.model.UsageReport;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class UsagePostgresAdapterIntegrationTest {

    private static final Instant NIGHT = Instant.parse("2026-12-30T23:59:00Z");
    private static final UsageReport OK = new UsageReport(Route.MODEL, UsageOutcome.OK, 50, 1500, 300);

    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private PlatformTransactionManager transactions;
    @Autowired
    private UserRepository users;

    private UUID ana;
    private UUID leo;

    @BeforeEach
    void createUsers() {
        ana = saveUser("uso_ana");
        leo = saveUser("uso_leo");
    }

    @AfterEach
    void clean() {
        jdbc.sql("DELETE FROM ai_usage").update();
        jdbc.sql("DELETE FROM users WHERE username LIKE 'uso_%'").update();
    }

    private UUID saveUser(String name) {
        return users.save(User.register(name, "Ana", "Uso", null, new Email(name + "@globalest.com"),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$fakehash"), Role.TRAVELER, null, NIGHT)).getId();
    }

    private UsagePostgresAdapter ledger(int perUser, int perDay, String usd, Instant now) {
        return new UsagePostgresAdapter(jdbc, new TransactionTemplate(transactions),
                new UsageLimits(perUser, perDay, new BigDecimal(usd)),
                new ModelPrices(new BigDecimal("0.20"), new BigDecimal("0.30"), new BigDecimal("2.50")),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private void assertLimit(UsagePostgresAdapter ledger, UUID user, Scope scope) {
        assertThatThrownBy(() -> ledger.open(user)).isInstanceOfSatisfying(
                AssistantLimitException.class, ex -> assertThat(ex.scope()).isEqualTo(scope));
    }

    private BigDecimal totalCost() {
        return jdbc.sql("SELECT SUM(cost_usd) FROM ai_usage").query(BigDecimal.class).single();
    }

    @Test
    @DisplayName("Al cerrar, la reserva se cambia por el gasto real")
    void recordsRealCost() {
        var ledger = ledger(5, 5, "5", NIGHT);

        UUID id = ledger.open(ana);
        assertThat(totalCost()).isEqualByComparingTo("0.01");
        ledger.close(id, OK);

        var row = jdbc.sql("SELECT * FROM ai_usage").query().singleRow();
        assertThat(row).containsEntry("user_id", ana).containsEntry("route", "MODEL").containsEntry("outcome", "OK")
                .containsEntry("embedding_tokens", 50).containsEntry("input_tokens", 1500).containsEntry("output_tokens", 300);
        assertThat(totalCost()).isEqualByComparingTo("0.00121");
    }

    @Test
    @DisplayName("El límite de una persona no afecta a otra")
    void limitsEachPerson() {
        var ledger = ledger(2, 10, "5", NIGHT);
        ledger.open(ana);
        ledger.open(ana);

        assertLimit(ledger, ana, Scope.PERSONAL);
        assertThat(ledger.open(leo)).isNotNull();
    }

    @Test
    @DisplayName("El límite del día es de todos")
    void limitsTheDay() {
        var ledger = ledger(5, 2, "5", NIGHT);
        ledger.open(ana);
        ledger.open(leo);

        assertLimit(ledger, ana, Scope.DAILY);
    }

    @Test
    @DisplayName("Sin presupuesto se para hasta el mes siguiente")
    void limitsTheMonth() {
        ledger(5, 5, "0.015", NIGHT).open(ana);

        assertLimit(ledger(5, 5, "0.015", NIGHT), ana, Scope.MONTHLY_BUDGET);
        assertThat(ledger(5, 5, "0.015", NIGHT).remainingToday(leo)).isZero();
        assertLimit(ledger(5, 5, "0.015", Instant.parse("2026-12-31T10:00:00Z")), ana, Scope.MONTHLY_BUDGET);
        assertThat(ledger(5, 5, "0.015", Instant.parse("2027-01-01T00:00:00Z")).open(ana)).isNotNull();
    }

    @Test
    @DisplayName("El día empieza a medianoche UTC")
    void resetsAtUtcMidnight() {
        ledger(1, 5, "5", NIGHT).open(ana);

        assertLimit(ledger(1, 5, "5", NIGHT.plusSeconds(59)), ana, Scope.PERSONAL);
        assertThat(ledger(1, 5, "5", NIGHT.plusSeconds(60)).open(ana)).isNotNull();
    }

    @Test
    @DisplayName("Veinte consultas a la vez con cinco libres: pasan cinco")
    void neverExceedsLimitUnderConcurrency() {
        var ledger = ledger(5, 100, "5", NIGHT);
        var rejected = new AtomicInteger();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 20; i++) {
                pool.submit(() -> {
                    try {
                        ledger.open(ana);
                    } catch (AssistantLimitException _) {
                        rejected.incrementAndGet();
                    }
                });
            }
        }

        assertThat(jdbc.sql("SELECT COUNT(*) FROM ai_usage").query(Integer.class).single()).isEqualTo(5);
        assertThat(rejected).hasValue(15);
    }

    @Test
    @DisplayName("Si falla no sabemos qué ha cobrado Google: se queda el mayor de los dos")
    void keepsReservedCostOnFailure() {
        var ledger = ledger(5, 5, "5", NIGHT);

        ledger.close(ledger.open(ana), new UsageReport(Route.MODEL, UsageOutcome.FAILED, 100, 0, 0));
        assertThat(totalCost()).isEqualByComparingTo("0.01");
        ledger.close(ledger.open(ana), new UsageReport(Route.MODEL, UsageOutcome.FAILED, 1_000_000, 0, 0));
        assertThat(totalCost()).isEqualByComparingTo("0.21");
        ledger.close(ledger.open(ana), new UsageReport(Route.MODEL, UsageOutcome.REJECTED, 0, 0, 0));
        assertThat(totalCost()).as("un rechazo no gasta presupuesto").isEqualByComparingTo("0.21");
    }

    @Test
    @DisplayName("Al borrar la cuenta, el gasto se queda sin dueño")
    void keepsTotalsWhenAccountIsDeleted() {
        ledger(5, 5, "5", NIGHT).open(ana);

        users.delete(ana);

        assertThat(jdbc.sql("SELECT COUNT(*) FROM ai_usage WHERE user_id IS NULL").query(Integer.class).single()).isOne();
    }

    @Test
    @DisplayName("Quedan las que permita el límite más estricto, nunca menos de cero")
    void countsRemaining() {
        var ledger = ledger(3, 4, "5", NIGHT);
        assertThat(ledger.remainingToday(ana)).isEqualTo(3);
        ledger.open(leo);
        ledger.open(leo);
        assertThat(ledger.remainingToday(ana)).isEqualTo(2);
        assertThat(ledger(1, 4, "5", NIGHT).remainingToday(leo)).isZero();
    }

    @Test
    @DisplayName("Una cuenta que ya no existe no puede gastar")
    void rejectsUnknownUser() {
        assertThatThrownBy(() -> ledger(5, 5, "5", NIGHT).open(UUID.randomUUID()))
                .isInstanceOf(AssistantUnavailableException.class);
    }
}
