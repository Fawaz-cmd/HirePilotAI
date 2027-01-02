package com.hirepilot.backend;

import com.hirepilot.backend.careerroadmap.entity.CareerRoadmap;
import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import com.hirepilot.backend.interview.entity.InterviewSession;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import jakarta.persistence.Column;
import jakarta.persistence.Lob;
import org.hibernate.dialect.MariaDBDialect;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
                "${DB_URL}",
                properties.getProperty("spring.datasource.url")
        );
        assertEquals(
                "org.mariadb.jdbc.Driver",
                properties.getProperty("spring.datasource.driver-class-name")
        );
        assertEquals(
                "${DB_USERNAME}",
                properties.getProperty("spring.datasource.username")
        );
        assertEquals(
                "${DB_PASSWORD}",
                properties.getProperty("spring.datasource.password")
        );
        assertEquals(
                "validate",
                properties.getProperty("spring.jpa.hibernate.ddl-auto")
        );

        PropertySourcesPropertyResolver missingVariables =
                new PropertySourcesPropertyResolver(
                        new MutablePropertySources()
                );
        assertThrows(
                IllegalArgumentException.class,
                () -> missingVariables.resolveRequiredPlaceholders(
                        properties.getProperty("spring.datasource.url")
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> missingVariables.resolveRequiredPlaceholders(
                        properties.getProperty("spring.datasource.username")
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> missingVariables.resolveRequiredPlaceholders(
                        properties.getProperty("spring.datasource.password")
                )
        );
    }

    @Test
    void datasourceConfigurationResolvesFromEnvironmentProperties() {
        MutablePropertySources sources = new MutablePropertySources();
        sources.addFirst(new MapPropertySource(
                "test-environment",
                Map.of(
                        "DB_URL",
                        "jdbc:mariadb://db.example.test:3307/hirepilot"
                                + "?sslMode=verify-full",
                        "DB_USERNAME", "local-test-user",
                        "DB_PASSWORD", "local-test-password"
                )
        ));
        PropertySourcesPropertyResolver resolver =
                new PropertySourcesPropertyResolver(sources);

        String resolvedUrl = resolveDataSourceUrl(resolver);
        assertTrue(
                resolvedUrl.startsWith("jdbc:mariadb://"),
                "Resolved datasource URL must use the MariaDB JDBC scheme."
        );
        assertEquals(
                "jdbc:mariadb://db.example.test:3307/hirepilot"
                        + "?sslMode=verify-full",
                resolvedUrl
        );
        assertEquals(
                "local-test-user",
                resolver.resolveRequiredPlaceholders(
                        properties().getProperty("spring.datasource.username")
                )
        );
        assertEquals(
                "local-test-password",
                resolver.resolveRequiredPlaceholders(
                        properties().getProperty("spring.datasource.password")
                )
        );
    }

    @Test
    void jsonStringMappingsMatchMariaDbLongTextMetadata()
            throws NoSuchFieldException {
        Map<Class<?>, List<String>> jsonFields = Map.of(
                CareerRoadmap.class,
                List.of("roadmapData"),
                ResumeAnalysis.class,
                List.of(
                        "education",
                        "technicalSkills",
                        "projects",
                        "certifications",
                        "strengths",
                        "skillGaps",
                        "recommendedRoles"
                ),
                InterviewSession.class,
                List.of("strengths", "weaknesses", "recommendations"),
                InterviewEvaluation.class,
                List.of("strengths", "weaknesses", "idealAnswerPoints")
        );

        for (Map.Entry<Class<?>, List<String>> entity : jsonFields.entrySet()) {
            for (String fieldName : entity.getValue()) {
                Field field = entity.getKey().getDeclaredField(fieldName);
                Column column = field.getAnnotation(Column.class);

                assertEquals(String.class, field.getType());
                assertNotNull(column);
                assertEquals("JSON", column.columnDefinition());
                assertFalse(
                        field.isAnnotationPresent(Lob.class),
                        () -> entity.getKey().getSimpleName() + "."
                                + fieldName + " must not map JSON as CLOB"
                );
            }
        }

        MariaDBDialect dialect = new MariaDBDialect();
        assertTrue(
                dialect.equivalentTypes(Types.VARCHAR, Types.LONGVARCHAR)
        );
        assertFalse(
                dialect.equivalentTypes(Types.CLOB, Types.LONGVARCHAR)
        );
    }

    private String resolveDataSourceUrl(
            PropertySourcesPropertyResolver resolver
    ) {
        return resolver.resolveRequiredPlaceholders(
                properties().getProperty("spring.datasource.url")
        );
    }

    @Test
    void productionInitializationScriptCoversEveryEntityTableWithoutDestructiveDdl()
            throws IOException {
        Path script = Path.of("database", "production_mariadb_11_8.sql");
        if (!Files.exists(script)) {
            script = Path.of(
                    "..",
                    "database",
                    "production_mariadb_11_8.sql"
            );
        }
        String sql = Files.readString(script);
        List<String> tables = List.of(
                "users",
                "resumes",
                "resume_analysis",
                "password_reset_tokens",
                "career_roadmaps",
                "preparation_progress",
                "interview_sessions",
                "interview_questions",
                "interview_answers",
                "interview_evaluations"
        );

        for (String table : tables) {
            assertTrue(
                    Pattern.compile(
                            "CREATE\\s+TABLE\\s+IF\\s+NOT\\s+EXISTS\\s+"
                                    + table + "\\b",
                            Pattern.CASE_INSENSITIVE
                    ).matcher(sql).find(),
                    () -> "Missing idempotent table definition: " + table
            );
        }
        assertFalse(
                Pattern.compile(
                        "\\b(DROP|TRUNCATE)\\s+(TABLE|DATABASE)\\b",
                        Pattern.CASE_INSENSITIVE
                ).matcher(sql).find()
        );
        assertFalse(
                Pattern.compile(
                        "\\bDELETE\\s+FROM\\b",
                        Pattern.CASE_INSENSITIVE
                ).matcher(sql).find()
        );
    }

    private Properties properties() {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input == null) {
                throw new IllegalStateException(
                        "application.properties is missing."
                );
            }
            properties.load(input);
            return properties;
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not read application.properties.",
                    exception
            );
        }
    }
}
