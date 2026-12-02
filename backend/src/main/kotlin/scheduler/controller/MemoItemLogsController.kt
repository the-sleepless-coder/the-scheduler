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
import scheduler.exception.NotFound
import scheduler.exception.LoginRequired
import scheduler.model.dto.CustomUserDetails
import scheduler.model.entity.MemoItemLog
import scheduler.model.dto.CreateMemoItemLogRequest
import scheduler.repository.MemoItemLogRepository
import scheduler.repository.MemoItemRepository
import scheduler.repository.UserRepository
import scheduler.support.ok
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/memo-item-logs")
@Transactional
class MemoItemLogsController(
    private val memoItemLogRepository: MemoItemLogRepository,
    private val memoItemRepository: MemoItemRepository,
    private val userRepository: UserRepository,
) {
    @GetMapping
    fun list(
        @AuthenticationPrincipal user: CustomUserDetails, @RequestParam memoItemId: Int,
        @RequestParam from: LocalDate, @RequestParam to: LocalDate,
    ): List<MemoItemLog> = memoItemLogRepository.findActiveInRange(user.id, memoItemId, from, to)

    @GetMapping("/labels")
    fun labels(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam memoItemId: Int): List<String> =
        memoItemLogRepository.findActiveLabels(user.id, memoItemId)

    @GetMapping("/units")
    fun units(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam memoItemId: Int): List<String> =
        memoItemLogRepository.findActiveUnits(user.id, memoItemId)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CreateMemoItemLogRequest): MemoItemLog {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        if (memoItemRepository.findByIdAndUserIdAndDeletedAtIsNull(request.memoItemId, user.id) == null)
            throw NotFound("항목을 찾을 수 없습니다.")
        return memoItemLogRepository.save(MemoItemLog().apply {
            userId = user.id
            memoItemId = request.memoItemId
            date = request.date
            label = request.label
            count = request.count
            unit = request.unit
        })
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        memoItemLogRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)?.deletedAt = utcNow()
        return ok()
    }
}
