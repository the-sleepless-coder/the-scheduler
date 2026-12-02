package scheduler.repository

import org.springframework.data.jpa.repository.JpaRepository
import scheduler.model.entity.HiddenFolder

interface HiddenFolderRepository : JpaRepository<HiddenFolder, Int> {
    fun findByUserIdAndMonthAndDeletedAtIsNullOrderById(userId: Int, month: String): List<HiddenFolder>
    fun findFirstByUserIdAndMonthAndCategoryAndDeletedAtIsNullOrderById(
        userId: Int, month: String, category: String,
    ): HiddenFolder?
}
