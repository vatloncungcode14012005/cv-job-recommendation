package vn.tuyendung.backend.recommendation.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.CandidateSkillData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.FallbackJobData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSkillData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSummaryData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.ProfileData;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class RecommendationDataRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private RecommendationDataRepository repository;

    @BeforeEach
    void setUp() {
        repository = new RecommendationDataRepository(jdbcTemplate);
    }

    @Test
    void findProfileMapsColumns() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getString("location")).thenReturn("Hà Nội");
            when(resultSet.getBigDecimal("desired_salary_min")).thenReturn(new BigDecimal("20000000"));
            when(resultSet.getString("work_type")).thenReturn("FULLTIME");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("ho_so_ung_vien")), any(RowMapper.class), eq(7L)))
                .thenAnswer(invocation -> {
                    RowMapper<ProfileData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        Optional<ProfileData> profile = repository.findProfile(7L);

        assertThat(profile).contains(new ProfileData("Hà Nội", 20_000_000L, "FULLTIME"));
    }

    @Test
    void findProfileReturnsEmptyWhenNoRow() {
        when(jdbcTemplate.query(argThat(sql -> sql.contains("ho_so_ung_vien")), any(RowMapper.class), eq(7L)))
                .thenReturn(List.of());

        assertThat(repository.findProfile(7L)).isEmpty();
    }

    @Test
    void findSkillsMapsNullableCategory() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getBigDecimal("category_id")).thenReturn(null);
            when(resultSet.getString("skill_name")).thenReturn("Giao tiếp");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("ky_nang_ung_vien")), any(RowMapper.class), eq(7L)))
                .thenAnswer(invocation -> {
                    RowMapper<CandidateSkillData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findSkills(7L))
                .containsExactly(new CandidateSkillData(null, "Giao tiếp"));
    }

    @Test
    void findJobsUsesInClauseAndMapsColumns() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("job_id")).thenReturn(5L);
            when(resultSet.getBigDecimal("min_experience")).thenReturn(new BigDecimal("2.0"));
            when(resultSet.getString("job_level")).thenReturn("MID");
            when(resultSet.getString("location")).thenReturn("Hà Nội");
            when(resultSet.getBigDecimal("salary_max")).thenReturn(new BigDecimal("30000000"));
            when(resultSet.getString("work_type")).thenReturn("FULLTIME");
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("tin_tuyen_dung")), any(RowMapper.class),
                eq(5L), eq(6L)))
                .thenAnswer(invocation -> {
                    RowMapper<JobData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        List<JobData> jobs = repository.findJobs(List.of(5L, 6L));

        assertThat(jobs).containsExactly(new JobData(
                5L, new BigDecimal("2.0"), "MID", "Hà Nội", new BigDecimal("30000000"), "FULLTIME"));
    }

    @Test
    void findJobSkillsMapsJoinedCatalogName() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("job_id")).thenReturn(5L);
            when(resultSet.getBigDecimal("category_id")).thenReturn(new BigDecimal("1"));
            when(resultSet.getString("name")).thenReturn("Java");
            when(resultSet.getBigDecimal("weight")).thenReturn(null);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("tin_ky_nang")), any(RowMapper.class),
                eq(5L)))
                .thenAnswer(invocation -> {
                    RowMapper<JobSkillData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findJobSkills(List.of(5L)))
                .containsExactly(new JobSkillData(5L, 1L, "Java", null));
    }

    @Test
    void findExperiencesMapsNullableEndDate() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getDate("start_date")).thenReturn(Date.valueOf("2020-01-01"));
            when(resultSet.getDate("end_date")).thenReturn(null);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("kinh_nghiem")), any(RowMapper.class), eq(7L)))
                .thenAnswer(invocation -> {
                    RowMapper<RecommendationDataRepository.ExperienceData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findExperiences(7L))
                .containsExactly(new RecommendationDataRepository.ExperienceData(
                        java.time.LocalDate.of(2020, 1, 1), null));
    }

    @Test
    void findJobSummariesMapsCompanyAndDeadline() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("job_id")).thenReturn(5L);
            when(resultSet.getString("title")).thenReturn("Backend Developer");
            when(resultSet.getString("company")).thenReturn("ACME");
            when(resultSet.getDate("deadline")).thenReturn(Date.valueOf("2026-12-31"));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("ho_so_cong_ty")), any(RowMapper.class), eq(5L)))
                .thenAnswer(invocation -> {
                    RowMapper<JobSummaryData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findJobSummaries(List.of(5L))).containsExactly(new JobSummaryData(
                5L, "Backend Developer", "ACME", java.time.LocalDate.of(2026, 12, 31)));
    }

    @Test
    void findJobSummariesReturnsEmptyForEmptyIds() {
        assertThat(repository.findJobSummaries(List.of())).isEmpty();
    }

    @Test
    void findLatestOpenJobsUsesApprovedAtOrderAndLimit() {
        ResultSet resultSet = fallbackResultSet();

        when(jdbcTemplate.query(argThat(sql -> sql.contains("t.approved_at DESC")), any(RowMapper.class), eq(5)))
                .thenAnswer(invocation -> {
                    RowMapper<FallbackJobData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findLatestOpenJobs(5)).containsExactly(fallbackJob());
    }

    @Test
    void findMostViewedOpenJobsUsesViewCountOrder() {
        ResultSet resultSet = fallbackResultSet();

        when(jdbcTemplate.query(argThat(sql -> sql.contains("t.view_count DESC")), any(RowMapper.class), eq(5)))
                .thenAnswer(invocation -> {
                    RowMapper<FallbackJobData> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findMostViewedOpenJobs(5)).containsExactly(fallbackJob());
    }

    @Test
    void findFallbackJobsReturnsEmptyForNonPositiveLimit() {
        assertThat(repository.findLatestOpenJobs(0)).isEmpty();
        assertThat(repository.findMostViewedOpenJobs(-1)).isEmpty();
    }

    private static ResultSet fallbackResultSet() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("job_id")).thenReturn(5L);
            when(resultSet.getString("title")).thenReturn("Backend Developer");
            when(resultSet.getString("company")).thenReturn("ACME");
            when(resultSet.getString("location")).thenReturn("Ha Noi");
            when(resultSet.getBigDecimal("salary_min")).thenReturn(new BigDecimal("10000000"));
            when(resultSet.getBigDecimal("salary_max")).thenReturn(new BigDecimal("20000000"));
            when(resultSet.getDate("deadline")).thenReturn(Date.valueOf("2026-12-31"));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
        return resultSet;
    }

    private static FallbackJobData fallbackJob() {
        return new FallbackJobData(
                5L, "Backend Developer", "ACME", "Ha Noi",
                new BigDecimal("10000000"), new BigDecimal("20000000"),
                java.time.LocalDate.of(2026, 12, 31));
    }
}
