package de.trainingsapp

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class RecommendationTest {
    @Test fun recommendationAndHistoricalBarWeightArePlanSpecificAndOneShot() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use { store ->
            val phase=store.activePhase()!!.id
            val ex=store.exercises().first {it.kind=="reps"}
            store.savePlanEntries("A",phase,listOf(ex.id to 2))
            store.savePlanEntries("B",phase,listOf(ex.id to 2))
            val barId=store.saveBar(Hantelstange(0L,"Kurzhantelstange",1.0))
            val start=1_700_000_000_000L
            val row=SetDraft(weight="10",reps="12",completed=true,weightPerSide=false)
            val source=store.saveSession("A",false,"",0,listOf(ExerciseDraft(ex,mutableListOf(row.copy(),row.copy()))),phase,start)
            store.saveSession("B",false,"",0,listOf(ExerciseDraft(ex,mutableListOf(row.copy(weight="20")))),phase,start+1)
            val item=JSONObject().put("uebungId",ex.id).put("name",ex.name)
                .put("gewichtKg",5).put("gewichtProSeite",true)
                .put("hantelstangeId",barId).put("hantelstangeEigengewichtKg",1)
            val raw=JSONObject().put("format","TrainingsappRecommendation").put("schemaVersion",1)
                .put("quellTrainingId",source).put("trainingsphaseId",phase).put("planId","A")
                .put("empfehlungen",org.json.JSONArray().put(item))
            store.saveRecommendation(TrainingRecommendation.parse(raw.toString()))
            assertEquals("20",store.newDraft("B",phase,start+2).single().sets.first().weight)
            val draft=store.newDraft("A",phase,start+2)
            assertEquals("5",draft.single().sets.first().weight)
            assertFalse(draft.single().sets.first().completed)
            assertEquals("12",draft.single().sets.first().reps)
            assertEquals(true,draft.single().sets.first().weightPerSide)
            assertEquals(barId,draft.single().sets.first().barId!!)
            // Discarding a draft leaves recommendations available.
            assertEquals("5",store.newDraft("A",phase,start+2).single().sets.first().weight)
            draft.single().sets.forEach {it.completed=true}
            val next=store.saveSession("A",false,"",0,draft,phase,start+2)
            assertNull(store.pendingRecommendation(phase,"A"))
            assertEquals(11.0,store.sets(next).first().actualWeight!!,0.00001)
            assertEquals(10.0,store.sets(source).first().actualWeight!!,0.00001)
            assertEquals(110.0,store.performanceHistory("A",phase)[next]!!.result.index!!,0.00001)
            assertEquals(1,store.progressDirection(store.session(next)!!,ex))
            store.saveBar(Hantelstange(barId,"Umbenannt",2.0))
            store.deleteBar(barId)
            assertTrue(store.bars().isEmpty())
            assertTrue(store.bars(true).single().archived)
            assertEquals(1.0,store.sets(next).first().barKg!!,0.0)
            assertEquals("Kurzhantelstange",store.sets(next).first().barName)
            val exported=DataExport.workoutText(store,next)
            assertTrue(exported.contains("planId: A"))
            assertTrue(exported.contains("hantelstangeEigengewichtKg: 1.0"))
            assertTrue(exported.contains("tatsaechlichesGewichtKg: 11.0"))
            val backup=store.backupJson()
            store.restoreJson(backup)
            assertEquals(11.0,store.sets(next).first().actualWeight!!,0.0)
            assertTrue(store.bars(true).single().archived)
            try {store.saveRecommendation(TrainingRecommendation.parse(raw.toString()));fail("Stale recommendation accepted")}
            catch(_:IllegalArgumentException) {}
        }
        context.deleteDatabase("training.db")
    }

    @Test fun malformedRecommendationRejected() {
        val root=JSONObject().put("format","TrainingsappRecommendation").put("schemaVersion",1)
            .put("quellTrainingId",1).put("trainingsphaseId",1).put("planId","A")
        val item=JSONObject().put("uebungId",1).put("name","Übung").put("gewichtKg",5)
        fun reject() {
            root.put("empfehlungen",org.json.JSONArray().put(item))
            try {TrainingRecommendation.parse(root.toString());fail("Invalid input accepted")}
            catch(e:Exception) { assertTrue(e is IllegalArgumentException || e is IllegalStateException || e is org.json.JSONException) }
        }
        reject()
        item.put("gewichtProSeite",true)
        reject()
        item.put("gewichtProSeite",false).put("hantelstangeId",1)
        reject()
        item.remove("hantelstangeId")
        item.put("gewichtKg","5")
        reject()
    }
}
