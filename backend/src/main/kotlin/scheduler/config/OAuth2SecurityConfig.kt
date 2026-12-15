package scheduler.config

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.context.NullSecurityContextRepository
import org.springframework.security.web.savedrequest.NullRequestCache
import org.springframework.web.servlet.HandlerExceptionResolver
import scheduler.handler.OAuth2FailureHandler
import scheduler.handler.OAuth2SuccessHandler
import scheduler.support.GoogleAuthorizationRequestResolver
import scheduler.support.GoogleOAuthSession

@Configuration
@ConditionalOnProperty(prefix = "scheduler.google", name = ["enabled"], havingValue = "true")
class OAuth2SecurityConfig {
    @Bean
    fun googleClientRegistrations(properties: GoogleOAuthProperties): ClientRegistrationRepository =
        InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
            .clientId(properties.clientId).clientSecret(properties.clientSecret)
            .redirectUri(properties.redirectUri).scope("openid", "email", "profile").build())

    @Bean
    @Order(1)
    fun googleSecurityFilterChain(
        http: HttpSecurity,
        registrations: ClientRegistrationRepository,
        properties: GoogleOAuthProperties,
        session: GoogleOAuthSession,
        @Qualifier("handlerExceptionResolver") exceptionResolver: HandlerExceptionResolver,
    ): SecurityFilterChain {
        val authorizedClients = HttpSessionOAuth2AuthorizedClientRepository()
        return http
            .securityMatcher("/oauth2/authorization/google", "/login/oauth2/code/google")
            .authorizeHttpRequests { it.anyRequest().permitAll() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED) }
            .securityContext { it.securityContextRepository(NullSecurityContextRepository()) }
            .requestCache { it.requestCache(NullRequestCache()) }
            .oauth2Login {
                it.authorizationEndpoint { endpoint ->
                    endpoint.authorizationRequestResolver(GoogleAuthorizationRequestResolver(registrations, session))
                }
                it.authorizedClientRepository(authorizedClients)
                it.securityContextRepository(NullSecurityContextRepository())
                it.successHandler(OAuth2SuccessHandler(session, properties, authorizedClients, exceptionResolver))
                it.failureHandler(OAuth2FailureHandler(session, properties))
            }
            .build()
    }
}
