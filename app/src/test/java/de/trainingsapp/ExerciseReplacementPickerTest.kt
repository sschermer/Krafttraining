package de.trainingsapp

import android.app.AlertDialog
import android.app.Application
import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExerciseReplacementPickerTest {
    private lateinit var app: Application
    private lateinit var controller: ActivityController<MainActivity>
    private lateinit var identity: Store.PlanIdentity
    private var phaseId = 0L
    private lateinit var original: Exercise
    private lateinit var existing: Exercise
    private lateinit var replacement: Exercise
    private lateinit var archived: Exercise

    @Before fun prepare() {
        app = RuntimeEnvironment.getApplication()
        app.deleteDatabase("training.db")
        app.getSharedPreferences("unfinished_workout", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("software_updates", Context.MODE_PRIVATE).edit().clear()
            .putBoolean("auto_check", false).commit()
        Store(app).use { store ->
            phaseId = store.activePhase()!!.id
            identity = store.planIdentities(phaseId).first()
            original = store.exercise(13L)!!
            existing = store.exercise(24L)!!
            replacement = store.exercise(22L)!!
            store.upsertExercise(Exercise(0L,"Archived picker test","Eigene Kategorie","reps","",false,true))
            archived = store.exercises(includeArchived=true).first { it.name=="Archived picker test" }
            store.savePlanEntries(identity.key,phaseId,listOf(original.id to 3,existing.id to 2))
        }
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    }

    @After fun cleanUp() { controller.close() }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun latest(): AlertDialog { idle(); return ShadowAlertDialog.getLatestAlertDialog() }
    private fun search(dialog: AlertDialog): EditText =
        dialog.window!!.decorView.findViewWithTag<EditText>("exercise_picker_search")
    private fun action(dialog: AlertDialog, ex: Exercise): Button? =
        dialog.window!!.decorView.findViewWithTag<Button>("exercise_catalog_action_"+ex.id)
    private fun category(dialog: AlertDialog, name: String): Button? =
        dialog.window!!.decorView.findViewWithTag<Button>("exercise_catalog_category_"+name)
    private fun buttons(view: View): List<Button> = when(view) {
        is Button -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { buttons(view.getChildAt(it)) }
        else -> emptyList()
    }
    private fun planRows(): List<Pair<Long,Int>> = Store(app).use {store->
        store.planEntries(identity.key,phaseId).map {it.first.id to it.second}
    }
    private fun openPlan(): AlertDialog {
        val method = MainActivity::class.java.getDeclaredMethod(
            "planEditor", Long::class.javaPrimitiveType!!, Store.PlanIdentity::class.java)
        method.isAccessible = true
        method.invoke(controller.get(),phaseId,identity)
        return latest()
    }
    private fun openReplacement(plan: AlertDialog): AlertDialog {
        assertTrue(buttons(plan.window!!.decorView).first {it.text.toString()=="⋯"}.performClick())
        val menu = latest()
        val list = menu.listView
        assertEquals("Übung ersetzen",list.adapter.getItem(3).toString())
        assertTrue(list.performItemClick(list.adapter.getView(3,null,list),3,list.adapter.getItemId(3)))
        return latest()
    }

    @Test fun planReplacementUsesCatalogSearchAndKeepsPositionAndTargetSets() {
        val plan = openPlan()
        val picker = openReplacement(plan)
        assertTrue(picker.isShowing)
        assertNotNull(search(picker))
        // Categories are initially collapsed, and may be expanded together.
        assertNull(action(picker,replacement))
        assertTrue(category(picker,replacement.category)!!.performClick())
        assertNotNull(action(picker,replacement))
        assertTrue(category(picker,"Beine – kniedominant")!!.performClick())
        assertNotNull(action(picker,replacement))
        // Search includes equipment and excludes already selected and archived exercises.
        search(picker).setText("kabelturm")
        assertNotNull(action(picker,replacement))
        search(picker).setText(existing.name)
        assertNull(action(picker,existing))
        search(picker).setText(archived.name)
        assertNull(action(picker,archived))
        search(picker).setText(replacement.name)
        assertTrue(action(picker,replacement)!!.performClick())
        idle()
        assertFalse(picker.isShowing)
        assertEquals(listOf(original.id to 3,existing.id to 2),planRows())
        assertTrue(plan.getButton(AlertDialog.BUTTON_POSITIVE).performClick())
        idle()
        assertEquals(listOf(replacement.id to 3,existing.id to 2),planRows())
    }

    @Test fun cancelPlanPickerLeavesPlanUntouched() {
        val plan = openPlan()
        val picker = openReplacement(plan)
        assertTrue(picker.getButton(AlertDialog.BUTTON_NEGATIVE).performClick())
        idle()
        assertTrue(plan.isShowing)
        assertEquals(listOf(original.id to 3,existing.id to 2),planRows())
        assertTrue(plan.getButton(AlertDialog.BUTTON_POSITIVE).performClick())
        idle()
        assertEquals(listOf(original.id to 3,existing.id to 2),planRows())
    }

    @Test fun workoutPickerPreservesCompletedSetsAndDoesNotChangePlan() {
        val entry=ExerciseDraft(original,mutableListOf(
            SetDraft(weight="10",reps="12",completed=true,weightPerSide=false),
            SetDraft(),SetDraft()))
        val other=ExerciseDraft(existing,mutableListOf(SetDraft(),SetDraft()))
        val draft=mutableListOf(entry,other)
        val field=MainActivity::class.java.getDeclaredField("draft")
        field.isAccessible=true
        field.set(controller.get(),draft)
        val method=MainActivity::class.java.getDeclaredMethod("replaceExerciseDialog",ExerciseDraft::class.java)
        method.isAccessible=true
        method.invoke(controller.get(),entry)
        val picker=latest()
        search(picker).setText(existing.name)
        assertNull(action(picker,existing))
        search(picker).setText(replacement.name)
        assertTrue(action(picker,replacement)!!.performClick())
        val confirm=latest()
        assertNotSame(picker,confirm)
        assertTrue(confirm.getButton(AlertDialog.BUTTON_NEGATIVE).performClick())
        idle()
        assertTrue(picker.isShowing)
        assertNull(entry.replacedById)
        assertEquals(2,draft.size)
        assertTrue(action(picker,replacement)!!.performClick())
        assertTrue(latest().getButton(AlertDialog.BUTTON_POSITIVE).performClick())
        idle()
        assertEquals(replacement.id,entry.replacedById)
        assertTrue(entry.sets.first().completed)
        assertEquals("12",entry.sets.first().reps)
        assertEquals(3,draft.size)
        assertEquals(replacement.id,draft[1].exercise.id)
        assertEquals(original.id,draft[1].replacementForId)
        assertEquals(1,draft[1].setNumberOffset)
        assertEquals(2,draft[1].sets.size)
        assertEquals(listOf(original.id to 3,existing.id to 2),planRows())
    }
}
