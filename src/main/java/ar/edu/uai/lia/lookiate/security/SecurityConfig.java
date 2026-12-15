package ar.edu.uai.lia.lookiate.security;

import ar.edu.uai.lia.lookiate.repository.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.config.Customizer;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;

import static ar.edu.uai.lia.lookiate.security.permission.Permissions.*;
import java.util.List;

/**
 * Reglas de acceso (Fase 6.2):
 * <ul>
 *   <li>Públicos: /auth/register, /auth/login, la recuperación de contraseña y la lectura de outfits públicos (CU-007).</li>
 *   <li>Cada área exige un permiso (ver Permissions); el resto, solo un JWT válido.</li>
 *   <li>Qué recurso puede tocar cada usuario lo controla {@link AccessGuard} en los controllers.</li>
 * </ul>
 * API sin estado: sin sesión ni cookies, por eso CSRF queda desactivado.
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
                                                   UserRepository userRepository) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/auth/register", "/auth/login",
                                "/auth/password/forgot", "/auth/password/reset").permitAll()
                        .requestMatchers(HttpMethod.GET, "/outfit/public", "/outfit/public/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/health", "/wake").permitAll()
                        // Respuestas de error de Spring (ResponseStatusException, 404, etc.).
                        .requestMatchers("/error").permitAll()
                        // Permisos (módulo de seguridad, patrón Composite): cada área exige un permiso
                        // que el usuario recibe a través de sus grupos.
                        .requestMatchers("/admin/users/**").hasAuthority(USUARIOS_GESTIONAR)
                        .requestMatchers("/admin/backups/**", "/admin/backups").hasAuthority(BACKUP_GESTIONAR)
                        .requestMatchers("/admin/reports/**").hasAuthority(REPORTES_VER)
                        .requestMatchers("/admin/bitacora/**", "/admin/bitacora").hasAuthority(BITACORA_VER)
                        // Restaurar una versión modifica al usuario: lo hace quien administra usuarios.
                        .requestMatchers(HttpMethod.POST, "/admin/audit/**").hasAuthority(USUARIOS_GESTIONAR)
                        .requestMatchers("/admin/audit/**").hasAuthority(AUDITORIA_VER)
                        .requestMatchers("/admin/groups/**", "/admin/permissions/**").hasAuthority(GRUPOS_GESTIONAR)
                        .requestMatchers("/garment/**", "/wardrobe/**").hasAuthority(ARMARIO_GESTIONAR)
                        .requestMatchers("/chat/**", "/outfit/generate", "/outfit/alternative",
                                "/outfit/*/alternative").hasAuthority(IA_GENERAR)
                        .requestMatchers("/outfit/*/like", "/outfit/*/copy").hasAuthority(EXPLORAR_INTERACTUAR)
                        .requestMatchers("/outfit/**").hasAuthority(OUTFIT_GESTIONAR)
                        .requestMatchers("/user/**").hasAuthority(PERFIL_GESTIONAR)
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Necesitás iniciar sesión (token ausente, inválido o vencido)"))
                        .accessDeniedHandler((request, response, ex) ->
                                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                                        "No tenés permiso para este recurso")))
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userRepository),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * El login es propio (AuthService + JWT). Este bean vacío evita que Spring Boot
     * cree un usuario "user" con contraseña generada que no se usa.
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return username -> {
            throw new UsernameNotFoundException(username);
        };
    }

    /**
     * CORS (Fase 7.6): solo hace falta para la app corriendo en un navegador
     * (flutter run -d chrome o la demo web). La app nativa no lo usa.
     * Orígenes en app.cors.allowed-origin-patterns, separados por coma.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}") List<String> origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\"}");
    }
}
