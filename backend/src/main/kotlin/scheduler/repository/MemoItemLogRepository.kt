package scheduler.repository

import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.MemoItemLog

interface MemoItemLogRepository : JpaRepository<MemoItemLog, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): MemoItemLog?

    @Query("""select l from MemoItemLog l where l.userId = :userId and l.deletedAt is null
        and l.memoItemId = :memoItemId and l.date between :from and :to
        order by l.date desc, l.createdAt desc, l.id desc""")
    fun findActiveInRange(
        @Param("userId") userId: Int, @Param("memoItemId") memoItemId: Int,
        @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<MemoItemLog>

    @Query("""select distinct l.label from MemoItemLog l
        where l.userId = :userId and l.memoItemId = :memoItemId and l.deletedAt is null order by l.label""")
    fun findActiveLabels(@Param("userId") userId: Int, @Param("memoItemId") memoItemId: Int): List<String>

    @Query("""select l.unit from MemoItemLog l where l.userId = :userId and l.memoItemId = :memoItemId
        and l.deletedAt is null group by l.unit order by max(l.createdAt) desc, l.unit""")
    fun findActiveUnits(@Param("userId") userId: Int, @Param("memoItemId") memoItemId: Int): List<String>
}
