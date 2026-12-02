package scheduler.controller

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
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
import scheduler.model.entity.MindTopic
import scheduler.model.dto.CreateMindTopicRequest
import scheduler.model.dto.UpdateMindTopicRequest
import scheduler.repository.MindTopicRepository
import scheduler.repository.UserRepository
import scheduler.support.ok
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/mind-topics")
@Transactional
class MindTopicsController(
    private val mindTopicRepository: MindTopicRepository,
    private val userRepository: UserRepository,
) {
    @GetMapping
    fun list(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam month: String): List<MindTopic> =
        mindTopicRepository.findActiveForMonth(user.id, month)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CreateMindTopicRequest): MindTopic {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        return mindTopicRepository.save(MindTopic().apply {
            userId = user.id
            month = request.month
            name = request.name
        })
    }

    @PatchMapping("/{id}")
    fun update(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int, @Valid @RequestBody request: UpdateMindTopicRequest): MindTopic {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        return (mindTopicRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)
            ?: throw NotFound("주제를 찾을 수 없습니다.")).apply {
            request.name?.let { name = it }
            request.isFolder?.let { isFolder = it }
            if (request.contentProvided) content = request.content
        }
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        mindTopicRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)?.deletedAt = utcNow()
        return ok()
    }
}
