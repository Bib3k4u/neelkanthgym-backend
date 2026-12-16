package com.neelkanthgym.crm.security;

import com.neelkanthgym.crm.common.error.ErrorCode;
import com.neelkanthgym.crm.common.error.GlobalExceptionHandler;
import com.neelkanthgym.crm.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * The website content endpoints are only for the gym website: its server sends a shared key in
 * {@code X-Website-Key}. With no key configured the endpoints stay closed rather than open.
 */
@Component
public class PublicSiteKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Website-Key";
    private static final String PREFIX = "/api/v1/public/";

    private final byte[] expected;
    private final JsonMapper json;

    public PublicSiteKeyFilter(AppProperties props, JsonMapper json) {
        String key = props.publicSite().apiKey();
        this.expected = key == null || key.isBlank() ? null : key.strip().getBytes(StandardCharsets.UTF_8);
        this.json = json;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(PREFIX) || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String given = request.getHeader(HEADER);
        if (expected != null && given != null
                && MessageDigest.isEqual(expected, given.strip().getBytes(StandardCharsets.UTF_8))) {
            chain.doFilter(request, response);
            return;
        }
        ProblemDetail pd = GlobalExceptionHandler.problem(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED,
                "A valid website key is required", null);
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(response.getWriter(), pd);
    }
}
