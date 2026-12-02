package scheduler.repository

import org.springframework.data.jpa.repository.JpaRepository
import scheduler.model.entity.RecurringItem

interface RecurringItemRepository : JpaRepository<RecurringItem, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): RecurringItem?
    fun findByUserIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(userId: Int): List<RecurringItem>
    fun findByUserIdAndDeletedAtIsNullOrderById(userId: Int): List<RecurringItem>
}
