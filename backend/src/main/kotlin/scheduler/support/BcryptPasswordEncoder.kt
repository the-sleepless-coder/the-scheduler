package scheduler.support

import org.springframework.security.crypto.bcrypt.BCrypt
import org.springframework.security.crypto.password.PasswordEncoder

class BcryptPasswordEncoder : PasswordEncoder {
    override fun encode(rawPassword: CharSequence?): String {
        return BCrypt.hashpw(bcryptBytes(requireNotNull(rawPassword)), BCrypt.gensalt(10))
    }

    override fun matches(rawPassword: CharSequence?, encodedPassword: String?): Boolean {
        return !(rawPassword == null || encodedPassword == null) && try {
            BCrypt.checkpw(bcryptBytes(rawPassword), encodedPassword)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    // bcryptjs hashes the first 72 UTF-8 bytes, including passwords longer than 72 bytes.
    private fun bcryptBytes(password: CharSequence): ByteArray {
        return password.toString().toByteArray().let { it.copyOf(minOf(it.size, 72)) }
    }
}
