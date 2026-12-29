package com.springmaster.support;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Shared MySQL 8 Testcontainer for integration tests. Import it with {@code @Import(MySqlTestSupport.class)}.
 * The container is reused across test classes that share the same Spring context configuration.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlTestSupport {

    public static final String MYSQL_IMAGE = "mysql:8.0";

    @Bean
    @ServiceConnection
    public MySQLContainer<?> mysqlContainer() {
        return new MySQLContainer<>(DockerImageName.parse(MYSQL_IMAGE))
                .withDatabaseName("springmaster")
                .withUsername("springmaster")
                .withPassword("springmaster");
    }
}
