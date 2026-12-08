package de.trainingsapp

import org.junit.Assert.*
import org.junit.Test

class PerformanceIndexTest {
    private fun hold(id: Long, vararg times: Int) =
        PerformanceIndex.ExerciseValue(id, PerformanceIndex.Kind.TIME, 2,
            times.mapIndexed { i, t -> PerformanceIndex.SetValue(i + 1, seconds = t) })

    @Test fun referenceIs100() {
        val a = listOf(hold(1, 40, 40))
        assertEquals(100.0, PerformanceIndex.compare(a, a).index!!, 0.00001)
    }

    @Test fun extraSetCountsOneThird() {
        val r = PerformanceIndex.compare(listOf(hold(1, 40, 40)), listOf(hold(1, 45, 45, 30)))
        assertEquals(125.0, r.index!!, 0.00001)
        assertEquals(3, r.completedSets)
    }

    @Test fun missingRegularSetReducesIndex() {
        assertEquals(50.0, PerformanceIndex.compare(listOf(hold(1,40,40)),
            listOf(hold(1,40))).index!!, 0.00001)
    }

    @Test fun exercisesAreEquallyWeighted() {
        val r = PerformanceIndex.compare(listOf(hold(1,40,40),hold(2,10,10)),
            listOf(hold(1,40,40),hold(2,20,20)))
        assertEquals(150.0,r.index!!,0.00001)
    }

    @Test fun changedExerciseIsExcluded() {
        val r = PerformanceIndex.compare(listOf(hold(1,40,40),hold(2,20,20)),
            listOf(hold(1,40,40),hold(3,60,60)))
        assertEquals(100.0,r.index!!,0.00001)
        assertEquals(1,r.comparableExercises)
        assertEquals(2,r.referenceExercises)
        assertEquals(4,r.completedSets)
    }

    @Test fun noComparableExerciseHasNoIndex() {
        assertNull(PerformanceIndex.compare(listOf(hold(1,40,40)),listOf(hold(2,40,40))).index)
    }

    @Test fun weightedEpleyWithoutRir() {
        fun weighted(w: Double, r: Int) = PerformanceIndex.ExerciseValue(1,
            PerformanceIndex.Kind.WEIGHTED, 2, (1..2).map {
                PerformanceIndex.SetValue(it,weight=w,reps=r)
            })
        assertEquals(106.6666666667, PerformanceIndex.compare(listOf(weighted(7.0,15)),
            listOf(weighted(8.0,12))).index!!, 0.00001)
    }

    private fun candidate(id: Long, vararg times: Int, target: Int = 2,
                          estimated: Boolean = false) =
        PerformanceIndex.Candidate(id, PerformanceIndex.Kind.TIME, target,
            times.mapIndexed { i, t -> PerformanceIndex.SetValue(i + 1, seconds = t) }, estimated)

    @Test fun historyKeepsReferencesAcrossAdditionRemovalAndReturn() {
        val history = PerformanceIndex.History()
        assertEquals(100.0, history.add(1, listOf(candidate(1,40,40)),2).result.index!!,0.00001)
        val added = history.add(2,listOf(candidate(1,60,60),candidate(2,20,20)),4)
        assertEquals(125.0,added.result.index!!,0.00001)
        assertEquals(mapOf(1L to 1L,2L to 2L),added.references)
        val removed = history.add(3,listOf(candidate(2,40,40)),2)
        assertEquals(200.0,removed.result.index!!,0.00001)
        val returned = history.add(4,listOf(candidate(1,80,80),candidate(2,40,40)),4)
        assertEquals(200.0,returned.result.index!!,0.00001)
        assertEquals(2,returned.result.comparableExercises)
    }

    @Test fun historyCanReplaceAllExercisesAndRebaseChangedSetCount() {
        val history = PerformanceIndex.History()
        history.add(1,listOf(candidate(1,40,40)),2)
        val replaced = history.add(2,listOf(candidate(2,30,30)),2)
        assertEquals(100.0,replaced.result.index!!,0.00001)
        assertEquals(mapOf(2L to 2L),replaced.references)
        val changed = history.add(3,listOf(candidate(2,60,target=1)),1)
        assertEquals(100.0,changed.result.index!!,0.00001)
        assertEquals(mapOf(2L to 3L),changed.references)
        assertEquals(200.0,history.add(4,listOf(candidate(2,60,60)),2).result.index!!,0.00001)
    }

    @Test fun historyRejectsInvalidReferenceAndMarksEstimatedReferences() {
        val history = PerformanceIndex.History()
        val invalid = PerformanceIndex.Candidate(1,null,2,listOf(PerformanceIndex.SetValue(1,reps=10)))
        assertNull(history.add(1,listOf(invalid),1).result.index)
        assertNull(history.add(2,listOf(candidate(1)),0).result.index)
        val first = history.add(3,listOf(candidate(1,40,40,estimated=true)),2)
        assertEquals(mapOf(1L to 3L),first.references)
        assertTrue(history.add(4,listOf(candidate(1,50,50)),2).estimated)
        assertEquals(0.0,history.add(5,listOf(candidate(1)),0).result.index!!,0.00001)
        assertNull(history.add(6,listOf(invalid),1).result.index)
    }
}
