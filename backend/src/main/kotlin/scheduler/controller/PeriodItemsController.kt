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
import scheduler.exception.BadRequest
import scheduler.exception.LoginRequired
import scheduler.model.dto.CustomUserDetails
import scheduler.model.entity.PeriodItem
import scheduler.model.dto.CreatePeriodItemRequest
import scheduler.repository.PeriodItemRepository
import scheduler.repository.UserRepository
import scheduler.support.ok
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/period-items")
@Transactional
class PeriodItemsController(
    private val periodItemRepository: PeriodItemRepository,
    private val userRepository: UserRepository,
) {
    @GetMapping
    fun list(
        @AuthenticationPrincipal user: CustomUserDetails, @RequestParam from: LocalDate, @RequestParam to: LocalDate,
    ): List<PeriodItem> = periodItemRepository.findActiveOverlapping(user.id, from, to)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CreatePeriodItemRequest): PeriodItem {
        if (request.endDate < request.startDate) throw BadRequest("끝 날짜가 시작 날짜보다 빠를 수 없습니다.")
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        return periodItemRepository.save(PeriodItem().apply {
            userId = user.id
            startDate = request.startDate
            endDate = request.endDate
            title = request.title
            category = request.category
        })
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        periodItemRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)?.deletedAt = utcNow()
        return ok()
    }
}
