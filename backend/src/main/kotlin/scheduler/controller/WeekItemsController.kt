package scheduler.controller

import java.time.LocalDate
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import scheduler.exception.LoginRequired
import scheduler.model.dto.CustomUserDetails
import scheduler.model.entity.WeekItem
import scheduler.model.dto.CreateWeekItemRequest
import scheduler.repository.UserRepository
import scheduler.repository.WeekItemRepository
import scheduler.support.ok
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/week-items")
@Transactional
class WeekItemsController(
    private val weekItemRepository: WeekItemRepository,
    private val userRepository: UserRepository,
) {
    @GetMapping
    fun list(
        @AuthenticationPrincipal user: CustomUserDetails, @RequestParam from: LocalDate, @RequestParam to: LocalDate,
    ): List<WeekItem> = weekItemRepository.findActiveInRange(user.id, from, to)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CreateWeekItemRequest): WeekItem {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        return weekItemRepository.save(WeekItem().apply {
            userId = user.id
            weekStart = request.weekStart
            title = request.title
            category = request.category
            days = request.days
        })
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        weekItemRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)?.deletedAt = utcNow()
        return ok()
    }
}
