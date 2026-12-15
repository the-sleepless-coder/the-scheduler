package scheduler.config

import java.time.Clock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.ProviderManager
import org.springframework.security.authentication.dao.DaoAuthenticationProvider
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import scheduler.exception.SecurityExceptionHandler
import scheduler.filter.JwtAuthenticationFilter
import scheduler.filter.CookieAuthenticationFilter
import scheduler.repository.UserRepository
import scheduler.support.BcryptPasswordEncoder
import scheduler.support.JwtTokenProvider

@Configuration
@EnableConfigurationProperties(AuthProperties::class, GoogleOAuthProperties::class)
class SecurityConfig {
    @Bean
    fun authenticationClock(): Clock = Clock.systemUTC()

    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return BcryptPasswordEncoder()
    }

    // authentication manager에서 user 정보, passwordEncoder 이용.
    @Bean
    fun authenticationManager(
        userDetailsService: UserDetailsService,
        passwordEncoder: PasswordEncoder,
    ): AuthenticationManager {
        val authenticationProvider = DaoAuthenticationProvider(userDetailsService)
        authenticationProvider.setPasswordEncoder(passwordEncoder)
        return ProviderManager(authenticationProvider)
    }

    @Bean
    @Order(2)
    fun securityFilterChain(
        http: HttpSecurity,
        jwtTokenProvider: JwtTokenProvider,
        userRepository: UserRepository,
        securityExceptionHandler: SecurityExceptionHandler,
        authProperties: AuthProperties,
    ): SecurityFilterChain {
        // public Paths에 열어둘 페이지 기록.
        val publicPaths = arrayOf("/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
            "/api/auth/google/result", "/api/auth/google/login", "/api/auth/google/signup", "/api/auth/google/cancel")
        val cookiePaths = publicPaths.toSet() + setOf("/api/auth/google/link/start", "/api/auth/google/link")
        val cors = CorsConfiguration().apply {
            allowedOrigins = authProperties.allowedOrigins
            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf(HttpHeaders.CONTENT_TYPE, HttpHeaders.AUTHORIZATION, "X-Requested-With")
            exposedHeaders = listOf(HttpHeaders.WWW_AUTHENTICATE)
            allowCredentials = true
        }
        val corsSource = UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", cors)
        }

        val jwtAuthenticationFilter = JwtAuthenticationFilter(jwtTokenProvider, userRepository, publicPaths.toSet())
        val cookieAuthenticationFilter = CookieAuthenticationFilter(cookiePaths, securityExceptionHandler)

        // 닫아둔 일부 페이지에서 허용할 페이지,
        // 그 외 모든 페이지는 열어둘 것.
        return http.csrf { it.disable() }
            .cors { it.configurationSource(corsSource) }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers(HttpMethod.POST, *publicPaths).permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/auth/google/options").permitAll()
                    .requestMatchers("/admin/**", "/api/**").authenticated()
                    .anyRequest().permitAll()
            }
            .exceptionHandling {
                it.authenticationEntryPoint(securityExceptionHandler)
                    .accessDeniedHandler(securityExceptionHandler)
            }
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)
            .addFilterBefore(cookieAuthenticationFilter, JwtAuthenticationFilter::class.java)
            .build()
    }
}
