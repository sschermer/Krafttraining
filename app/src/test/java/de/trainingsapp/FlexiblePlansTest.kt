package de.trainingsapp

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class FlexiblePlansTest {
    @Test fun spontaneousHistoryIsGlobalButRegularSuggestionsStayLocal() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use { store ->
            val phase=store.activePhase()!!.id
            val ex=store.exercises().first { it.kind=="time" }
            val free=PlanKeys.SPONTANEOUS
            val start=1_700_000_000_000L
            fun record(key:String,id:Long,time:Long,seconds:String):Long {
                val row=SetDraft(seconds=seconds,completed=true)
                return store.saveSession(key,false,"",0,listOf(ExerciseDraft(ex,mutableListOf(row))),id,time)
            }
            store.savePlanEntries("A",phase,listOf(ex.id to 2))
            record("A",phase,start,"40")
            val id=record(free,phase,start+1,"55")
            assertEquals(40,store.previousPlanSets(ex.id,"A",phase,start+2).single().seconds!!)
            assertTrue(store.performanceHistory(free,phase).isEmpty())
            assertTrue(store.newDraft(free,phase).isEmpty())
            assertTrue(store.planIdentities(phase).none { it.key==free })
            val next=store.createPhase("Neue Phase",phase)
            store.restoreJson(store.backupJson())
            assertEquals(55,store.previousPlanSets(ex.id,free,next.id,start+2).single().seconds!!)
            assertTrue(DataExport.workoutText(store,id).contains("Spontantraining"))
            val json=org.json.JSONObject(String(DataExport.workoutJson(store,id)))
            assertTrue(json.isNull("leistungsindex"))
            assertTrue(json.toString().contains("Spontantraining"))
            assertTrue(DataExport.fullTrainingText(store).contains("Spontantraining"))
        }
    }

    @Test fun renameAndRestorePreservePlanHistoryAndSetTargets() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use { store ->
            val phase=store.activePhase()!!
            val plan=store.createPlan(phase.id,"Kraft C")
            assertEquals("C",plan.key)
            val ex=store.exercises().first { it.kind=="time" }
            store.savePlanEntries(plan.key,phase.id,listOf(ex.id to 2))
            val start=1_700_000_000_000L
            fun record(offset:Long,vararg seconds:Int):Long {
                val entry=ExerciseDraft(ex,seconds.map { SetDraft(seconds=it.toString(),completed=true) }.toMutableList())
                return store.saveSession(plan.key,false,"",0,listOf(entry),phase.id,start+offset)
            }
            val first=record(0,40,40)
            val second=record(1000,45,45,30)
            store.renamePlan(phase.id,plan.key,"Neuer Name")
            assertEquals("C",store.planIdentities(phase.id).last().key)
            assertEquals("Neuer Name",store.planName(plan.key,phase.id))
            assertEquals(2,store.sessionPlan(first).single().target)
            assertEquals(125.0,store.performanceHistory(plan.key,phase.id)[second]!!.result.index!!,0.00001)
            assertEquals(3,store.performanceHistory(plan.key,phase.id)[second]!!.result.completedSets)
            val backup=store.backupJson()
            store.restoreJson(backup)
            assertEquals("Neuer Name",store.planName(plan.key,phase.id))
            assertEquals(2,store.sessions(plan.key,phase.id).size)
            assertEquals(125.0,store.performanceHistory(plan.key,phase.id)[second]!!.result.index!!,0.00001)
            val next=store.createPhase("Neue Phase",phase.id)
            assertEquals("Neuer Name",store.planName(plan.key,next.id))
            assertEquals(ex.id,store.planEntries(plan.key,next.id).single().first.id)
            assertTrue(store.sessions(plan.key,next.id).isEmpty())
        }
        context.deleteDatabase("training.db")
    }

    @Test fun performanceFollowsPlanChangesAndTemporaryReplacement() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use { store ->
            val phase=store.activePhase()!!.id
            val (a,b,c)=store.exercises().filter {it.kind=="time"}.take(3)
            val start=1_700_000_000_000L
            fun entry(ex:Exercise,vararg times:Int)=ExerciseDraft(ex,times.map {
                SetDraft(seconds=it.toString(),completed=true)
            }.toMutableList())
            fun record(offset:Long,vararg entries:ExerciseDraft)=
                store.saveSession("A",false,"",0,entries.toList(),phase,start+offset)
            store.savePlanEntries("A",phase,listOf(a.id to 2))
            val first=record(0,entry(a,40,40))
            store.savePlanEntries("A",phase,listOf(a.id to 2,b.id to 2))
            val added=record(1000,entry(a,60,60),entry(b,20,20))
            store.savePlanEntries("A",phase,listOf(b.id to 2))
            val removed=record(2000,entry(b,40,40))
            val original=entry(b).apply {replacedById=c.id}
            val replacement=entry(c,30,30).apply {replacementForId=b.id}
            val swapped=record(3000,original,replacement)
            val repeated=record(4000,entry(b).apply {replacedById=c.id},
                entry(c,60,60).apply {replacementForId=b.id})
            store.savePlanEntries("A",phase,listOf(a.id to 2,c.id to 2))
            val returned=record(5000,entry(a,80,80),entry(c,60,60))
            val scores=store.performanceHistory("A",phase)
            assertEquals(125.0,scores[added]!!.result.index!!,0.00001)
            assertEquals(mapOf(a.id to first,b.id to added),scores[added]!!.references)
            assertNull(scores[added]!!.referenceId)
            assertEquals(200.0,scores[removed]!!.result.index!!,0.00001)
            assertEquals(100.0,scores[swapped]!!.result.index!!,0.00001)
            assertEquals(200.0,scores[repeated]!!.result.index!!,0.00001)
            assertEquals(200.0,scores[returned]!!.result.index!!,0.00001)
            assertEquals(mapOf(a.id to first,c.id to swapped),scores[returned]!!.references)
        }
        context.deleteDatabase("training.db")
    }
}
