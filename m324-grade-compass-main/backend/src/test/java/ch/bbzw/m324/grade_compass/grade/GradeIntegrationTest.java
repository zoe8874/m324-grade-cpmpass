package ch.bbzw.m324.grade_compass.grade;

import ch.bbzw.m324.grade_compass.subject.Subject;
import ch.bbzw.m324.grade_compass.subject.SubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GradeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GradeRepository gradeRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @BeforeEach
    void cleanDatabase() {
        gradeRepository.deleteAll();
        subjectRepository.deleteAll();
    }

    @Test
    void createThenList_showsCreatedGrade() throws Exception {
        Long subjectId = subjectRepository.saveAndFlush(new Subject("Mathe")).getId();

        mockMvc.perform(post("/api/grades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectId\":" + subjectId + ",\"value\":5.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.subjectId").value(subjectId))
                .andExpect(jsonPath("$.value").value(5.5));

        mockMvc.perform(get("/api/grades"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].subjectId").value(subjectId))
                .andExpect(jsonPath("$[0].value").value(5.5));
    }

    @Test
    void create_invalidValue_returns400AndStoresNothing() throws Exception {
        Long subjectId = subjectRepository.saveAndFlush(new Subject("Mathe")).getId();

        mockMvc.perform(post("/api/grades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectId\":" + subjectId + ",\"value\":7}"))
                .andExpect(status().isBadRequest());

        assertThat(gradeRepository.count()).isZero();
    }

    @Test
    void create_valueWithMoreThanTwoDecimals_isRoundedAndStored() throws Exception {
        Long subjectId = subjectRepository.saveAndFlush(new Subject("Mathe")).getId();

        mockMvc.perform(post("/api/grades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectId\":" + subjectId + ",\"value\":4.567}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.value").value(4.57));

        assertThat(gradeRepository.findAll())
                .singleElement()
                .extracting(Grade::getValue)
                .isEqualTo(4.57);
    }

    @Test
    void create_unknownSubject_isCurrentlyAcceptedAndStored() throws Exception {
        mockMvc.perform(post("/api/grades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectId\":999,\"value\":4.5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subjectId").value(999))
                .andExpect(jsonPath("$.value").value(4.5));

        assertThat(gradeRepository.count()).isEqualTo(1);
        assertThat(subjectRepository.existsById(999L)).isFalse();
    }
}
