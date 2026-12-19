package picklab.backend.admin.auth

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository

@Entity
@Table(name = "admin_account")
class AdminAccount(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
    @Column(nullable = false, unique = true, length = 100)
    val loginId: String,
    @Column(nullable = false, length = 100)
    val passwordHash: String,
    @Column(nullable = false)
    var enabled: Boolean = true,
)

interface AdminAccountRepository : JpaRepository<AdminAccount, Long> {
    fun findByLoginIdAndEnabledTrue(loginId: String): AdminAccount?

    fun existsByIdAndEnabledTrue(id: Long): Boolean
}
