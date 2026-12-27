package com.sebas.globalest.place.infrastructure.adapter.out.cache;

import com.sebas.globalest.TestcontainersConfiguration;
import com.sebas.globalest.place.domain.model.Place;
import com.sebas.globalest.place.domain.model.PlaceLookup;
import com.sebas.globalest.place.domain.port.out.PlaceCache;
import com.sebas.globalest.place.domain.port.out.PlaceSearchTurn;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RedisPlaceSearchIntegrationTest {

    @Autowired
    private PlaceCache cache;

    @Autowired
    private PlaceSearchTurn turn;

    @Test
    @DisplayName("Distingue lo que nunca se buscó, lo que existe y lo que no existe")
    void shouldRememberFoundAndMissingPlaces() {
        var kyoto = new PlaceLookup(Optional.of(new Place("Kioto", 35.0116, 135.7681, 20_000)));
        assertThat(cache.get("kioto")).isEmpty();

        cache.put("kioto", kyoto);
        cache.put("xyz", new PlaceLookup(Optional.empty()));

        assertThat(cache.get("kioto")).contains(kyoto);
        assertThat(cache.get("xyz")).contains(new PlaceLookup(Optional.empty()));
    }

    @Test
    @DisplayName("Tres búsquedas a la vez salen separadas al menos un segundo")
    void shouldSpaceOutConcurrentSearches() throws Exception {
        Callable<Long> takeTurn = () -> turn.await() ? System.nanoTime() : -1L;
        List<Long> times;
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            times = executor.invokeAll(List.of(takeTurn, takeTurn, takeTurn)).stream()
                    .map(Future::resultNow)
                    .sorted()
                    .toList();
        }

        assertThat(times).allMatch(time -> time > 0);
        assertThat(times.get(1) - times.get(0)).isGreaterThanOrEqualTo(1_000_000_000L);
        assertThat(times.get(2) - times.get(1)).isGreaterThanOrEqualTo(1_000_000_000L);
    }
}
