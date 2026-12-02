package scheduler.filter

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.filter.OncePerRequestFilter
import scheduler.exception.SecurityExceptionHandler

class CookieAuthenticationFilter(
    private val paths: Set<String>,
    private val exceptionHandler: SecurityExceptionHandler,
) : OncePerRequestFilter() {
    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        request.method != "POST" || request.servletPath !in paths

    override fun doFilterInternal(
        request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain,
    ) {
        // 이 헤더는 HTML form으로 보낼 수 없으며, 다른 Origin의 JS 요청은 CORS 사전 검사를 거친다.
        if (request.getHeader("X-Requested-With") != "XMLHttpRequest") {
            exceptionHandler.handle(request, response, AccessDeniedException("Missing cookie authentication header"))
            return
        }
        chain.doFilter(request, response)
    }
}
