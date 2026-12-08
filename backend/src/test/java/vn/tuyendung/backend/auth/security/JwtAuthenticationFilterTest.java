package vn.tuyendung.backend.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.service.JwtService;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private FilterChain filterChain;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(jwtService, taiKhoanRepository, new ObjectMapper());
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void usesRoleFromDatabaseInsteadOfTokenClaim() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(
                account(1L, VaiTroTaiKhoan.EMPLOYER, TrangThaiTaiKhoan.ACTIVE)
        ));

        MockHttpServletResponse response = run("Bearer token");

        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_EMPLOYER");
        assertThat(response.getStatus()).isEqualTo(200);
        verify(filterChain).doFilter(any(), any());
    }

    @Test
    void rejectsLockedAccountEvenWithValidToken() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("1", "CANDIDATE"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(
                account(1L, VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.LOCKED)
        ));

        MockHttpServletResponse response = run("Bearer token");

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8))
                .contains("AUTH_ACCOUNT_LOCKED");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void ignoresInvalidTokenAndContinuesChain() throws Exception {
        when(jwtService.parseAccessToken("bad")).thenThrow(new IllegalArgumentException("bad token"));

        run("Bearer bad");

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(any(), any());
    }

    @Test
    void ignoresUnknownAccount() throws Exception {
        when(jwtService.parseAccessToken("token")).thenReturn(jwt("99", "CANDIDATE"));
        when(taiKhoanRepository.findById(99L)).thenReturn(Optional.empty());

        run("Bearer token");

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(any(), any());
    }

    @Test
    void skipsWhenNoAuthorizationHeader() throws Exception {
        run(null);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(jwtService, never()).parseAccessToken(anyString());
        verify(filterChain).doFilter(any(), any());
    }

    private MockHttpServletResponse run(String authorization) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/auth/me");
        if (authorization != null) {
            request.addHeader(HttpHeaders.AUTHORIZATION, authorization);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, filterChain);
        return response;
    }

    private Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .claim("email", "user@example.com")
                .claim("role", role)
                .build();
    }

    private TaiKhoan account(Long id, VaiTroTaiKhoan role, TrangThaiTaiKhoan status) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(id);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(status);
        return account;
    }
}
