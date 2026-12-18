package edu.campusshield.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

class NeonDataSourceEnvironmentPostProcessorTest {

    private final NeonDataSourceEnvironmentPostProcessor processor =
            new NeonDataSourceEnvironmentPostProcessor();

    @Test
    void convertsNeonPostgresqlUrlIntoJdbcProperties() {
        MockEnvironment env = new MockEnvironment()
                .withProperty(
                        "DATABASE_URL",
                        "postgresql://neondb_owner:p%40ss%2Fword@ep-cool-rain.us-east-2.aws.neon.tech:5432/campusshield?sslmode=require");

        processor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-cool-rain.us-east-2.aws.neon.tech:5432/campusshield?sslmode=require");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("neondb_owner");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("p@ss/word");
    }

    @Test
    void doesNotOverrideExplicitSpringDatasourceUrl() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("explicit", Map.of(
                "SPRING_DATASOURCE_URL", "jdbc:postgresql://custom-host:5432/db",
                "DATABASE_URL", "postgresql://other:pw@ignored.neon.tech/ignored")));

        processor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getPropertySources().contains(NeonDataSourceEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
                .isFalse();
    }
}
