package com.pulsevault.app.data.local

/**
 * Architectural placeholder for the upcoming Food / Nutrition phase.
 *
 * Planned design (no UI or DB tables added in 1.2.0):
 * - Entity: `NutritionEntryEntity(id, date, mealType, caloriesKcal, proteinG, carbsG, fatG, fiberG, loggedEpochMs, source)`
 * - Optional Health Connect bus: `NutritionRecord` (read-only, graceful local-only fallback matching `HydrationRecord`).
 * - Export & Erasure: included in `LocalDataExporter` JSON/CSV and cleared inside `PulseVaultDao.clearAll()`.
 * - Privacy: strictly local-only in SQLCipher Room; anonymized daily macro totals only if ever opted into AI insights.
 */
object NutritionRoadmap {
    const val PLANNED_PHASE = "Phase 5 (Food / Nutrition Logging)"
}
