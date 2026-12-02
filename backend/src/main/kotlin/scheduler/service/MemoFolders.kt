package scheduler.service

import org.springframework.stereotype.Service
import scheduler.model.entity.HiddenFolder
import scheduler.model.entity.MemoItem
import scheduler.repository.HiddenFolderRepository
import scheduler.repository.MemoItemRepository
import scheduler.repository.MindTopicRepository
import scheduler.repository.TaskRepository
import scheduler.support.queryMonth

@Service
class MemoFolders(
    private val memoItemRepository: MemoItemRepository,
    private val taskRepository: TaskRepository,
    private val mindTopicRepository: MindTopicRepository,
    private val hiddenFolderRepository: HiddenFolderRepository,
) {
    fun rename(userId: Int, month: String, from: String, to: String) {
        val period = queryMonth(month)
        memoItemRepository.findIncludingDeletedForCategory(userId, month, from).forEach { it.category = to }
        taskRepository.findIncludingDeletedForCategory(userId, period.atDay(1), period.atEndOfMonth(), from)
            .forEach { it.category = to }
        mindTopicRepository.findIncludingDeletedByName(userId, month, from).forEach { it.name = to }
    }

    fun hide(userId: Int, month: String, category: String) {
        val hidden = hiddenFolderRepository.findFirstByUserIdAndMonthAndCategoryAndDeletedAtIsNullOrderById(
            userId, month, category,
        )
        if (hidden == null) hiddenFolderRepository.save(HiddenFolder().apply {
            this.userId = userId
            this.month = month
            this.category = category
        })
        mindTopicRepository.findIncludingDeletedByName(userId, month, category).forEach { it.isFolder = false }
    }

    fun copy(userId: Int, month: String, category: String?, excludeDone: Boolean, ids: Set<Int>): Map<String, Any> {
        val next = queryMonth(month).plusMonths(1).toString()
        val source = when {
            ids.isNotEmpty() -> memoItemRepository.findCopySourcesByIds(userId, month, ids)
            !category.isNullOrEmpty() -> memoItemRepository.findCopySourcesByCategory(userId, month, category)
            else -> memoItemRepository.findCopySources(userId, month)
        }.filter { ids.isNotEmpty() || !excludeDone || !it.completed }

        val parents = mutableMapOf<Int, Int>()
        var copied = 0
        fun copyItem(original: MemoItem, parent: Int?): Int {
            val existing = memoItemRepository.findCopyDestination(
                userId, next, original.category, original.text, parent,
            ).firstOrNull()
            if (existing != null) return existing.id
            copied++
            return memoItemRepository.save(MemoItem().apply {
                this.userId = userId
                this.month = next
                this.category = original.category
                text = original.text
                content = original.content
                completed = original.completed
                position = original.position
                parentId = parent
            }).id
        }
        for (item in source.filter { it.parentId == null }) parents[item.id] = copyItem(item, null)
        for (item in source.filter { it.parentId != null }) {
            val parent = parents[item.parentId] ?: continue
            copyItem(item, parent)
        }
        return mapOf("ok" to true, "copied" to copied, "nextMonth" to next)
    }
}
