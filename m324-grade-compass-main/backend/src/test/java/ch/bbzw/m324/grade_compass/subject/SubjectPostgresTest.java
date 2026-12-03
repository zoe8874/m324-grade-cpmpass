package ch.bbzw.m324.grade_compass.subject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpStatus.CONFLICT;

@Testcontainers
@SpringBootTest
@TestPropertySource(properties = "spring.docker.compose.enabled=false")
class SubjectPostgresTest {

    @Container
    private static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:18")
                    .withDatabaseName("grade_compass_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private SubjectRepository repository;

    @Autowired
    private SubjectService service;

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void savesSubjectAndReadsItBackFromPostgres() {
        SubjectResponse saved = service.create(new CreateSubjectRequest("Physik"));

        assertThat(repository.findById(saved.id()))
                .get()
                .extracting(Subject::getName)
                .isEqualTo("Physik");
    }

    @Test
    void duplicateSubjectName_isRejected() {
        service.create(new CreateSubjectRequest("Mathe"));

        assertThatThrownBy(() -> service.create(new CreateSubjectRequest("Mathe")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(CONFLICT));

        assertThat(repository.count()).isEqualTo(1);
    }
}
