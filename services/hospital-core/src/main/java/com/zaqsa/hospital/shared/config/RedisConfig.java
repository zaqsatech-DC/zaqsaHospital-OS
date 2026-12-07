package com.zaqsa.hospital.shared.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Redis integration helper with graceful fallback when Redis is unreachable or disabled.
 */
@Configuration
public class RedisConfig {

    @Slf4j
    @Component
    public static class SafeRedisOperations {

        private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;

        public SafeRedisOperations(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
            this.redisTemplateProvider = redisTemplateProvider;
        }

        public boolean hasKey(String key) {
            StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
            if (template == null) {
                return false;
            }
            try {
                return Boolean.TRUE.equals(template.hasKey(key));
            } catch (DataAccessException ex) {
                log.warn("Redis unavailable during hasKey({}); falling back to false: {}", key, ex.getMessage());
                return false;
            }
        }

        public void setWithTtl(String key, String value, Duration ttl) {
            StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
            if (template == null) {
                return;
            }
            try {
                template.opsForValue().set(key, value, ttl);
            } catch (DataAccessException ex) {
                log.warn("Redis unavailable during setWithTtl({}); skipping: {}", key, ex.getMessage());
            }
        }

        public String get(String key) {
            StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
            if (template == null) {
                return null;
            }
            try {
                return template.opsForValue().get(key);
            } catch (DataAccessException ex) {
                log.warn("Redis unavailable during get({}); returning null: {}", key, ex.getMessage());
                return null;
            }
        }

        public long incrWithTtl(String key, Duration ttl) {
            StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
            if (template == null) {
                return 0L;
            }
            try {
                Long val = template.opsForValue().increment(key);
                if (val != null && val == 1L && ttl != null) {
                    template.expire(key, ttl);
                }
                return val != null ? val : 0L;
            } catch (DataAccessException ex) {
                log.warn("Redis unavailable during incrWithTtl({}); returning 0: {}", key, ex.getMessage());
                return 0L;
            }
        }

        public void delete(String key) {
            StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
            if (template == null) {
                return;
            }
            try {
                template.delete(key);
            } catch (DataAccessException ex) {
                log.warn("Redis unavailable during delete({}); ignoring: {}", key, ex.getMessage());
            }
        }
    }
}
