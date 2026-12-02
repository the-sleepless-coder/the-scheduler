package scheduler.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.MonthMemo

interface MonthMemoRepository : JpaRepository<MonthMemo, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): MonthMemo?

    @Query("""select m from MonthMemo m where m.userId = :userId and m.deletedAt is null
        and m.month = :month order by m.category, m.date desc, m.createdAt desc, m.id desc""")
    fun findActiveForMonth(@Param("userId") userId: Int, @Param("month") month: String): List<MonthMemo>
}
