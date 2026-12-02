package scheduler.repository

import java.time.LocalDate
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.Task

interface TaskRepository : JpaRepository<Task, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): Task?
    fun countByUserIdAndDateAndDeletedAtIsNull(userId: Int, date: LocalDate): Long

    @Query("""select t from Task t where t.userId = :userId and t.deletedAt is null
        and t.date = :date order by t.position, t.createdAt, t.id""")
    fun findActiveForDate(@Param("userId") userId: Int, @Param("date") date: LocalDate): List<Task>

    @Query("""select t from Task t where t.userId = :userId and t.deletedAt is null
        and t.date between :from and :to order by t.date, t.createdAt, t.id""")
    fun findActiveInRange(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<Task>

    @Query("""select t from Task t where t.userId = :userId and t.deletedAt is null
        and t.category is not null order by t.updatedAt desc, t.id desc""")
    fun findActiveWithCategory(@Param("userId") userId: Int): List<Task>

    @Query("""select t from Task t where t.userId = :userId and t.deletedAt is null
        and t.category is not null and t.date between :from and :to order by t.updatedAt desc, t.id desc""")
    fun findActiveWithCategoryInRange(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<Task>

    // Deleted occurrences must also prevent a recurring task from being generated again.
    @Query("select t from Task t where t.userId = :userId and t.date between :from and :to order by t.id")
    fun findIncludingDeletedInRange(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
    ): List<Task>

    @Query("""select t from Task t where t.userId = :userId and t.date between :from and :to
        and t.category = :category order by t.id""")
    fun findIncludingDeletedForCategory(
        @Param("userId") userId: Int, @Param("from") from: LocalDate, @Param("to") to: LocalDate,
        @Param("category") category: String,
    ): List<Task>
}
