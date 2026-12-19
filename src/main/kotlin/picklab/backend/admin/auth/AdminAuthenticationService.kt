package picklab.backend.admin.auth

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Service
import picklab.backend.auth.domain.AuthException
import picklab.backend.auth.infrastructure.AccessTokenProvider
import picklab.backend.common.model.ErrorCode

@Service
class AdminAuthenticationService(
    private val adminAccounts: AdminAccountRepository,
    private val accessTokenProvider: AccessTokenProvider,
) {
    private val passwordEncoder = BCryptPasswordEncoder()
    private val fallbackHash = passwordEncoder.encode("disabled-admin-account")

    fun login(
        loginId: String,
        password: String,
    ): String {
        val account = adminAccounts.findByLoginIdAndEnabledTrue(loginId)
        if (!passwordEncoder.matches(password, account?.passwordHash ?: fallbackHash) || account == null) {
            throw AuthException(ErrorCode.UNAUTHORIZED)
        }
        return accessTokenProvider.generateAdminToken(account.id)
    }

    fun isActive(id: Long): Boolean = adminAccounts.existsByIdAndEnabledTrue(id)
}
