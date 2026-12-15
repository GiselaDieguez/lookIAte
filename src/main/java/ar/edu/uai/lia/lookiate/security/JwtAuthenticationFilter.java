package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.model.User;
import ar.edu.uai.lia.lookiate.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Lee "Authorization: Bearer &lt;token&gt;", valida el JWT y deja al usuario en el
 * SecurityContext. Si el token falta o no es válido no autentica: el endpoint
 * protegido responde 401 desde SecurityConfig.
 *
 * No es un @Component a propósito: así Spring Boot no lo registra además como
 * filtro global del servlet (se ejecutaría dos veces).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            authenticate(header.substring(BEARER.length()).trim());
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        try {
            JwtService.TokenClaims claims = jwtService.parse(token);
            String userId = claims.userId();
            // Un usuario borrado o desactivado no puede seguir usando un token viejo, ni
            // tampoco un token emitido antes de su último cambio de contraseña.
            User user = userRepository.findById(userId)
                    .filter(User::isActive)
                    .filter(u -> u.credentialsVersion() == claims.credentialsVersion())
                    .orElse(null);
            if (user == null) {
                return;
            }
            // Los permisos se leen en cada request (no van en el token): si un administrador
            // cambia los grupos de alguien, el cambio aplica en la próxima llamada.
            // Con una contraseña temporal (blanqueo) no tiene permisos: solo puede ver sus datos
            // y cambiar la contraseña (/auth/**).
            List<SimpleGrantedAuthority> authorities = user.requiresPasswordChange() ? List.of()
                    : user.getPermissions().stream()
                    .map(SimpleGrantedAuthority::new)
                    .toList();
            var authentication = new UsernamePasswordAuthenticationToken(
                    new AuthenticatedUser(userId), null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException | IllegalArgumentException e) {
            SecurityContextHolder.clearContext();
        }
    }
}
