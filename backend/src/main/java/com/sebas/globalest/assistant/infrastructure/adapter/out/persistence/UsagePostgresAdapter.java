package com.sebas.globalest.assistant.infrastructure.adapter.out.persistence;

import com.sebas.globalest.assistant.domain.exception.AssistantLimitException;
import com.sebas.globalest.assistant.domain.exception.AssistantLimitException.Scope;
import com.sebas.globalest.assistant.domain.exception.AssistantUnavailableException;
import com.sebas.globalest.assistant.domain.model.ModelPrices;
import com.sebas.globalest.assistant.domain.model.UsageLimits;
import com.sebas.globalest.assistant.domain.model.UsageOutcome;
import com.sebas.globalest.assistant.domain.model.UsageReport;
import com.sebas.globalest.assistant.domain.port.out.UsageLedger;
import com.sebas.globalest.shared.domain.UuidV7;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Qué es: el cuaderno de consumo, guardado en PostgreSQL.
 *
 * <p>Para qué sirve: los límites aguantan un reinicio y valen aunque haya varios servidores.
 *
 * <p>Por dentro: antes de contar se coge un candado de PostgreSQL. Sin él, dos consultas a la vez verían
 * libre el último hueco y pasarían las dos. La transacción acaba antes de llamar a la IA.
 */
public class UsagePostgresAdapter implements UsageLedger {

    // Distinto del que usa el cierre de cuentas en UserPostgresAdapter.
    private static final long USAGE_LOCK = 7_301_202_618L;
    /** Lo que se aparta por consulta hasta saber su precio. Una normal cuesta unas ocho veces menos. */
    private static final BigDecimal RESERVED_USD = new BigDecimal("0.01");

    private record Totals(int user, int day, BigDecimal monthUsd) {
    }

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final UsageLimits limits;
    private final ModelPrices prices;
    private final Clock clock;

    public UsagePostgresAdapter(
            JdbcClient jdbc,
            TransactionTemplate transaction,
            UsageLimits limits,
            ModelPrices prices,
            Clock clock
    ) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.limits = limits;
        this.prices = prices;
        this.clock = clock;
    }

    @Override
    public UUID open(UUID userId) {
        try {
            return transaction.execute(_ -> {
                jdbc.sql("SELECT CAST(pg_advisory_xact_lock(:lock) AS text)").param("lock", USAGE_LOCK)
                        .query(String.class).optional();
                OffsetDateTime now = now();
                Totals totals = totals(userId, now);
                if (totals.monthUsd().add(RESERVED_USD).compareTo(limits.usdPerMonth()) > 0) {
                    throw new AssistantLimitException(Scope.MONTHLY_BUDGET);
                }
                if (totals.day() >= limits.perDay()) {
                    throw new AssistantLimitException(Scope.DAILY);
                }
                if (totals.user() >= limits.perUserPerDay()) {
                    throw new AssistantLimitException(Scope.PERSONAL);
                }
                UUID id = UuidV7.generate();
                jdbc.sql("INSERT INTO ai_usage (id, user_id, created_at, cost_usd) VALUES (:id, :user, :now, :cost)")
                        .param("id", id).param("user", userId).param("now", now).param("cost", RESERVED_USD)
                        .update();
                return id;
            });
        } catch (DataIntegrityViolationException _) {
            // Cuenta recién borrada con un token que aún no ha caducado.
            throw new AssistantUnavailableException("La cuenta que pregunta ya no existe");
        }
    }

    @Override
    public void close(UUID usageId, UsageReport report) {
        BigDecimal cost = prices.cost(report);
        if (report.outcome() == UsageOutcome.FAILED) {
            cost = cost.max(RESERVED_USD);
        }
        jdbc.sql("""
                        UPDATE ai_usage
                        SET route = :route, outcome = :outcome, embedding_tokens = :embedding,
                            input_tokens = :input, output_tokens = :output, cost_usd = :cost
                        WHERE id = :id
                        """)
                .param("route", report.route().name()).param("outcome", report.outcome().name())
                .param("embedding", report.embeddingTokens()).param("input", report.inputTokens())
                .param("output", report.outputTokens()).param("cost", cost).param("id", usageId)
                .update();
    }

    @Override
    public int remainingToday(UUID userId) {
        Totals totals = totals(userId, now());
        if (totals.monthUsd().add(RESERVED_USD).compareTo(limits.usdPerMonth()) > 0) {
            return 0;
        }
        return Math.max(0, Math.min(limits.perUserPerDay() - totals.user(), limits.perDay() - totals.day()));
    }

    private OffsetDateTime now() {
        return clock.instant().atOffset(ZoneOffset.UTC);
    }

    private Totals totals(UUID userId, OffsetDateTime now) {
        LocalDate today = now.toLocalDate();
        return jdbc.sql("""
                        SELECT COUNT(*) FILTER (WHERE created_at >= :day AND user_id = :user) AS by_user,
                               COUNT(*) FILTER (WHERE created_at >= :day) AS by_day,
                               COALESCE(SUM(cost_usd), 0) AS by_month
                        FROM ai_usage
                        WHERE created_at >= :month
                        """)
                .param("day", today.atStartOfDay().atOffset(ZoneOffset.UTC))
                .param("month", today.withDayOfMonth(1).atStartOfDay().atOffset(ZoneOffset.UTC))
                .param("user", userId)
                .query((row, _) -> new Totals(row.getInt("by_user"), row.getInt("by_day"), row.getBigDecimal("by_month")))
                .single();
    }
}
