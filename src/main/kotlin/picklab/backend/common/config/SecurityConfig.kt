package picklab.backend.common.config

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.util.matcher.OrRequestMatcher
import org.springframework.security.web.util.matcher.RegexRequestMatcher
import picklab.backend.admin.auth.AdminAuthenticationFilter
import picklab.backend.admin.auth.AdminAuthenticationService
import picklab.backend.auth.infrastructure.AccessTokenProvider
import picklab.backend.auth.infrastructure.JwtAccessDeniedHandler
import picklab.backend.auth.infrastructure.JwtAuthenticationEntryPoint
import picklab.backend.auth.infrastructure.JwtAuthenticationFilter
import picklab.backend.auth.infrastructure.JwtExceptionFilter

@Configuration
@EnableWebSecurity
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val jwtExceptionFilter: JwtExceptionFilter,
    private val objectMapper: ObjectMapper,
) {
    private val readOnlyUrl =
        arrayOf(
            "/favicon.ico",
            "/api-docs/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger",
            "/v1/auth/login/*",
            "/v1/activities",
            "/v1/activities/popular",
            "/v1/activity-files/**",
            "/v1/search",
            "/v1/search/activities",
            "/v1/search/autocomplete",
            "/v1/search/popular-keywords",
            "/v1/high-schools",
            "/v1/universities",
            "/v1/activities/*/reviews/statistics/**",
        )

    @Bean
    @Order(1)
    fun adminSecurityFilterChain(
        http: HttpSecurity,
        accessTokenProvider: AccessTokenProvider,
        adminAuthenticationService: AdminAuthenticationService,
    ): SecurityFilterChain {
        val adminFilter = AdminAuthenticationFilter(accessTokenProvider, adminAuthenticationService)
        http.securityMatcher(
            OrRequestMatcher(
                RegexRequestMatcher("/v1/admin(?:/.*)?", null),
                RegexRequestMatcher("/v1/(?:activities|activity-groups)/?", HttpMethod.POST.name()),
            ),
        )
        http.addFilterBefore(adminFilter, UsernamePasswordAuthenticationFilter::class.java)
        http.addFilterBefore(jwtExceptionFilter, AdminAuthenticationFilter::class.java)
        http {
            cors { }
            csrf { disable() }
            formLogin { disable() }
            logout { disable() }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            authorizeHttpRequests {
                authorize(HttpMethod.OPTIONS, "/**", permitAll)
                authorize(HttpMethod.POST, "/v1/admin/auth/login", permitAll)
                authorize(anyRequest, hasRole("ADMIN"))
            }
            exceptionHandling {
                authenticationEntryPoint = JwtAuthenticationEntryPoint(objectMapper)
                accessDeniedHandler = JwtAccessDeniedHandler(objectMapper)
            }
        }
        return http.build()
    }

    @Bean
    fun jwtAuthenticationFilterRegistration(): FilterRegistrationBean<JwtAuthenticationFilter> =
        FilterRegistrationBean(jwtAuthenticationFilter).apply { isEnabled = false }

    @Bean
    @Order(2)
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            cors { }
            csrf { disable() }
            formLogin { disable() }
            logout { disable() }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            addFilterBefore<UsernamePasswordAuthenticationFilter>(jwtAuthenticationFilter)
            addFilterBefore<JwtAuthenticationFilter>(jwtExceptionFilter)
            authorizeHttpRequests {
                authorize(HttpMethod.OPTIONS, "/**", permitAll)
                authorize(
                    RegexRequestMatcher("/v1/activities/\\d+.*", HttpMethod.GET.name()),
                    permitAll,
                )
                readOnlyUrl.forEach { path -> authorize(HttpMethod.GET, path, permitAll) }
                authorize(HttpMethod.POST, "/v1/activities/{activityId}/view", permitAll)
                authorize(HttpMethod.POST, "/v1/auth/callback/*", permitAll)
                authorize(HttpMethod.POST, "/v1/auth/refresh", permitAll)
                authorize(anyRequest, authenticated)
            }
            exceptionHandling {
                authenticationEntryPoint = JwtAuthenticationEntryPoint(objectMapper)
                accessDeniedHandler = JwtAccessDeniedHandler(objectMapper)
            }
        }

        return http.build()
    }
}
