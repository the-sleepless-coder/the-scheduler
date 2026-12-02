package scheduler.repository

import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.WeekItem

interface WeekItemRepository : JpaRepository<WeekItem, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): WeekItem?

    @Query("""select w from WeekItem w where w.userId = :userId and w.deletedAt is null
        and w.weekStart between :from and :to order by w.weekStart, w.createdAt, w.id""")
    fun findActiveInRange(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<WeekItem>

    @Query("""select w from WeekItem w where w.userId = :userId and w.deletedAt is null
        and w.weekStart between :from and :to order by w.id""")
    fun findActiveForMaterialization(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<WeekItem>
}
