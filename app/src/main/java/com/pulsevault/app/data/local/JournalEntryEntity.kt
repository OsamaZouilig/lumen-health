package com.pulsevault.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pulsevault.app.domain.wellness.DailyJournal
import com.pulsevault.app.domain.wellness.JournalHabit

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey
    val dateIso: String,
    val caffeineAfter2Pm: Boolean = false,
    val lateMeal: Boolean = false,
    val alcohol: Boolean = false,
    val creatine: Boolean = false,
    val coldExposure: Boolean = false,
    val eveningStretch: Boolean = false,
    val updatedEpochMs: Long = 0L
) {
    fun toDomain(): DailyJournal {
        val set = linkedSetOf<JournalHabit>()
        if (caffeineAfter2Pm) set.add(JournalHabit.CAFFEINE_AFTER_2PM)
        if (lateMeal) set.add(JournalHabit.LATE_MEAL)
        if (alcohol) set.add(JournalHabit.ALCOHOL)
        if (creatine) set.add(JournalHabit.CREATINE)
        if (coldExposure) set.add(JournalHabit.COLD_EXPOSURE)
        if (eveningStretch) set.add(JournalHabit.EVENING_STRETCH)
        return DailyJournal(dateIso = dateIso, completedHabits = set)
    }

    fun toExportTags(): List<String> = buildList {
        if (caffeineAfter2Pm) add("caffeine_after_2pm")
        if (lateMeal) add("late_meal")
        if (alcohol) add("alcohol")
        if (creatine) add("creatine")
        if (coldExposure) add("cold_exposure")
        if (eveningStretch) add("evening_stretch")
    }

    companion object {
        fun fromHabits(dateIso: String, habits: Set<JournalHabit>, updatedEpochMs: Long): JournalEntryEntity =
            JournalEntryEntity(
                dateIso = dateIso,
                caffeineAfter2Pm = JournalHabit.CAFFEINE_AFTER_2PM in habits,
                lateMeal = JournalHabit.LATE_MEAL in habits,
                alcohol = JournalHabit.ALCOHOL in habits,
                creatine = JournalHabit.CREATINE in habits,
                coldExposure = JournalHabit.COLD_EXPOSURE in habits,
                eveningStretch = JournalHabit.EVENING_STRETCH in habits,
                updatedEpochMs = updatedEpochMs
            )
    }
}
