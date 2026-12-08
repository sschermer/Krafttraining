package de.trainingsapp

/** Pure, plan-specific heuristic; no RIR, no cross-plan comparisons. */
object PerformanceIndex {
    enum class Kind { WEIGHTED, REPS, TIME }
    data class SetValue(val number: Int, val weight: Double? = null,
                        val reps: Int? = null, val seconds: Int? = null)
    data class ExerciseValue(val exerciseId: Long, val kind: Kind,
                             val plannedSets: Int, val completed: List<SetValue>)
    data class Result(val index: Double?, val completedSets: Int,
                      val comparableExercises: Int, val referenceExercises: Int)

    private fun score(e: ExerciseValue, plannedSets: Int): Double? {
        if (plannedSets <= 0 || e.completed.any { it.number <= 0 } ||
            e.completed.map { it.number }.distinct().size != e.completed.size) return null
        var total = 0.0
        for (s in e.completed) {
            val value = when (e.kind) {
                Kind.WEIGHTED -> {
                    val w = s.weight ?: return null
                    val r = s.reps ?: return null
                    if (!w.isFinite() || w <= 0 || r <= 0) return null
                    w * (1.0 + r / 30.0)
                }
                Kind.REPS -> (s.reps ?: return null).toDouble()
                Kind.TIME -> (s.seconds ?: return null).toDouble()
            }
            if (!value.isFinite() || value <= 0) return null
            total += value * if (s.number <= plannedSets) 1.0 else 1.0 / 3.0
        }
        return total.takeIf { it.isFinite() }
    }

    /** One candidate in a historical workout. Null kind means either no sets
     * (use the last known kind for a planned exercise) or unresolvable data.
     */
    data class Candidate(val exerciseId: Long, val kind: Kind?, val plannedSets: Int,
                         val completed: List<SetValue>, val estimated: Boolean = false)
    data class HistoryResult(val result: Result, val references: Map<Long, Long>,
                             val estimated: Boolean)

    /**
     * Feed chronologically ordered workouts of ONE plan and phase.
     * Each exercise / measurement kind / regular set count keeps its first
     * valid, positive score. New exercises start at 100; removing an exercise
     * does not delete its reference or penalize a workout.
     */
    class History {
        private data class Slot(val exerciseId: Long, val plannedSets: Int)
        private data class Key(val slot: Slot, val kind: Kind)
        private data class Reference(val sessionId: Long, val score: Double, val estimated: Boolean)
        private val baselines = mutableMapOf<Key, Reference>()
        private val lastKinds = mutableMapOf<Slot, Kind>()

        fun add(sessionId: Long, current: List<Candidate>, completedSets: Int): HistoryResult {
            require(current.map { it.exerciseId }.distinct().size == current.size)
            val ratios = mutableListOf<Double>()
            val references = linkedMapOf<Long, Long>()
            var estimated = false
            for (candidate in current) {
                val slot = Slot(candidate.exerciseId, candidate.plannedSets)
                val kind = candidate.kind ?: (if (candidate.completed.isEmpty()) lastKinds[slot] else null)
                    ?: continue
                val exercise = ExerciseValue(candidate.exerciseId, kind, candidate.plannedSets, candidate.completed)
                val value = score(exercise, candidate.plannedSets) ?: continue
                val key = Key(slot, kind)
                val reference = baselines[key] ?: run {
                    if (value <= 0.0) return@run null
                    Reference(sessionId, value, candidate.estimated).also { baselines[key] = it }
                } ?: continue
                val ratio = value / reference.score
                if (!ratio.isFinite()) continue
                if (value > 0.0) lastKinds[slot] = kind
                ratios.add(ratio)
                references[candidate.exerciseId] = reference.sessionId
                estimated = estimated || reference.estimated || candidate.estimated
            }
            return HistoryResult(
                Result(if (ratios.isEmpty()) null else ratios.average() * 100.0,
                    completedSets, ratios.size, current.size), references, estimated)
        }
    }

    /**
     * Caller supplies snapshots from the same plan and phase. Missing exercises
     * are not treated as zero: a swap or incomplete snapshot cannot be inferred.
     * An explicitly present exercise with no completed sets contributes zero.
     * Changed exercise types or planned set counts are excluded.
     */
    fun compare(reference: List<ExerciseValue>, current: List<ExerciseValue>): Result {
        val count = current.sumOf { it.completed.size }
        require(reference.map { it.exerciseId }.distinct().size == reference.size)
        require(current.map { it.exerciseId }.distinct().size == current.size)
        val byId = current.associateBy { it.exerciseId }
        val ratios = reference.mapNotNull { base ->
            val now = byId[base.exerciseId] ?: return@mapNotNull null
            if (base.kind != now.kind || base.plannedSets != now.plannedSets) return@mapNotNull null
            val before = score(base, base.plannedSets) ?: return@mapNotNull null
            val after = score(now, base.plannedSets) ?: return@mapNotNull null
            if (before <= 0) return@mapNotNull null
            (after / before).takeIf { it.isFinite() }
        }
        return Result(if (ratios.isEmpty()) null else ratios.average() * 100.0,
            count, ratios.size, reference.size)
    }
}
