package edu.weatherstation.security.infrastructure;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.weatherstation.shared.api.ApiError;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ApiRequestLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MILLIS = 60_000;
    private static final int MAX_REQUEST_BYTES = 256 * 1024;
    private static final int MAX_TRACKED_CLIENTS = 10_000;
    private final int maxRequestsPerMinute;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final Window overflowWindow = new Window(0);

    public ApiRequestLimitFilter(@Value("${weather.security.rate-limit-per-minute:120}") int maxRequestsPerMinute,
            ObjectMapper objectMapper) {
        this.maxRequestsPerMinute = Math.max(1, maxRequestsPerMinute);
        this.objectMapper = objectMapper;
    }

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().equals("/actuator/health");
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            jakarta.servlet.FilterChain filterChain) throws IOException, jakarta.servlet.ServletException {
        long now = System.currentTimeMillis();
        String key = request.getRemoteAddr();
        Window window = windowFor(key, now);
        boolean allowed;
        synchronized (window) {
            if (now - window.startedAt >= WINDOW_MILLIS) {
                window.startedAt = now;
                window.requests = 0;
            }
            allowed = ++window.requests <= maxRequestsPerMinute;
        }
        if (!allowed) {
            response.setHeader("Retry-After", "60");
            writeError(response, 429, "RATE_LIMITED", "Request rate limit exceeded", request.getRequestURI());
            return;
        }
        if (hasBody(request)) {
            byte[] body = request.getInputStream().readNBytes(MAX_REQUEST_BYTES + 1);
            if (body.length > MAX_REQUEST_BYTES) {
                writeError(response, 413, "REQUEST_TOO_LARGE", "Request body exceeds 256 KiB", request.getRequestURI());
                return;
            }
            filterChain.doFilter(new BufferedBodyRequest(request, body), response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean hasBody(HttpServletRequest request) {
        return request.getMethod().equals("POST") || request.getMethod().equals("PUT") || request.getMethod().equals("PATCH");
    }

    private Window windowFor(String key, long now) {
        Window existing = windows.get(key);
        if (existing != null) return existing;
        if (windows.size() >= MAX_TRACKED_CLIENTS) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt > WINDOW_MILLIS * 2);
            if (windows.size() >= MAX_TRACKED_CLIENTS) return overflowWindow;
        }
        Window created = new Window(now);
        Window previous = windows.putIfAbsent(key, created);
        return previous == null ? created : previous;
    }

    private void writeError(HttpServletResponse response, int status, String code, String message, String path) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ApiError(Instant.now(), status, code, message, path));
    }

    private static final class Window {
        private volatile long startedAt;
        private int requests;
        private Window(long startedAt) { this.startedAt = startedAt; }
    }

    private static final class BufferedBodyRequest extends HttpServletRequestWrapper {
        private final byte[] body;
        private BufferedBodyRequest(HttpServletRequest request, byte[] body) { super(request); this.body = body; }
        @Override public ServletInputStream getInputStream() {
            ByteArrayInputStream input = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override public int read() { return input.read(); }
                @Override public int read(byte[] bytes, int offset, int length) { return input.read(bytes, offset, length); }
                @Override public boolean isFinished() { return input.available() == 0; }
                @Override public boolean isReady() { return true; }
                @Override public void setReadListener(ReadListener readListener) { }
            };
        }
        @Override public BufferedReader getReader() throws IOException {
            String encoding = getCharacterEncoding() == null ? "UTF-8" : getCharacterEncoding();
            return new BufferedReader(new InputStreamReader(getInputStream(), encoding));
        }
        @Override public int getContentLength() { return body.length; }
        @Override public long getContentLengthLong() { return body.length; }
    }
}
