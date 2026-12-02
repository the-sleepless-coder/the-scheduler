package scheduler.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import scheduler.model.entity.MindTopic

interface MindTopicRepository : JpaRepository<MindTopic, Int> {
    fun findByIdAndUserIdAndDeletedAtIsNull(id: Int, userId: Int): MindTopic?

    @Query("""select t from MindTopic t where t.userId = :userId and t.deletedAt is null
        and t.month = :month order by t.createdAt, t.id""")
    fun findActiveForMonth(@Param("userId") userId: Int, @Param("month") month: String): List<MindTopic>

    @Query("select t from MindTopic t where t.userId = :userId and t.month = :month and t.name = :name order by t.id")
    fun findIncludingDeletedByName(
        @Param("userId") userId: Int, @Param("month") month: String, @Param("name") name: String,
    ): List<MindTopic>
}
