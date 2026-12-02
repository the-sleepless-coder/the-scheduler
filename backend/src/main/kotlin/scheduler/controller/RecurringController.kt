package scheduler.controller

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
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import scheduler.exception.LoginRequired
import scheduler.model.dto.CustomUserDetails
import scheduler.model.entity.RecurringItem
import scheduler.model.dto.CreateRecurringItemRequest
import scheduler.repository.RecurringItemRepository
import scheduler.repository.UserRepository
import scheduler.support.ok
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/recurring")
@Transactional
class RecurringController(
    private val recurringItemRepository: RecurringItemRepository,
    private val userRepository: UserRepository,
) {
    @GetMapping
    fun list(@AuthenticationPrincipal user: CustomUserDetails): List<RecurringItem> =
        recurringItemRepository.findByUserIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(user.id)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CreateRecurringItemRequest): RecurringItem {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        return recurringItemRepository.save(RecurringItem().apply {
            userId = user.id
            title = request.title
            category = request.category
        })
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        recurringItemRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)?.deletedAt = utcNow()
        return ok()
    }
}
