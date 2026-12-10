package vn.tuyendung.backend.recommendation.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import vn.tuyendung.backend.recommendation.dto.JobCandidate;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class JobRecommendationRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private JobRecommendationRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JobRecommendationRepository(jdbcTemplate);
    }

    @Test
    void findProfileVectorLiteralReturnsStoredVector() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(7L)))
                .thenReturn(List.of("[0.1,0.2]"));

        assertThat(repository.findProfileVectorLiteral(7L)).contains("[0.1,0.2]");
    }

    @Test
    void findProfileVectorLiteralReturnsEmptyWhenProfileHasNoVector() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(7L)))
                .thenReturn(List.of());

        assertThat(repository.findProfileVectorLiteral(7L)).isEmpty();
    }

    @Test
    void findTopJobCandidatesMapsRowsAndPassesVectorForDistanceAndOrder() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("job_id")).thenReturn(42L);
            when(resultSet.getDouble("similarity")).thenReturn(0.875);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(anyString(), any(RowMapper.class),
                eq("[0.1,0.2]"), eq(7L), eq("[0.1,0.2]"), eq(30)))
                .thenAnswer(invocation -> {
                    RowMapper<JobCandidate> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        List<JobCandidate> result = repository.findTopJobCandidates("[0.1,0.2]", 7L, 30);

        assertThat(result).containsExactly(new JobCandidate(42L, 0.875));
    }
}
