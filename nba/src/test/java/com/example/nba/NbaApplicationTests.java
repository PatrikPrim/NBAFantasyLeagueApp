package com.example.nba;

import com.example.nba.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;

/**
 * The whole application starts against a fresh PostgreSQL: entity mappings, the schema Hibernate
 * generates, every repository query and the configuration are all valid.
 */
class NbaApplicationTests extends PostgresIntegrationTest {

	@Test
	void contextLoads() {
	}

}
