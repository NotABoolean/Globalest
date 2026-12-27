package com.sebas.globalest.shared.infrastructure.cache;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Qué es: la configuración del Redis de caché.
 *
 * <p>Por dentro: si {@code globalest.redis.cache.host} está vacío (entorno local o tests), reutiliza
 * el Redis principal. Si tiene valor (producción o Redis gestionado con TLS), abre una conexión
 * dedicada hacia la instancia {@code redis-cache} para que un pico de caché nunca desaloje refresh
 * tokens ni rate limits.
 */
@Configuration
public class CacheRedisConfig {

    LettuceConnectionFactory dedicatedFactory;

    @Bean
    public CacheRedisClient cacheRedisClient(
            StringRedisTemplate primaryRedisTemplate,
            @Value("${globalest.redis.cache.host:}") String cacheHost,
            @Value("${globalest.redis.cache.port:6379}") int cachePort,
            @Value("${globalest.redis.cache.username:}") String cacheUsername,
            @Value("${globalest.redis.cache.password:}") String cachePassword,
            @Value("${globalest.redis.cache.ssl-enabled:false}") boolean cacheSslEnabled
    ) {
        if (cacheHost == null || cacheHost.isBlank()) {
            return new CacheRedisClient(primaryRedisTemplate);
        }

        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(cacheHost.strip(), cachePort);
        if (cacheUsername != null && !cacheUsername.isBlank()) {
            config.setUsername(cacheUsername.strip());
        }
        if (cachePassword != null && !cachePassword.isBlank()) {
            config.setPassword(RedisPassword.of(cachePassword));
        }

        LettuceClientConfiguration.LettuceClientConfigurationBuilder clientBuilder =
                LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(2));
        if (cacheSslEnabled) {
            clientBuilder.useSsl();
        }

        LettuceConnectionFactory factory = new LettuceConnectionFactory(config, clientBuilder.build());
        factory.afterPropertiesSet();
        this.dedicatedFactory = factory;

        return new CacheRedisClient(new StringRedisTemplate(factory));
    }

    @PreDestroy
    void closeDedicatedFactory() {
        if (dedicatedFactory != null) {
            dedicatedFactory.destroy();
        }
    }
}
