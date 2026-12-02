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
import scheduler.model.entity.MemoItem
import scheduler.model.dto.CopyMemoItemsRequest
import scheduler.model.dto.CreateMemoItemRequest
import scheduler.model.dto.HideMemoFolderRequest
import scheduler.model.dto.RenameMemoFolderRequest
import scheduler.model.dto.UpdateMemoItemRequest
import scheduler.repository.HiddenFolderRepository
import scheduler.repository.MemoItemRepository
import scheduler.repository.UserRepository
import scheduler.service.MemoCompletion
import scheduler.service.MemoFolders
import scheduler.support.ok
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/memo-items")
@Transactional
class MemoItemsController(
    private val memoItemRepository: MemoItemRepository,
    private val hiddenFolderRepository: HiddenFolderRepository,
    private val userRepository: UserRepository,
    private val completion: MemoCompletion,
    private val folders: MemoFolders,
) {
    @GetMapping
    fun list(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam month: String): List<MemoItem> =
        memoItemRepository.findActiveForMonth(user.id, month)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CreateMemoItemRequest): MemoItem {
        val parent = request.parentId
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        if (parent != null && memoItemRepository.findByIdAndUserIdAndDeletedAtIsNull(parent, user.id) == null)
            throw NotFound("항목을 찾을 수 없습니다.")
        val position = memoItemRepository.countByUserIdAndMonthAndCategoryAndDeletedAtIsNull(
            user.id, request.month, request.category,
        ).toInt()
        return memoItemRepository.save(MemoItem().apply {
            userId = user.id
            month = request.month
            category = request.category
            text = request.text
            parentId = parent
            this.position = position
        })
    }

    @PatchMapping("/{id}")
    fun update(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int, @Valid @RequestBody request: UpdateMemoItemRequest): MemoItem {
        val completed = request.completed
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        val item = memoItemRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)
            ?: throw NotFound("항목을 찾을 수 없습니다.")
        item.apply {
            request.text?.let { text = it }
            if (request.contentProvided) content = request.content
            request.assigned?.let { assigned = it }
            if (completed != null) this.completed = completed
            request.position?.let { position = it }
        }
        if (completed != null) item.parentId?.let { completion.recompute(user.id, it) }
        return item
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        memoItemRepository.findByIdAndUserIdAndDeletedAtIsNull(id, user.id)?.deletedAt = utcNow()
        return ok()
    }

    @GetMapping("/hidden-folders")
    fun hidden(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam month: String): List<String> =
        hiddenFolderRepository.findByUserIdAndMonthAndDeletedAtIsNullOrderById(user.id, month).map { it.category }

    @PostMapping("/rename-folder")
    @ResponseStatus(HttpStatus.CREATED)
    fun rename(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: RenameMemoFolderRequest): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        folders.rename(user.id, request.month, request.from, request.to)
        return ok()
    }

    @PostMapping("/delete-folder")
    @ResponseStatus(HttpStatus.CREATED)
    fun hide(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: HideMemoFolderRequest): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        folders.hide(user.id, request.month, request.category)
        return ok()
    }

    @PostMapping("/copy-to-next-month")
    @ResponseStatus(HttpStatus.CREATED)
    fun copy(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CopyMemoItemsRequest): Map<String, Any> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        return folders.copy(user.id, request.month, request.category, request.excludeCompleted ?: false, request.itemIds.orEmpty().toSet())
    }
}
