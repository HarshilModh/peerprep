package com.peerprep;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

  // [Spring] @ServiceConnection inspects the container type and auto-configures the matching
  // properties (spring.datasource.url/username/password) from the live container — no
  // @DynamicPropertySource boilerplate. Image pinned to 16 to match production (CLAUDE.md).
  @Bean
  @ServiceConnection
  PostgreSQLContainer<?> postgresContainer() {
    return new PostgreSQLContainer<>(DockerImageName.parse("postgres:16"));
  }

  // GenericContainer carries no type info, so name = "redis" tells Boot which
  // ConnectionDetails to derive (spring.data.redis.host/port) from the live container.
  @Bean
  @ServiceConnection(name = "redis")
  GenericContainer<?> redisContainer() {
    return new GenericContainer<>(DockerImageName.parse("redis:7")).withExposedPorts(6379);
  }
}
