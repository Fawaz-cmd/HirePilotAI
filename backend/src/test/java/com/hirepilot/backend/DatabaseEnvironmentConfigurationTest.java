package com.hirepilot.backend;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseEnvironmentConfigurationTest {

    @Test
    void datasourceCredentialsAreRequiredEnvironmentPlaceholders()
            throws IOException {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input == null) {
                throw new IOException("application.properties is missing.");
            }
            properties.load(input);
        }

        assertEquals(
                "${DB_USERNAME}",
                properties.getProperty("spring.datasource.username")
        );
        assertEquals(
                "${DB_PASSWORD}",
                properties.getProperty("spring.datasource.password")
        );

        PropertySourcesPropertyResolver missingVariables =
                new PropertySourcesPropertyResolver(
                        new MutablePropertySources()
                );
        assertThrows(
                IllegalArgumentException.class,
                () -> missingVariables.resolveRequiredPlaceholders(
                        properties.getProperty("spring.datasource.username")
                )
        );
    }

    @Test
    void datasourceCredentialsResolveFromTheEnvironmentProperties() {
        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(new MapPropertySource(
                "test-environment",
                Map.of(
                        "DB_USERNAME", "local-test-user",
                        "DB_PASSWORD", "local-test-password"
                )
        ));
        PropertySourcesPropertyResolver resolver =
                new PropertySourcesPropertyResolver(sources);

        assertEquals(
                "local-test-user",
                resolver.resolveRequiredPlaceholders("${DB_USERNAME}")
        );
        assertEquals(
                "local-test-password",
                resolver.resolveRequiredPlaceholders("${DB_PASSWORD}")
        );
    }
}
