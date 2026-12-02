package scheduler.filter

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import scheduler.model.dto.CustomUserDetails
import scheduler.repository.UserRepository
import scheduler.support.JwtTokenProvider

class JwtAuthenticationFilter(
    private val jwtTokenProvider: JwtTokenProvider,
    private val userRepository: UserRepository,
    private val publicPaths: Set<String>,
) : OncePerRequestFilter() {
    // filter 하지 말아야 할 것.
    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        request.method == "POST" && request.servletPath in publicPaths

    // 인증 통해서 filter해야할 것.
    override fun doFilterInternal(
        request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain,
    ) {
        val token = request.getHeader("Authorization")?.takeIf { it.startsWith("Bearer ") }
            ?.removePrefix("Bearer ")
        if (!token.isNullOrEmpty()) {
            val userId = jwtTokenProvider.readAccessToken(token)
            val user = userId?.let { userRepository.findByIdAndDeletedAtIsNull(it) }
            if (user == null) {
                request.setAttribute("invalidToken", true)
            } else {
                val userDetails = CustomUserDetails(user).apply { eraseCredentials() }
                val authentication = UsernamePasswordAuthenticationToken.authenticated(userDetails, null, userDetails.authorities)
                val context = SecurityContextHolder.createEmptyContext()
                context.authentication = authentication
                SecurityContextHolder.setContext(context)
            }
        }
        chain.doFilter(request, response)
    }
}
