package vn.tuyendung.backend.recommendation.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;

import com.fasterxml.jackson.databind.ObjectMapper;

import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository.CachedRecommendation;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class RecommendationCacheRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private RecommendationCacheRepository repository;

    @BeforeEach
    void setUp() {
        repository = new RecommendationCacheRepository(jdbcTemplate, new ObjectMapper());
    }

    @Test
    void findValidMapsScoreAndSkillsJson() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("job_id")).thenReturn(7L);
            when(resultSet.getBigDecimal("score")).thenReturn(new BigDecimal("88.50"));
            when(resultSet.getString("matched_skills")).thenReturn("[\"Java\",\"Spring\"]");
            when(resultSet.getString("missing_skills")).thenReturn("[\"Docker\"]");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("ket_qua_goi_y")), any(RowMapper.class),
                eq(2L), any(OffsetDateTime.class), eq(10)))
                .thenAnswer(invocation -> {
                    RowMapper<CachedRecommendation> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        List<CachedRecommendation> rows = repository.findValid(2L, OffsetDateTime.now(), 10);

        assertThat(rows).containsExactly(new CachedRecommendation(
                7L, new BigDecimal("88.50"), List.of("Java", "Spring"), List.of("Docker")));
    }

    @Test
    void findValidReturnsEmptyForNonPositiveLimit() {
        assertThat(repository.findValid(2L, OffsetDateTime.now(), 0)).isEmpty();
    }

    @Test
    void replaceExpiresOldRowsThenUpsertsNewOnes() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-07T10:00:00+07:00");

        repository.replace(2L, "model-x", List.of(
                new CachedRecommendation(7L, new BigDecimal("90.00"), List.of("Java"), List.of("Docker"))),
                now.plusMinutes(30), now);

        verify(jdbcTemplate).update(argThat(sql -> sql.contains("updated_at")), eq(now), eq(now),
                eq(2L), eq(now));
        verify(jdbcTemplate).batchUpdate(
                argThat(sql -> sql.contains("ON CONFLICT (profile_id, job_id)")),
                anyList(), anyInt(), any(ParameterizedPreparedStatementSetter.class));
    }

    @Test
    void replaceWritesJsonSkillsIntoStatement() throws Exception {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-07T10:00:00+07:00");

        repository.replace(2L, "model-x", List.of(
                new CachedRecommendation(7L, new BigDecimal("90.00"), List.of("Java"), List.of("Docker"))),
                now.plusMinutes(30), now);

        ArgumentCaptor<ParameterizedPreparedStatementSetter<CachedRecommendation>> captor =
                ArgumentCaptor.forClass(ParameterizedPreparedStatementSetter.class);
        verify(jdbcTemplate).batchUpdate(
                anyString(), anyList(), anyInt(), captor.capture());

        PreparedStatement statement = mock(PreparedStatement.class);
        captor.getValue().setValues(statement,
                new CachedRecommendation(7L, new BigDecimal("90.00"), List.of("Java"), List.of("Docker")));

        verify(statement).setLong(1, 2L);
        verify(statement).setLong(2, 7L);
        verify(statement).setString(4, "[\"Java\"]");
        verify(statement).setString(5, "[\"Docker\"]");
        verify(statement).setString(6, "model-x");
    }

    @Test
    void replaceSkipsUpsertWhenListEmpty() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-07T10:00:00+07:00");

        repository.replace(2L, "model-x", List.of(), now.plusMinutes(30), now);

        verify(jdbcTemplate).update(anyString(), any(), any(), any(), any());
        verify(jdbcTemplate, org.mockito.Mockito.never())
                .batchUpdate(anyString(), anyList(), anyInt(), any(ParameterizedPreparedStatementSetter.class));
    }

    @Test
    void expireAllUpdatesEveryLiveRow() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-07T10:00:00+07:00");
        when(jdbcTemplate.update(argThat(sql -> sql.contains("expires_at IS NULL OR expires_at > ?")),
                eq(now), eq(now), eq(now))).thenReturn(4);

        assertThat(repository.expireAll(now)).isEqualTo(4);
    }
}
