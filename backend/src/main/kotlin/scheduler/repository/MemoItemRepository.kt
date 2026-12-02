package scheduler.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.MemoItem

interface MemoItemRepository : JpaRepository<MemoItem, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): MemoItem?
    fun countByUserIdAndMonthAndCategoryAndDeletedAtIsNull(userId: Int, month: String, category: String): Long

    @Query("""select m from MemoItem m where m.userId = :userId and m.deletedAt is null
        and m.month = :month order by m.category, m.position, m.createdAt, m.id""")
    fun findActiveForMonth(@Param("userId") userId: Int, @Param("month") month: String): List<MemoItem>

    @Query("""select m from MemoItem m where m.userId = :userId and m.deletedAt is null
        and m.parentId = :parentId order by m.id""")
    fun findActiveChildren(@Param("userId") userId: Int, @Param("parentId") parentId: Int): List<MemoItem>

    @Query("""select m from MemoItem m where m.userId = :userId and m.deletedAt is null
        and m.month = :month and m.category = :category and m.text = :text order by m.id""")
    fun findActiveByContent(
        @Param("userId") userId: Int, @Param("month") month: String,
        @Param("category") category: String, @Param("text") text: String,
    ): List<MemoItem>

    @Query("""select m from MemoItem m where m.userId = :userId
        and m.month = :month and m.category = :category order by m.id""")
    fun findIncludingDeletedForCategory(
        @Param("userId") userId: Int, @Param("month") month: String, @Param("category") category: String,
    ): List<MemoItem>

    @Query("""select m from MemoItem m where m.userId = :userId and m.deletedAt is null
        and m.month = :month order by m.parentId, m.position, m.id""")
    fun findCopySources(@Param("userId") userId: Int, @Param("month") month: String): List<MemoItem>

    @Query("""select m from MemoItem m where m.userId = :userId and m.deletedAt is null
        and m.month = :month and m.category = :category order by m.parentId, m.position, m.id""")
    fun findCopySourcesByCategory(
        @Param("userId") userId: Int, @Param("month") month: String, @Param("category") category: String,
    ): List<MemoItem>

    @Query("""select m from MemoItem m where m.userId = :userId and m.deletedAt is null
        and m.month = :month and m.id in :ids order by m.parentId, m.position, m.id""")
    fun findCopySourcesByIds(
        @Param("userId") userId: Int, @Param("month") month: String, @Param("ids") ids: Set<Int>,
    ): List<MemoItem>

    @Query("""select m from MemoItem m where m.userId = :userId and m.deletedAt is null
        and m.month = :month and m.category = :category and m.text = :text
        and ((:parentId is null and m.parentId is null) or m.parentId = :parentId) order by m.id""")
    fun findCopyDestination(
        @Param("userId") userId: Int, @Param("month") month: String,
        @Param("category") category: String, @Param("text") text: String, @Param("parentId") parentId: Int?,
    ): List<MemoItem>
}
