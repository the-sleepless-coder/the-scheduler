package scheduler.model.dto

import org.springframework.security.core.CredentialsContainer
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import scheduler.model.entity.User

class CustomUserDetails(user: User) : UserDetails, CredentialsContainer {
    val id: Int = user.id
    val email: String = user.email
    val name: String = user.name
    private var passwordHash: String? = user.password

    override fun getUsername(): String = email
    override fun getPassword(): String? = passwordHash
    override fun getAuthorities(): Collection<GrantedAuthority> = emptyList()

    override fun eraseCredentials() {
        passwordHash = null
    }
}
