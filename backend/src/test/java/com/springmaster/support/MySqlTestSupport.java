package com.springmaster.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Shared MySQL 8 Testcontainer (singleton pattern) reused by all integration tests in the JVM.
 * Import it with {@code @Import(MySqlTestSupport.class)}. Ryuk removes the container on JVM exit.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlTestSupport {

    public static final String MYSQL_IMAGE = "mysql:8.0";

    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse(MYSQL_IMAGE))
            .withDatabaseName("springmaster")
            .withUsername("springmaster")
            .withPassword("springmaster");

    static {
        MYSQL.start();
    }

    @Bean
    @ServiceConnection
    public MySQLContainer<?> mysqlContainer() {
        return MYSQL;
    }
}
