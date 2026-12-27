package com.sebas.globalest.shared.infrastructure.cache;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

class CacheRedisConfigTest {

    @Test
    void reusesPrimaryTemplateWhenCacheHostIsBlank() {
        CacheRedisConfig config = new CacheRedisConfig();
        StringRedisTemplate primary = mock(StringRedisTemplate.class);

        CacheRedisClient client = config.cacheRedisClient(primary, "   ", 6379, "", "", false);

        assertThat(client).isNotNull();
        assertThat(config.dedicatedFactory).isNull();
        assertThatCode(config::closeDedicatedFactory).doesNotThrowAnyException();
    }

    @Test
    void createsDedicatedSslFactoryWhenCacheHostAndTlsEnabled() {
        CacheRedisConfig config = new CacheRedisConfig();
        StringRedisTemplate primary = mock(StringRedisTemplate.class);

        CacheRedisClient client = config.cacheRedisClient(
                primary,
                "redis-cache.upstash.io",
                6379,
                "default",
                "secret-token",
                true
        );

        try {
            assertThat(client).isNotNull();
            assertThat(config.dedicatedFactory).isNotNull();
            assertThat(config.dedicatedFactory.isUseSsl()).isTrue();
            assertThat(config.dedicatedFactory.getHostName()).isEqualTo("redis-cache.upstash.io");
            assertThat(config.dedicatedFactory.getPort()).isEqualTo(6379);
            assertThat(config.dedicatedFactory.getStandaloneConfiguration().getUsername()).isEqualTo("default");
        } finally {
            assertThatCode(config::closeDedicatedFactory).doesNotThrowAnyException();
        }
    }
}
