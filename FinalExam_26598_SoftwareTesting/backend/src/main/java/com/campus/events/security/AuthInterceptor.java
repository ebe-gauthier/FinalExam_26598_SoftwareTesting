package com.campus.events.security;

import com.campus.events.model.Role;
import com.campus.events.model.User;
import com.campus.events.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/** Authenticates the bearer token and enforces role-based access control on @Auth endpoints. */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {
    public static final String USER_ATTR = "currentUser";

    private final JwtService jwt;
    private final UserRepository users;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if (!(handler instanceof HandlerMethod hm)) return true;
        Auth auth = hm.getMethodAnnotation(Auth.class);
        if (auth == null) auth = hm.getBeanType().getAnnotation(Auth.class);
        String header = req.getHeader("Authorization");
        boolean hasToken = header != null && header.startsWith("Bearer ");

        if (auth == null && !hasToken) return true; // public endpoint

        if (!hasToken) throw ApiException.unauthorized("Authentication required");
        String userId = jwt.verifyAndGetUserId(header.substring(7));
        User user = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Account not found"));
        if (user.isDeleted()) throw ApiException.unauthorized("Account not found");
        if ("SUSPENDED".equals(user.getStatus())) throw ApiException.forbidden("This account has been suspended");
        req.setAttribute(USER_ATTR, user);

        if (auth != null && auth.value().length > 0) {
            Role role = user.getRole();
            if (Arrays.stream(auth.value()).noneMatch(r -> r == role)) {
                throw ApiException.forbidden("You do not have permission to perform this action");
            }
        }
        return true;
    }
}
