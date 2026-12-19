package picklab.backend.admin.auth

import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.util.matcher.RegexRequestMatcher
import org.springframework.web.filter.OncePerRequestFilter
import picklab.backend.auth.domain.AuthException
import picklab.backend.auth.infrastructure.AccessTokenProvider
import picklab.backend.common.model.ErrorCode

class AdminAuthenticationFilter(
    private val accessTokenProvider: AccessTokenProvider,
    private val adminAuthenticationService: AdminAuthenticationService,
) : OncePerRequestFilter() {
    private val loginRequest = RegexRequestMatcher("/v1/admin/auth/login/?", "POST")

    override fun shouldNotFilter(request: HttpServletRequest): Boolean = loginRequest.matches(request)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val token =
            request
                .getHeader("Authorization")
                ?.takeIf { it.startsWith("Bearer ") }
                ?.substring(7)
                ?.takeIf { it.isNotBlank() }
        if (token != null) {
            try {
                if (accessTokenProvider.getTokenType(token) != AccessTokenProvider.ADMIN_TOKEN_TYPE) {
                    throw AuthException(ErrorCode.INVALID_TOKEN)
                }
                val id =
                    accessTokenProvider.getSubject(token).toLongOrNull()
                        ?: throw AuthException(ErrorCode.INVALID_TOKEN)
                if (!adminAuthenticationService.isActive(id)) throw AuthException(ErrorCode.UNAUTHORIZED)

                val context = SecurityContextHolder.createEmptyContext()
                context.authentication =
                    UsernamePasswordAuthenticationToken(
                        AdminPrincipal(id),
                        null,
                        listOf(SimpleGrantedAuthority("ROLE_ADMIN")),
                    )
                SecurityContextHolder.setContext(context)
            } catch (_: ExpiredJwtException) {
                throw AuthException(ErrorCode.TOKEN_EXPIRED)
            } catch (_: JwtException) {
                throw AuthException(ErrorCode.INVALID_TOKEN)
            }
        }
        filterChain.doFilter(request, response)
    }
}

data class AdminPrincipal(
    val id: Long,
)
