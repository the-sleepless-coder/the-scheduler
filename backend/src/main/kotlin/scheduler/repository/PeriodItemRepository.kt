package scheduler.repository

import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.PeriodItem

interface PeriodItemRepository : JpaRepository<PeriodItem, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): PeriodItem?

    @Query("""select p from PeriodItem p where p.userId = :userId and p.deletedAt is null
        and p.startDate <= :to and p.endDate >= :from order by p.startDate, p.createdAt, p.id""")
    fun findActiveOverlapping(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<PeriodItem>

    @Query("""select p from PeriodItem p where p.userId = :userId and p.deletedAt is null
        and p.startDate <= :to and p.endDate >= :from order by p.id""")
    fun findActiveForMaterialization(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<PeriodItem>
}
