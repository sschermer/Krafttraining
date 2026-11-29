package de.trainingsapp

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class PlanKeyMigrationTest {
    private val uuid="01234567-89ab-4def-8123-456789abcdef"

    @Test fun lettersNeverFollowDisplayNameAndNewPhasesRestartAtA() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use { store ->
            val phase=store.activePhase()!!.id
            assertEquals(listOf("A","B"),store.planIdentities(phase).map {it.key})
            for(i in 3..27) {
                val created=store.createPlan(phase,"Plan $i")
                assertEquals(if(i<=26)('A'+(i-1)).toString() else "AA",created.key)
            }
            assertEquals("AB",store.nextPlanKey(phase))
            store.renamePlan(phase,"C","Anderer Name")
            assertEquals("Anderer Name",store.planName("C",phase))
            assertEquals("AB",store.nextPlanKey(phase))
            // A gap in an existing phase must not be filled by the next plan.
            assertEquals("F",PlanKeys.next(listOf("A","C","E")))
            assertEquals("AA",PlanKeys.successor("Z"))
            assertEquals("BA",PlanKeys.successor("AZ"))
            // Copy the plans in their display order, starting again at A.
            val copied=store.createPhase("Kopie",phase)
            assertEquals((('A'..'Z').map {it.toString()}+listOf("AA")),store.planIdentities(copied.id).map {it.key})
            assertEquals("Anderer Name",store.planName("C",copied.id))
            assertTrue(store.sessions("C",copied.id).isEmpty())
            val empty=store.createPhase("Neu")
            assertEquals(listOf("A","B"),store.planIdentities(empty.id).map {it.key})
            assertEquals("C",store.createPlan(empty.id,"Neuer Plan").key)
        }
        context.deleteDatabase("training.db")
    }

    @Test fun upgradeMigratesLegacyPlanReferencesAndPendingRecommendations() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        var phase=0L
        var session=0L
        var exerciseId=0L
        var generation=""
        val start=1_700_000_000_000L
        Store(context).use {store->
            phase=store.activePhase()!!.id
            val plan=store.createPlan(phase,"Dritter Plan")
            val ex=store.exercises().first {it.kind=="reps"}
            exerciseId=ex.id
            store.savePlanEntries(plan.key,phase,listOf(ex.id to 2))
            session=store.saveSession(plan.key,false,"",0,listOf(ExerciseDraft(ex,mutableListOf(
                SetDraft(weight="10",reps="12",completed=true,weightPerSide=false)
            ))),phase,start)
            val rec=TrainingRecommendation(session,phase,uuid,listOf(
                TrainingRecommendation.Item(ex.id,ex.name,1,11.0,false,null,null,13,null)
            ))
            val db=store.writableDatabase
            db.execSQL("UPDATE plan_identities SET plan_key=? WHERE phase_id=? AND plan_key='C'",arrayOf<Any>(uuid,phase))
            db.execSQL("UPDATE plans SET plan=? WHERE phase_id=? AND plan='C'",arrayOf<Any>(uuid,phase))
            db.execSQL("UPDATE sessions SET plan=? WHERE phase_id=? AND plan='C'",arrayOf<Any>(uuid,phase))
            db.execSQL("INSERT OR REPLACE INTO app_metadata(key,value) VALUES(?,?)",
                arrayOf("recommendation:"+phase+":"+uuid,rec.toJson()))
            generation=store.dataGeneration()
            db.version=6
        }
        Store(context).use {store->
            assertEquals(7,store.writableDatabase.version)
            assertEquals(generation,store.dataGeneration())
            assertEquals("C",store.resolveLocalPlanKey(phase,uuid))
            assertEquals("Dritter Plan",store.planName("C",phase))
            assertEquals("C",store.session(session)!!.plan)
            assertEquals(exerciseId,store.planEntries("C",phase).single().first.id)
            assertEquals(2,store.sessionPlan(session).single().target)
            assertEquals(10.0,store.sets(session).single().actualWeight!!,0.0)
            assertEquals("C",store.pendingRecommendation(phase,"C")!!.planId)
            assertEquals("11",store.newDraft("C",phase,start+1).single().sets.first().weight)
            assertEquals("D",store.nextPlanKey(phase))
        }
        context.deleteDatabase("training.db")
    }

    @Test fun oldBackupsMigrateUuidKeysWithoutLosingSessions() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use {store->
            val phase=store.activePhase()!!.id
            val plan=store.createPlan(phase,"Dritter Plan")
            val ex=store.exercises().first {it.kind=="time"}
            store.savePlanEntries(plan.key,phase,listOf(ex.id to 2))
            val session=store.saveSession(plan.key,false,"",0,listOf(ExerciseDraft(ex,mutableListOf(
                SetDraft(seconds="40",completed=true)
            ))),phase,1_700_000_000_000L)
            val backup=JSONObject(store.backupJson()).put("version",5)
            for(table in listOf("plan_identities","plans","sessions")) {
                val field=if(table=="plan_identities")"plan_key" else "plan"
                val rows=backup.getJSONArray(table)
                for(i in 0 until rows.length()) {
                    val row=rows.getJSONObject(i)
                    if(row.getString(field)=="C")row.put(field,uuid)
                }
            }
            val normalized=BackupValidation.validateAndNormalize(backup.toString())
            assertEquals(6,normalized.getInt("version"))
            assertEquals("C",normalized.getJSONArray("sessions").getJSONObject(0).getString("plan"))
            store.restoreJson(backup.toString())
            assertEquals("C",store.session(session)!!.plan)
            assertEquals(40,store.sets(session).single().seconds!!)
            assertEquals(2,store.planEntries("C",phase).single().second)
            assertEquals(2,store.sessionPlan(session).single().target)
            assertEquals("D",store.nextPlanKey(phase))
        }
        context.deleteDatabase("training.db")
    }

    @Test fun analysisExportsSeparateHistoricalTargetsFromCurrentPrefill() {
        val context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("training.db")
        Store(context).use {store->
            val phase=store.activePhase()!!.id
            val ex=store.exercises().first {it.kind=="time"}
            store.savePlanEntries("A",phase,listOf(ex.id to 2))
            val session=store.saveSession("A",false,"",0,listOf(ExerciseDraft(ex,mutableListOf(
                SetDraft(seconds="40",completed=true),SetDraft(seconds="40",completed=true)
            ))),phase,1_700_000_000_000L)
            store.savePlanEntries("A",phase,listOf(ex.id to 3))
            val rec=TrainingRecommendation(session,phase,"A",listOf(
                TrainingRecommendation.Item(ex.id,ex.name,1,null,null,null,null,null,45)
            ))
            store.saveRecommendation(rec)
            val result=JSONObject(DataExport.workoutJson(store,session).toString(Charsets.UTF_8))
            assertEquals(4,result.getInt("schemaVersion"))
            assertTrue(result.getString("zeitzone").isNotBlank())
            assertEquals(1_700_000_000_000L,result.getJSONObject("training").getLong("zeitstempelMillis"))
            assertEquals(2,result.getJSONArray("historischerPlan").getJSONObject(0).getInt("zielsaetze"))
            assertEquals(3,result.getJSONArray("aktuellerPlan").getJSONObject(0).getInt("zielsaetze"))
            assertEquals("Haltedauer",result.getJSONArray("aktuellerPlan").getJSONObject(0).getString("typ"))
            val index=result.getJSONObject("leistungsindex")
            assertEquals(100.0,index.getDouble("wert"),0.0)
            assertEquals(session,index.getLong("referenzTrainingId"))
            assertFalse(index.getBoolean("geschaetzt"))
            val ctx=result.getJSONObject("aktuellerKontext")
            assertTrue(ctx.getBoolean("phaseAktiv"))
            assertEquals(session,ctx.getLong("juengstesAbgeschlossenesTrainingId"))
            assertEquals(session,ctx.getJSONObject("gespeicherteEmpfehlung").getLong("quellTrainingId"))
            val prefill=ctx.getJSONArray("vorbelegungNaechstesTraining").getJSONObject(0).getJSONArray("saetze")
            assertEquals(3,prefill.length())
            assertEquals(45,prefill.getJSONObject(0).getInt("sekunden"))
            assertEquals(40,result.getJSONArray("uebungen").getJSONObject(0).getJSONArray("saetze").getJSONObject(0).getInt("sekunden"))
            val text=DataExport.fullTrainingText(store)
            assertTrue(text.contains("HISTORISCHER PLANSTAND"))
            assertTrue(text.contains("LEISTUNGSINDEX: 100"))
            assertTrue(text.contains("vorbelegungNaechstesTraining"))
            assertTrue(text.contains("Zeitzone: "))
            // No fake historical plan after a legacy import.
            store.writableDatabase.delete("session_plan_exercises","session_id=?",arrayOf(session.toString()))
            val old=JSONObject(DataExport.workoutJson(store,session).toString(Charsets.UTF_8))
            assertTrue(old.isNull("historischerPlan"))
            assertTrue(old.getJSONObject("leistungsindex").getBoolean("geschaetzt"))
            assertTrue(DataExport.workoutText(store,session).contains("Nicht dokumentiert (keine historischen Sollwerte ableiten)"))
        }
        context.deleteDatabase("training.db")
    }
}
