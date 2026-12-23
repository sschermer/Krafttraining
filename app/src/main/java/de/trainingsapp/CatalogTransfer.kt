package de.trainingsapp

import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

internal object CatalogTransfer {
    private val fields = listOf("ID","Name","Kategorie","Messart","Geräte","ProSeite","Archiviert")
    private const val limit = 8 * 1024 * 1024

    private fun values(e: Exercise) = listOf(if(e.id==0L) "" else e.id.toString(),e.name,e.category,e.kind,e.equipment,
        if(e.perSide) "1" else "0", if(e.archived) "1" else "0")

    fun export(items: List<Exercise>, excel: Boolean): ByteArray {
        val rows = items.map(::values)
        if(excel) return DataExport.workbook(listOf("Katalog"),listOf(fields to rows))
        val data = JSONArray()
        rows.forEach { data.put(JSONObject(fields.zip(it).toMap())) }
        return JSONObject().put("katalogVersion",1).put("uebungen",data).toString(2).toByteArray()
    }

    data class Preview(val before: List<Exercise>, val changes: List<Exercise>, val errors: List<String>,
                       val summary: String) {
        fun save(store: Store) {
            require(errors.isEmpty() && changes.isNotEmpty())
            val db = store.writableDatabase
            db.beginTransaction()
            try {
                check(store.exercises(true)==before) {"Katalog wurde geändert. Bitte erneut importieren."}
                changes.forEach { store.upsertExercise(it) }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
    }

    fun preview(store: Store, input: InputStream): Preview {
        val bytes = bounded(input,limit)
        val rows = if(bytes.firstOrNull()==80.toByte()) excelRows(bytes) else jsonRows(bytes)
        val before = store.exercises(true)
        val existing = before.associateBy { it.id }
        val used = mutableSetOf<Long>()
        store.readableDatabase.rawQuery("""SELECT exercise_id FROM plans UNION SELECT exercise_id FROM training_sets
            UNION SELECT exercise_id FROM session_plan_exercises UNION SELECT original_exercise_id FROM exercise_swaps
            UNION SELECT replacement_exercise_id FROM exercise_swaps""",null).use {
            while(it.moveToNext()) used.add(it.getLong(0))
        }
        val seen = mutableSetOf<Long>()
        val names = before.map { it.name.trim().lowercase() }.toMutableSet()
        val errors = mutableListOf<String>()
        val changes = mutableListOf<Exercise>()
        var same = 0
        for((line,row) in rows) {
            try {
                require(row.size==fields.size && row.all { it.length<=32767 && '\u0000' !in it }) {"Ungültige Felder"}
                val id = if(row[0].isBlank()) 0L else {
                    val key = row[0].trim().toLongOrNull()
                    require(key!=null && key>0) {"Positive ID oder leeres Feld erwartet"}
                    require(seen.add(key)) {"Doppelte ID"}
                    if (key in existing) key else 0L
                }
                val old = existing[id]
                val name = row[1].trim()
                val category = row[2].trim()
                require(name.length<=1024 && category.length<=1024 && row[4].length<=2048) {"Text zu lang für die Datensicherung"}
                require(name.isNotEmpty() && category.isNotEmpty()) {"Name oder Kategorie fehlt"}
                require(row[3] in listOf("reps","time")) {"Messart muss reps oder time sein"}
                fun flag(i:Int) = when(row[i].lowercase()) {
                    "0","false" -> false
                    "1","true" -> true
                    else -> error(fields[i]+" muss 0 oder 1 sein")
                }
                val e = Exercise(id,name,category,row[3],row[4],flag(5),flag(6))
                if(old!=null && id in used) require(old.kind==e.kind && old.perSide==e.perSide) {
                    "Messart und Gewichtsbezug für $name sind bereits in Verwendung"
                }
                if(old?.name?.lowercase()!=name.lowercase()) require(names.add(name.lowercase())) {"Name bereits vorhanden ($name)"}
                if(e==old) same++ else changes.add(e)
            } catch(ex:Exception) { errors.add("Zeile $line – "+ex.message) }
        }
        val added = changes.count { it.id==0L }
        val categories = changes.map { it.category }.distinct() - (Store.CATEGORIES + before.map { it.category }).toSet()
        val summary = buildString {
            appendLine("$added neu · ${changes.size-added} geändert · $same unverändert")
            appendLine("Neue Kategorien (${categories.size}) "+categories.take(15).joinToString())
            appendLine("Fehler (${errors.size})")
            errors.take(30).forEach { appendLine(it) }
            if(errors.isNotEmpty()) appendLine("Bitte alle Fehler beheben. Es wird nichts übernommen.")
            appendLine("Fehlende Zeilen bleiben unverändert.")
            for(e in changes.take(100)) {
                val old = existing[e.id]
                appendLine()
                appendLine(if(old==null) "+ ${e.name} · ${e.category}" else "#${e.id} ${old.name}")
                if(old!=null) {
                    val a = values(old)
                    val b = values(e)
                    fields.indices.filter { a[it]!=b[it] }.forEach { appendLine("${fields[it]}  ${a[it]} → ${b[it]}") }
                } else appendLine(values(e).drop(3).joinToString(" · "))
            }
            if(changes.size>100) appendLine("Weitere Änderungen: ${changes.size-100}")
        }
        return Preview(before,changes,errors,summary)
    }

    private fun jsonRows(bytes:ByteArray): List<Pair<Int,List<String>>> {
        val root = JSONObject(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"))
        require(root.get("katalogVersion").toString()=="1") {"Keine unterstützte Katalogdatei"}
        val data = root.getJSONArray("uebungen")
        require(data.length()<=10000)
        return List(data.length()) { i ->
            val obj = data.optJSONObject(i)
            val row = if(obj==null || obj.keys().asSequence().any { it !in fields }) emptyList()
            else fields.mapNotNull { key ->
                val v = obj.opt(key)
                when {
                    key=="ID" && obj.isNull(key) -> ""
                    v is String -> v
                    key in listOf("ID","ProSeite","Archiviert") && (v is Number || v is Boolean) -> v.toString()
                    else -> null
                }
            }
            i+1 to row
        }
    }

    private fun bounded(input:InputStream,max:Int):ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while(true) {
            val n = input.read(buffer)
            if(n<0) return out.toByteArray()
            require(out.size()+n<=max) {"Katalogdatei zu groß"}
            out.write(buffer,0,n)
        }
    }

    private fun excelRows(bytes:ByteArray): List<Pair<Int,List<String>>> {
        val files = mutableMapOf<String,ByteArray>()
        var remaining = limit
        ZipInputStream(bytes.inputStream()).use { zip ->
            var count = 0
            while(true) {
                val entry = zip.nextEntry ?: break
                require(++count<=200 && entry.name !in files)
                val data = bounded(zip,remaining)
                remaining -= data.size
                files[entry.name] = data
            }
        }
        fun parse(data:ByteArray, visit:(XmlPullParser,Boolean)->Unit) {
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false)
            p.setInput(data.inputStream(),"UTF-8")
            while(true) when(p.nextToken()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.DOCDECL -> error("XML-Dokumenttyp nicht erlaubt")
                XmlPullParser.START_TAG -> visit(p,true)
                XmlPullParser.END_TAG -> visit(p,false)
            }
        }
        val strings = mutableListOf<String>()
        val value = StringBuilder()
        files["xl/sharedStrings.xml"]?.let { data ->
            parse(data) { p,start ->
                if(p.name=="si" && start) value.clear()
                else if(p.name=="t" && start) value.append(p.nextText())
                else if(p.name=="si" && !start) strings.add(value.toString())
            }
        }
        val rows = mutableListOf<Pair<Int,List<String>>>()
        var cells = mutableMapOf<Int,String>()
        var type = ""
        var column = 0
        var line = 0
        var chars = 0
        val sheet = files["xl/worksheets/sheet1.xml"] ?: error("Katalogblatt fehlt")
        parse(sheet) { p,start ->
            when(p.name) {
                "row" -> if(start) {
                    cells = mutableMapOf()
                    line = p.getAttributeValue(null,"r")?.toIntOrNull() ?: line+1
                } else if(cells.values.any { it.isNotBlank() }) {
                    require(rows.size<=10000)
                    rows.add(line to List(fields.size) { cells[it].orEmpty() })
                }
                "c" -> if(start) {
                    val address = p.getAttributeValue(null,"r").orEmpty()
                    require(address.matches(Regex("[A-G][0-9]+"))) {"Ungültige Spalte $address"}
                    column = address.first()-'A'
                    require(column !in cells)
                    type = p.getAttributeValue(null,"t") ?: "n"
                    require(type in listOf("s","inlineStr","n","b","str")) {"Zellfehler $address"}
                    value.clear()
                } else {
                    val v = if(type=="s") strings[value.toString().toInt()] else value.toString()
                    chars += v.length
                    require(chars<=limit)
                    cells[column] = v
                }
                "t","v" -> if(start) value.append(p.nextText())
                "f" -> error("Formeln in Zeile $line bitte durch Werte ersetzen")
            }
        }
        require(rows.firstOrNull()?.second==fields) {"Bitte die unveränderte Kopfzeile des Katalogexports verwenden."}
        return rows.drop(1)
    }
}
