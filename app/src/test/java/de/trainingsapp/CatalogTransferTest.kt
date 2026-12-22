package de.trainingsapp

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class CatalogTransferTest {
    @Test fun preserveHistoryAndBlockMeasurementChanges() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use { store ->
            val phase = store.activePhase()!!.id
            val ex = store.exercises().first { it.kind=="time" }
            store.savePlanEntries("A",phase,listOf(ex.id to 2))
            fun record(seconds:String,start:Long):Long {
                val entry = ExerciseDraft(ex,MutableList(2) { SetDraft(seconds=seconds,completed=true) })
                return store.saveSession("A",false,"",0,listOf(entry),phase,start)
            }
            record("40",1700000000000L)
            val last = record("50",1700000100000L)
            fun preview(item:Exercise) = CatalogTransfer.preview(store,
                CatalogTransfer.export(listOf(item),false).inputStream())
            assertTrue(preview(ex.copy(kind="reps")).errors.isNotEmpty())
            assertTrue(preview(ex.copy(perSide=!ex.perSide)).errors.isNotEmpty())
            preview(ex.copy(name="Neuer Name",archived=true)).save(store)
            assertEquals(ex.id,store.planEntries("A",phase).single().first.id)
            assertEquals(125.0,store.performanceHistory("A",phase)[last]!!.result.index!!,0.00001)
        }
    }

    @Test fun roundTripAndMerge() {
        Store(RuntimeEnvironment.getApplication()).use { store ->
            for(excel in listOf(false,true)) {
                val before = store.exercises(true)
                fun read(items:List<Exercise>) = CatalogTransfer.preview(store,
                    CatalogTransfer.export(items,excel).inputStream())
                val same = read(before)
                assertTrue(same.summary,same.errors.isEmpty() && same.changes.isEmpty())
                val old = before.first()
                val changed = old.copy(name="Änderung & <$excel>",archived=true)
                val added = old.copy(id=0,name="Neue Übung $excel",category="Neu")
                val preview = read(listOf(changed,added))
                assertEquals(before,store.exercises(true))
                assertTrue(preview.summary,preview.errors.isEmpty())
                preview.save(store)
                assertEquals(changed,store.exercise(old.id))
                assertEquals(before.size+1,store.exercises(true).size)
                assertEquals(before.last(),store.exercise(before.last().id))
                val bad = read(listOf(old,old,old.copy(id=999999)))
                assertTrue(bad.errors.isNotEmpty())
                assertTrue(runCatching { bad.save(store) }.isFailure)
                assertEquals(changed,store.exercise(old.id))
            }
        }
    }
}
