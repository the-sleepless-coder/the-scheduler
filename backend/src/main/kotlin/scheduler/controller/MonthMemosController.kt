package scheduler.controller

import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import scheduler.exception.LoginRequired
import scheduler.model.dto.CustomUserDetails
import scheduler.model.entity.MonthMemo
import scheduler.model.dto.SaveMonthMemoRequest
import scheduler.repository.MonthMemoRepository
import scheduler.repository.UserRepository
import scheduler.support.ok
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/month-memos")
@Transactional
class MonthMemosController(
    private val monthMemoRepository: MonthMemoRepository,
    private val userRepository: UserRepository,
) {
    @GetMapping
    fun list(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam month: String): List<MonthMemo> =
        monthMemoRepository.findActiveForMonth(user.id, month)

    @PutMapping
    fun save(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: SaveMonthMemoRequest): Any {
        val id = request.id
        val content = request.content
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        if (id != null && id != 0) {
            val memo = monthMemoRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)
                ?: return mapOf("ok" to false)
            if (content.isBlank()) {
                memo.deletedAt = utcNow()
                return mapOf("ok" to true, "deleted" to true)
            }
            memo.content = content
            memo.date = request.date
            memo.category = request.category
            return monthMemoRepository.saveAndFlush(memo)
        }
        if (content.isBlank()) return mapOf("ok" to true, "deleted" to false)
        return monthMemoRepository.save(MonthMemo().apply {
            userId = user.id
            date = request.date
            month = request.date.take(7)
            category = request.category
            this.content = content
        })
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        val memo = monthMemoRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)
            ?: return mapOf("ok" to false)
        memo.deletedAt = utcNow()
        return ok()
    }
}
