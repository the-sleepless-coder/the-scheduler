package scheduler.service

import org.springframework.stereotype.Service
import scheduler.model.entity.MemoItem
import scheduler.model.entity.Task
import scheduler.repository.MemoItemRepository

@Service
class MemoCompletion(private val memoItemRepository: MemoItemRepository) {
    fun recompute(userId: Int, parentId: Int) {
        val parent = memoItemRepository.findByIdAndUserIdAndDeletedAtIsNull(parentId, userId) ?: return
        val children = memoItemRepository.findActiveChildren(userId, parentId)
        parent.completed = children.isNotEmpty() && children.all { it.completed }
    }

    fun syncTask(userId: Int, task: Task) {
        val target = task.subItemId?.let { memoItemRepository.findByIdAndUserIdAndDeletedAtIsNull(it, userId) }
            ?: if (task.subItemId != null) null else memoItemRepository.findActiveByContent(
                userId, task.date.toString().take(7), task.category ?: "미분류", task.title,
            ).firstOrNull()
        if (target == null || target.completed == task.completed) return
        target.completed = task.completed
        target.parentId?.let { recompute(userId, it) }
    }

    fun syncCategory(userId: Int, task: Task, category: String) {
        val month = task.date.toString().take(7)
        val position = memoItemRepository.countByUserIdAndMonthAndCategoryAndDeletedAtIsNull(
            userId, month, category,
        ).toInt()
        // Compare through MySQL so this matches the legacy column collation.
        val existing = memoItemRepository.findActiveByContent(userId, month, category, task.title).firstOrNull()
        if (existing != null) {
            if (existing.content.isNullOrEmpty() && !task.memo.isNullOrEmpty()) existing.content = task.memo
            return
        }
        memoItemRepository.save(MemoItem().apply {
            this.userId = userId
            this.month = month
            this.category = category
            text = task.title
            content = task.memo
            this.position = position
        })
    }
}
