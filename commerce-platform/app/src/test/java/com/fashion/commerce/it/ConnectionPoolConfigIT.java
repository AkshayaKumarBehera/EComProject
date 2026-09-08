package com.fashion.commerce.it;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the pool settings against a future config edit or a Spring Boot
 * upgrade silently reverting them — see application.yml's own comments for
 * why each one is set the way it is.
 */
class ConnectionPoolConfigIT extends AbstractIntegrationTest {

    @Autowired DataSource dataSource;

    @Test
    void the_pool_fails_fast_and_watches_for_leaked_connections() {
        assertThat(dataSource).isInstanceOf(HikariDataSource.class);
        HikariDataSource hikari = (HikariDataSource) dataSource;

        assertThat(hikari.getPoolName()).isEqualTo("commerce-platform");
        assertThat(hikari.getMaximumPoolSize()).isEqualTo(10);
        assertThat(hikari.getConnectionTimeout()).isEqualTo(3000);
        assertThat(hikari.getLeakDetectionThreshold()).isEqualTo(30000);
    }
}
