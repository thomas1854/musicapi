package thomas.musicapi.config;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import thomas.musicapi.exception.ErrorCode;
import thomas.musicapi.service.JwtService;

import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    public JwtAuthenticationFilter(JwtService jwtService, UserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    public boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(@NotNull HttpServletRequest httpServletRequest, @NotNull HttpServletResponse httpServletResponse, @NotNull FilterChain filterChain)
            throws ServletException, IOException {
        final String authHeader = httpServletRequest.getHeader("Authorization");
        final String jwt;
        final String username;

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(httpServletRequest, httpServletResponse);
            return;
        }

        jwt = authHeader.substring(7);

        try
        {
            username = jwtService.extractUsername(jwt);
        }
        catch (JwtException | IllegalArgumentException e)
        {
            logger.warn("JWT rejected: " + e.getMessage());
            writeUnauthorized(httpServletResponse, ErrorCode.INVALID_CREDENTIALS, "Invalid token");
            return;
        }

        if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try
            {
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(authToken);
            }
            catch (JwtException | IllegalArgumentException e)
            {
                logger.warn("JWT rejected: " + e.getMessage());
                writeUnauthorized(httpServletResponse, ErrorCode.INVALID_CREDENTIALS, "Invalid token");
                return;
            }
        }
        filterChain.doFilter(httpServletRequest, httpServletResponse);
    }

    private void writeUnauthorized(HttpServletResponse response, ErrorCode code, String message) throws IOException {
        response.setStatus(code.status.value());
        response.setContentType("application/json");
        response.getWriter().write(
                "{\"code\": \"" + code.name() + "\", \"message\": \"" + message + "\"}");
    }
}

