package scheduler.service

import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service
import scheduler.model.dto.CustomUserDetails
import scheduler.repository.UserRepository

@Service
class CustomUserDetailsService(private val userRepository: UserRepository) : UserDetailsService {
    override fun loadUserByUsername(email: String): CustomUserDetails {
        val user = userRepository.findByEmailAndDeletedAtIsNull(email)
            ?: throw UsernameNotFoundException("사용자를 찾을 수 없습니다.")
        if (user.password == null) throw UsernameNotFoundException("비밀번호 로그인 정보가 없습니다.")
        return CustomUserDetails(user)
    }
}
