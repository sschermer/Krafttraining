package de.trainingsapp

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** Clipboard-only instructions; never a backup or an executed command. */
data class TrainingRecommendation(val sourceId:Long,val phaseId:Long,val planId:String,
                                  val items:List<Item>) {
    data class Item(val exerciseId:Long,val name:String,val number:Int?,val weight:Double?,
                    val perSide:Boolean?,val barId:Long?,val barKg:Double?,val reps:Int?,val seconds:Int?,
                    val barName:String?=null) {
        fun toJson():JSONObject = JSONObject().put("uebungId",exerciseId).put("name",name).also { o ->
            number?.let {o.put("satz",it)}
            weight?.let {o.put("gewichtKg",it);o.put("gewichtProSeite",perSide)}
            barId?.let {o.put("hantelstangeId",it)}
            barKg?.let {o.put("hantelstangeEigengewichtKg",it)}
            reps?.let {o.put("wiederholungen",it)}
            seconds?.let {o.put("sekunden",it)}
        }
        fun summary():String = listOfNotNull(
            weight?.let {formatNumber(it)+" kg"+(if(perSide==true)" pro Seite · "+barName+" ("+formatNumber(barKg!!)+" kg) = "+formatNumber(2*it+barKg)+" kg gesamt" else " gesamt")},
            reps?.let {"$it Wdh."},seconds?.let {"$it s"}
        ).joinToString(" · ")
    }

    fun toJson():String = JSONObject().put("format","TrainingsappRecommendation")
        .put("schemaVersion",1).put("quellTrainingId",sourceId).put("trainingsphaseId",phaseId)
        .put("planId",planId).put("empfehlungen",JSONArray().also { arr -> items.forEach {arr.put(it.toJson())} }).toString()

    fun validate(store:Store):TrainingRecommendation {
        val source=store.session(sourceId) ?: error("Quelltraining nicht gefunden.")
        require(store.activePhase()?.id==phaseId && source.phaseId==phaseId && source.plan==planId) {"Trainingsphase oder Plan stimmt nicht überein."}
        require(store.sessions(planId,phaseId).lastOrNull()?.id==sourceId) {"Diese Empfehlung ist veraltet: Das Quelltraining ist nicht das letzte Training dieses Plans."}
        val planned=store.planEntries(planId,phaseId).associate {it.first.id to it}
        val bars=store.bars().associateBy {it.id}
        val validated=items.map { item ->
            val (ex,count)=planned[item.exerciseId] ?: error("Übung nicht im aktuellen Plan: "+item.name)
            require(ex.name==item.name && !ex.archived) {"Übungsname oder ID stimmt nicht überein: "+item.name}
            require(item.number==null || item.number in 1..count) {"Ungültige Satznummer bei "+item.name}
            require(if(ex.kind=="time")item.reps==null else item.seconds==null) {"Falscher Übungstyp bei "+item.name}
            val bar=if(item.perSide==true)bars[item.barId] ?: error("Hantelstange nicht verfügbar.") else null
            require(bar==null || bar.kg==item.barKg) {"Eigengewicht der Hantelstange hat sich geändert."}
            item.copy(barName=bar?.name)
        }
        for(group in validated.groupBy {it.exerciseId}.values) {
            require(group.size==1 || (group.all {it.number!=null} && group.map {it.number}.distinct().size==group.size)) {"Überlappende Empfehlungen für "+group.first().name}
        }
        return copy(items=validated)
    }

    fun applyTo(row:SetDraft,exerciseId:Long,number:Int) {
        val item=items.firstOrNull {it.exerciseId==exerciseId && (it.number==null || it.number==number)} ?: return
        item.weight?.let {
            row.weight=formatNumber(it);row.weightPerSide=item.perSide
            row.barId=item.barId;row.barName=item.barName;row.barKg=item.barKg
        }
        item.reps?.let {row.reps=it.toString()}
        item.seconds?.let {row.seconds=it.toString()}
    }

    companion object {
        fun parse(input:String):TrainingRecommendation {
            val raw=input.trim()
            require(raw.length<=65536) {"Empfehlung ist zu groß."}
            BackupValidation.checkDocumentBounds(raw)
            val tok=JSONTokener(raw)
            val root=tok.nextValue() as? JSONObject ?: error("JSON-Objekt erwartet.")
            require(tok.nextClean().code==0) {"Zusätzlicher Text nach JSON."}
            fun keys(o:JSONObject,allowed:Set<String>,required:Set<String>) {
                val actual=o.keys().asSequence().toSet()
                require(actual.all {it in allowed} && actual.containsAll(required) && actual.none {o.isNull(it)}) {"Unbekanntes, fehlendes oder leeres JSON-Feld."}
            }
            fun numeric(o:JSONObject,key:String,min:Double,max:Double):Double {
                val n=o.get(key) as? Number ?: error("Zahl erwartet: "+key)
                return n.toDouble().also {require(it.isFinite() && it in min..max) {"Ungültiger Wert: "+key}}
            }
            fun integer(o:JSONObject,key:String,max:Long):Long {
                val d=numeric(o,key,1.0,max.toDouble())
                require(d==d.toLong().toDouble()) {"Ganze Zahl erwartet: "+key}
                return d.toLong()
            }
            val rootFields=setOf("format","schemaVersion","quellTrainingId","trainingsphaseId","planId","empfehlungen")
            keys(root,rootFields,rootFields)
            require(root.get("format")=="TrainingsappRecommendation" && integer(root,"schemaVersion",1)==1L) {"Unbekanntes Empfehlungsformat."}
            val plan=root.get("planId") as? String ?: error("Plan-ID erwartet.")
            require(plan.length in 1..36) {"Ungültige Plan-ID."}
            val array=root.getJSONArray("empfehlungen")
            require(array.length() in 1..1000) {"Keine oder zu viele Empfehlungen."}
            val required=setOf("uebungId","name")
            val allowed=required+setOf("satz","gewichtKg","gewichtProSeite","hantelstangeId","hantelstangeEigengewichtKg","wiederholungen","sekunden")
            val items=(0 until array.length()).map { i ->
                val o=array.getJSONObject(i)
                keys(o,allowed,required)
                val name=o.get("name") as? String ?: error("Übungsname erwartet.")
                require(name.isNotBlank() && name.length<=1024) {"Ungültiger Übungsname."}
                val weight=if(o.has("gewichtKg"))numeric(o,"gewichtKg",0.0,100000.0) else null
                val perSide=if(weight!=null) o.get("gewichtProSeite") as? Boolean ?: error("Gewichtsbezug erwartet.") else null
                require(weight!=null || !o.has("gewichtProSeite")) {"Gewichtsbezug ohne Gewicht."}
                val barId=if(perSide==true)integer(o,"hantelstangeId",1_000_000_000_000) else null
                val barKg=if(perSide==true)numeric(o,"hantelstangeEigengewichtKg",Double.MIN_VALUE,1000.0) else null
                require(perSide==true || (!o.has("hantelstangeId") && !o.has("hantelstangeEigengewichtKg"))) {"Stangenangabe ohne Seitengewicht."}
                val reps=if(o.has("wiederholungen"))integer(o,"wiederholungen",1_000_000).toInt() else null
                val seconds=if(o.has("sekunden"))integer(o,"sekunden",31_536_000).toInt() else null
                require(weight!=null || reps!=null || seconds!=null) {"Leere Empfehlung."}
                Item(integer(o,"uebungId",1_000_000_000_000),name,
                    if(o.has("satz"))integer(o,"satz",100).toInt() else null,weight,perSide,barId,barKg,reps,seconds)
            }
            return TrainingRecommendation(integer(root,"quellTrainingId",1_000_000_000_000),
                integer(root,"trainingsphaseId",1_000_000_000_000),plan,items)
        }
    }
}