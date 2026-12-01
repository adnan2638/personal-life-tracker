package com.adnan.personallifetracker.feature.reminders.data

import com.adnan.personallifetracker.core.domain.reminder.Reminder
import com.adnan.personallifetracker.core.domain.reminder.ReminderRepeat
import com.adnan.personallifetracker.core.domain.reminder.ReminderTargetType
import com.adnan.personallifetracker.feature.reminders.data.local.ReminderEntity
import java.time.LocalDate
import java.time.LocalTime

internal fun Reminder.toEntity(targetArchived: Boolean, targetCompleted: Boolean) = ReminderEntity(
    id = id,
    targetType = targetType.name,
    targetId = targetId,
    enabled = enabled,
    scheduledDate = dateText(),
    scheduledTime = timeOfDayText(),
    repeatRule = repeat.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
    lastFiredAt = lastFiredAt,
    targetArchived = targetArchived,
    targetCompleted = targetCompleted,
)

/**
 * Maps a row to the domain model. Returns null when the stored date/time or enum values cannot
 * be parsed, so a single corrupt row can never crash reconciliation (it is treated as "no
 * reminder" and surfaced as an inconsistency instead).
 */
internal fun ReminderEntity.toDomainInternal(): Reminder? {
    val date = runCatching { LocalDate.parse(scheduledDate) }.getOrNull() ?: return null
    val time = runCatching { LocalTime.parse(scheduledTime) }.getOrNull() ?: return null
    val type = runCatching { ReminderTargetType.valueOf(targetType) }.getOrNull() ?: return null
    val rule = runCatching { ReminderRepeat.valueOf(repeatRule) }.getOrNull() ?: return null
    return Reminder(
        id = id,
        targetType = type,
        targetId = targetId,
        enabled = enabled,
        scheduledDate = date,
        scheduledTime = time,
        repeat = rule,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastFiredAt = lastFiredAt,
    )
}

/** Strips the denormalized eligibility cache when handing domain data to other layers. */
internal fun ReminderEntity.toDomain(): Reminder? = toDomainInternal()
