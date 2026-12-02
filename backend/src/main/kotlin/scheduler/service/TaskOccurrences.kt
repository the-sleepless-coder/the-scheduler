package scheduler.service

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.springframework.stereotype.Service
import scheduler.exception.LoginRequired
import scheduler.model.entity.Task
import scheduler.repository.PeriodItemRepository
import scheduler.repository.RecurringItemRepository
import scheduler.repository.TaskRepository
import scheduler.repository.UserRepository
import scheduler.repository.WeekItemRepository

@Service
class TaskOccurrences(
    private val taskRepository: TaskRepository,
    private val recurringItemRepository: RecurringItemRepository,
    private val weekItemRepository: WeekItemRepository,
    private val periodItemRepository: PeriodItemRepository,
    private val userRepository: UserRepository,
) {
    fun materialize(userId: Int, from: LocalDate, to: LocalDate) {
        if (to < from) return
        // Serialize materialization with other writes for this user. Deleted rows count as prior occurrences.
        userRepository.lockActive(userId) ?: throw LoginRequired()
        val existing = taskRepository.findIncludingDeletedInRange(userId, from, to)
        val recurringDays = existing.mapNotNull { task -> task.recurringId?.let { it to task.date } }.toSet()
        val weeklyDays = existing.mapNotNull { task -> task.weekItemId?.let { it to task.date } }.toSet()
        val periodDays = existing.mapNotNull { task -> task.periodItemId?.let { it to task.date } }.toSet()

        recurringItemRepository.findByUserIdAndDeletedAtIsNullOrderById(userId).forEach { item ->
            dates(maxOf(from, item.createdAt.toLocalDate()), to).forEach { date ->
                if (item.id to date !in recurringDays)
                    add(userId, date, item.title, item.category) { recurringId = item.id }
            }
        }
        weekItemRepository.findActiveForMaterialization(userId, from.minusDays(6), to).forEach { item ->
            val first = maxOf(from, item.weekStart, item.createdAt.toLocalDate())
            val last = minOf(to, item.weekStart.plusDays(6))
            val allowed = item.days?.takeIf { it.isNotEmpty() }?.split(",")?.mapNotNull { it.toLongOrNull() }?.toSet()
            dates(first, last).forEach { date ->
                val offset = ChronoUnit.DAYS.between(item.weekStart, date)
                if ((allowed == null || offset in allowed) && item.id to date !in weeklyDays)
                    add(userId, date, item.title, item.category) { weekItemId = item.id }
            }
        }
        periodItemRepository.findActiveForMaterialization(userId, from, to).forEach { item ->
            val first = maxOf(from, item.startDate, item.createdAt.toLocalDate())
            dates(first, minOf(to, item.endDate)).forEach { date ->
                if (item.id to date !in periodDays)
                    add(userId, date, item.title, item.category) { periodItemId = item.id }
            }
        }
    }

    private fun dates(from: LocalDate, to: LocalDate): Sequence<LocalDate> =
        generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }

    private fun add(userId: Int, day: LocalDate, title: String, category: String?, origin: Task.() -> Unit) {
        taskRepository.save(Task().apply {
            this.userId = userId
            date = day
            this.title = title
            this.category = category
            origin()
        })
    }
}
