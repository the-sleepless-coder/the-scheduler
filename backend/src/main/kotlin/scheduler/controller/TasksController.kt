package scheduler.controller

import java.text.Collator
import java.time.LocalDate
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
import scheduler.model.entity.Task
import scheduler.model.dto.CreateTaskRequest
import scheduler.model.dto.UpdateTaskRequest
import scheduler.repository.MemoItemRepository
import scheduler.repository.TaskRepository
import scheduler.repository.UserRepository
import scheduler.service.MemoCompletion
import scheduler.service.TaskOccurrences
import scheduler.support.ok
import scheduler.support.queryMonth
import scheduler.support.utcNow

@RestController
@RequestMapping("/api/tasks")
@Transactional
class TasksController(
    private val taskRepository: TaskRepository,
    private val memoItemRepository: MemoItemRepository,
    private val userRepository: UserRepository,
    private val occurrences: TaskOccurrences,
    private val memo: MemoCompletion,
) {
    @GetMapping
    fun daily(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam date: LocalDate): List<Task> {
        occurrences.materialize(user.id, date, date)
        return taskRepository.findActiveForDate(user.id, date)
    }

    @GetMapping("/range")
    fun range(
        @AuthenticationPrincipal user: CustomUserDetails, @RequestParam from: LocalDate, @RequestParam to: LocalDate,
    ): List<Task> {
        occurrences.materialize(user.id, from, to)
        return taskRepository.findActiveInRange(user.id, from, to)
    }

    @GetMapping("/categories")
    fun categories(@AuthenticationPrincipal user: CustomUserDetails, @RequestParam(required = false) month: String?): List<String> {
        val tasks = if (month.isNullOrEmpty()) taskRepository.findActiveWithCategory(user.id)
        else {
            val period = queryMonth(month)
            taskRepository.findActiveWithCategoryInRange(user.id, period.atDay(1), period.atEndOfMonth())
        }
        return tasks.mapNotNull { it.category }.distinctBy { it.lowercase() }
            .sortedWith(Collator.getInstance(java.util.Locale.ENGLISH))
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal user: CustomUserDetails, @Valid @RequestBody request: CreateTaskRequest): Task {
        val category = request.category
        val parentId = request.parentTaskId
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        if (parentId != null && taskRepository.findByIdAndUserIdAndDeletedAtIsNull(parentId, user.id) == null)
            throw NotFound("할일을 찾을 수 없습니다.")
        val task = taskRepository.save(Task().apply {
            userId = user.id
            title = request.title
            this.category = category
            date = request.date
            startTime = request.startTime
            endTime = request.endTime
            parentTaskId = parentId
            isChore = category.equals("schedule", ignoreCase = true)
            position = taskRepository.countByUserIdAndDateAndDeletedAtIsNull(user.id, request.date).toInt()
        })
        if (!category.isNullOrEmpty() && parentId == null) memo.syncCategory(user.id, task, category)
        return task
    }

    @PatchMapping("/{id}")
    fun update(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int, @Valid @RequestBody request: UpdateTaskRequest): Task {
        val category = request.category
        val completed = request.completed
        val chore = request.isChore
        val subId = request.subItemId
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        val task = own(user.id, id)
        if (subId != null && memoItemRepository.findByIdAndUserIdAndDeletedAtIsNull(subId, user.id) == null)
            throw NotFound("항목을 찾을 수 없습니다.")
        task.apply {
            request.title?.let { title = it }
            if (request.categoryProvided) this.category = category
            request.date?.let { date = it }
            if (completed != null) this.completed = completed
            if (chore != null) isChore = chore
            else if (!request.isChoreProvided && category.equals("schedule", ignoreCase = true)) isChore = true
            request.highPriority?.let { highPriority = it }
            if (request.top3OrderProvided) top3Order = request.top3Order?.toByte()
            if (request.startTimeProvided) startTime = request.startTime
            if (request.endTimeProvided) endTime = request.endTime
            request.position?.let { position = it }
            if (request.memoProvided) memo = request.memo
            if (request.subItemIdProvided) subItemId = subId
        }
        if (completed != null) memo.syncTask(user.id, task)
        if (!category.isNullOrEmpty()) memo.syncCategory(user.id, task, category)
        return taskRepository.saveAndFlush(task)
    }

    @DeleteMapping("/{id}")
    fun delete(@AuthenticationPrincipal user: CustomUserDetails, @PathVariable id: Int): Map<String, Boolean> {
        userRepository.lockActive(user.id) ?: throw LoginRequired()
        own(user.id, id).deletedAt = utcNow()
        return ok()
    }

    private fun own(userId: Int, id: Int) =
        taskRepository.findByIdAndUserIdAndDeletedAtIsNull(id, userId) ?: throw NotFound("할일을 찾을 수 없습니다.")
}
