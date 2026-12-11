package app.regor.backend;

import app.regor.backend.ApiExceptions.UnauthorizedException;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;



import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    public static final String ATTRIBUTE = "regor.authenticatedUser";
    private static final String PREFIX = "Bearer ";

    private final AuthService authService;
    private final UserStatusService userStatusService;

    public AuthInterceptor(AuthService authService, UserStatusService userStatusService) {
        this.authService = authService;
        this.userStatusService = userStatusService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(PREFIX)) {
            throw new UnauthorizedException("Missing bearer token");
        }
        String token = header.substring(PREFIX.length()).strip();
        if (token.isEmpty()) {
            throw new UnauthorizedException("Missing bearer token");
        }
        AuthenticatedUser user = authService.authenticate(token);
        userStatusService.assertActive(user.id());
        request.setAttribute(ATTRIBUTE, user);
        return true;
    }
}
