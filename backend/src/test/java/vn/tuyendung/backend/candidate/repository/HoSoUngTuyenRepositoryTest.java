package vn.tuyendung.backend.candidate.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import com.fasterxml.jackson.databind.ObjectMapper;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.ApplicationListItem;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class HoSoUngTuyenRepositoryTest {

    private static final OffsetDateTime APPLIED_AT =
            OffsetDateTime.parse("2026-12-07T10:15:30+07:00");

    @Mock
    private JdbcTemplate jdbcTemplate;

    private HoSoUngTuyenRepository repository;

    @BeforeEach
    void setUp() {
        repository = new HoSoUngTuyenRepository(jdbcTemplate, new ObjectMapper());
    }

    @Test
    void findByProfileIdMapsJoinedJobAndCompany() {
        ResultSet resultSet = mock(ResultSet.class);
        try {
            when(resultSet.getLong("application_id")).thenReturn(55L);
            when(resultSet.getLong("job_id")).thenReturn(100L);
            when(resultSet.getString("title")).thenReturn("Backend Developer");
            when(resultSet.getString("company")).thenReturn("ACME");
            when(resultSet.getString("location")).thenReturn("Hà Nội");
            when(resultSet.getString("status")).thenReturn("INTERVIEW");
            when(resultSet.getObject("applied_at", OffsetDateTime.class)).thenReturn(APPLIED_AT);
            when(resultSet.getBigDecimal("match_score")).thenReturn(new BigDecimal("88.50"));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }

        when(jdbcTemplate.query(argThat(sql -> sql.contains("ho_so_cong_ty")), any(RowMapper.class), eq(2L)))
                .thenAnswer(invocation -> {
                    RowMapper<ApplicationListItem> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findByProfileId(2L)).containsExactly(new ApplicationListItem(
                55L, 100L, "Backend Developer", "ACME", "Hà Nội",
                TrangThaiUngTuyen.INTERVIEW, APPLIED_AT, new BigDecimal("88.50")));
    }

    @Test
    void findStatusMapsEnum() {
        when(jdbcTemplate.query(argThat(sql -> sql.contains("application_id = ? AND profile_id = ?")),
                any(RowMapper.class), eq(55L), eq(2L)))
                .thenAnswer(invocation -> {
                    RowMapper<TrangThaiUngTuyen> mapper = invocation.getArgument(1);
                    ResultSet resultSet = mock(ResultSet.class);
                    when(resultSet.getString("status")).thenReturn("VIEWED");
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThat(repository.findStatus(55L, 2L)).contains(TrangThaiUngTuyen.VIEWED);
    }

    @Test
    void withdrawUpdatesWithStatusGuard() {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-07T12:00:00+07:00");
        when(jdbcTemplate.update(argThat(sql -> sql.contains("SET status = 'WITHDRAWN'")),
                eq(now), eq(55L), eq(2L))).thenReturn(1);

        assertThat(repository.withdraw(55L, 2L, now)).isEqualTo(1);
    }
}
