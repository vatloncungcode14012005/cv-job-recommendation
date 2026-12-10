package vn.tuyendung.backend.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.auth.service.JwtService;
import vn.tuyendung.backend.common.error.ApiError;
import vn.tuyendung.backend.common.error.TraceIdFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final TaiKhoanRepository taiKhoanRepository;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            TaiKhoanRepository taiKhoanRepository,
            ObjectMapper objectMapper
    ) {
        this.jwtService = jwtService;
        this.taiKhoanRepository = taiKhoanRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authorization != null
                && authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Jwt jwt = jwtService.parseAccessToken(
                        authorization.substring(BEARER_PREFIX.length()).trim()
                );
                Long accountId = Long.valueOf(jwt.getSubject());
                TaiKhoan account = taiKhoanRepository.findById(accountId).orElse(null);

                if (account != null && account.getStatus() == TrangThaiTaiKhoan.LOCKED) {
                    writeAccountLocked(response);
                    return;
                }

                if (account != null) {
                    // Vai trò lấy từ DB để thay đổi quyền/khoá tài khoản có hiệu lực ngay,
                    // không phụ thuộc claim "role" đã phát hành trong access token.
                    AuthenticatedUser principal = new AuthenticatedUser(
                            account.getAccountId(),
                            account.getEmail(),
                            account.getRole()
                    );
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    principal,
                                    null,
                                    List.of(new SimpleGrantedAuthority(
                                            "ROLE_" + account.getRole().name()
                                    ))
                            );
                    authentication.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request)
                    );
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
            catch (RuntimeException exception) {
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }

    private void writeAccountLocked(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(
                response.getOutputStream(),
                ApiError.of(
                        "AUTH_ACCOUNT_LOCKED",
                        "Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên.",
                        TraceIdFilter.currentOrCreateTraceId()
                )
        );
    }
}
