package vn.tuyendung.backend.candidate.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository.JobSimilarity;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository.LatestAction;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository.SavedJobRow;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class PhanHoiRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private PhanHoiRepository repository;

    @BeforeEach
    void setUp() {
        repository = new PhanHoiRepository(jdbcTemplate);
    }

    @Test
    void insertEventReturnsGeneratedId() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-08T10:15:30+07:00");
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql.contains("INSERT INTO phan_hoi")),
                eq(Long.class), eq(2L), eq(100L), eq("SAVE"), eq(now), eq(now)))
                .thenReturn(42L);

        assertThat(repository.insertEvent(2L, 100L, HanhDongPhanHoi.SAVE, now)).isEqualTo(42L);
    }

    @Test
    void findSavedJobsMapsJoinedRow() {
        OffsetDateTime savedAt = OffsetDateTime.parse("2026-12-08T10:00:00+07:00");
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("job_id")).thenReturn(100L);
            when(resultSet.getString("title")).thenReturn("Backend Developer");
            when(resultSet.getString("company_name")).thenReturn("ACME");
            when(resultSet.getString("logo_url")).thenReturn("logo.png");
            when(resultSet.getString("location")).thenReturn("Hà Nội");
            when(resultSet.getString("work_type")).thenReturn("FULLTIME");
            when(resultSet.getBigDecimal("salary_min")).thenReturn(new BigDecimal("1500"));
            when(resultSet.getBigDecimal("salary_max")).thenReturn(new BigDecimal("2500"));
            when(resultSet.getDate("deadline")).thenReturn(java.sql.Date.valueOf("2026-12-30"));
            when(resultSet.getObject("industry_id", Long.class)).thenReturn(3L);
            when(resultSet.getString("industry_name")).thenReturn("IT");
            when(resultSet.getObject("saved_at", OffsetDateTime.class)).thenReturn(savedAt);
            when(resultSet.getBoolean("is_open")).thenReturn(true);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(
                argThat(sql -> sql.contains("DISTINCT ON (job_id)")),
                any(RowMapper.class), eq(2L)))
                .thenAnswer(invocation -> {
                    RowMapper<SavedJobRow> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findSavedJobs(2L)).containsExactly(new SavedJobRow(
                100L, "Backend Developer", "ACME", "logo.png", "Hà Nội", "FULLTIME",
                new BigDecimal("1500"), new BigDecimal("2500"), LocalDate.parse("2026-12-30"),
                3L, "IT", savedAt, true));
    }

    @Test
    void findSavedJobsReturnsEmptyForNullProfile() {
        assertThat(repository.findSavedJobs(null)).isEmpty();
    }

    @Test
    void findLatestActionsMapsLatestActionPerJob() {
        ResultSet first = mock(ResultSet.class);
        ResultSet second = mock(ResultSet.class);
        try {
            when(first.getLong("job_id")).thenReturn(100L);
            when(first.getString("action")).thenReturn("SAVE");
            when(second.getLong("job_id")).thenReturn(101L);
            when(second.getString("action")).thenReturn("SKIP");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(
                argThat(sql -> sql.contains("DISTINCT ON (job_id)")
                        && sql.contains("created_at >=")
                        && sql.contains("job_id IN (?,?)")),
                any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<LatestAction> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(first, 0), mapper.mapRow(second, 1));
                });

        Map<Long, HanhDongPhanHoi> result = repository.findLatestActions(
                2L,
                List.of(100L, 101L),
                OffsetDateTime.parse("2026-11-08T00:00:00+07:00"));

        assertThat(result)
                .containsEntry(100L, HanhDongPhanHoi.SAVE)
                .containsEntry(101L, HanhDongPhanHoi.SKIP);
    }

    @Test
    void findLatestActionsReturnsEmptyWithoutQuery() {
        assertThat(repository.findLatestActions(2L, List.of(),
                OffsetDateTime.parse("2026-11-08T00:00:00+07:00"))).isEmpty();
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void findMaxSimilarityToPositiveJobsMapsSimilarityPerJob() {
        ResultSet row = mock(ResultSet.class);
        try {
            when(row.getLong("job_id")).thenReturn(100L);
            when(row.getObject("max_similarity")).thenReturn(0.84);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(
                argThat(sql -> sql.contains("WITH positive_jobs AS")
                        && sql.contains("MAX(1 - (c.vector <=> p.vector))")),
                any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<JobSimilarity> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(row, 0));
                });

        Map<Long, Double> result = repository.findMaxSimilarityToPositiveJobs(
                2L, List.of(100L, 101L), OffsetDateTime.parse("2026-11-08T00:00:00+07:00"));

        assertThat(result).containsEntry(100L, 0.84);
    }
}
