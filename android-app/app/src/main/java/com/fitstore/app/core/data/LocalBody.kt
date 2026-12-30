package com.fitstore.app.core.data

import android.content.Context
import androidx.core.content.edit
import com.fitstore.app.core.domain.BodyProgress
import com.fitstore.app.core.model.BodyRecord
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.TrainedDay
import com.fitstore.app.core.model.WorkoutSession
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Training totals the figure grows from. */
interface BodyRepository {
    val record: StateFlow<BodyRecord>
    /** Adds a finished workout to the totals the figure grows from. */
    fun trained(session: WorkoutSession)
    fun clear()
}

/** Keeps the totals on this phone, so the figure's progress survives closing the app. */
@Singleton
class LocalBodyRepository @Inject constructor(@ApplicationContext context: Context) : BodyRepository {
    private val prefs = context.getSharedPreferences("body", Context.MODE_PRIVATE)
    override val record = MutableStateFlow(runCatching { read() }.getOrDefault(BodyRecord()))

    init {
        // An earlier version could save body proportions from the camera. They are no longer used, so drop them.
        if (prefs.getString("record", null)?.contains("\"scan\"") == true) save(record.value)
    }

    override fun trained(session: WorkoutSession) {
        val sets = BodyProgress.sets(session)
        if (sets.isEmpty()) return
        val date = session.startedAt.toLocalDate()
        val old = record.value.trained.find { it.date == date }?.sets.orEmpty()
        val day = TrainedDay(date, (old.keys + sets.keys).associateWith { (old[it] ?: 0f) + (sets[it] ?: 0f) })
        save(record.value.copy(trained = record.value.trained.filterNot { it.date == date } + day))
    }

    override fun clear() {
        prefs.edit { clear() }
        record.value = BodyRecord()
    }

    private fun save(new: BodyRecord) {
        record.value = new
        prefs.edit { putString("record", write(new).toString()) }
    }

    private fun write(r: BodyRecord) = JSONObject().apply {
        put("trained", JSONArray(r.trained.map { d ->
            JSONObject().put("date", d.date.toString()).put("sets", JSONObject().apply { d.sets.forEach { (m, n) -> put(m.name, n.toDouble()) } })
        }))
    }

    private fun read(): BodyRecord {
        val json = JSONObject(prefs.getString("record", null) ?: return BodyRecord())
        val days = json.getJSONArray("trained")
        return BodyRecord(List(days.length()) { i ->
            val d = days.getJSONObject(i)
            val sets = d.getJSONObject("sets")
            val known = Muscle.entries.filter { sets.has(it.name) }.associateWith { sets.getDouble(it.name).toFloat() }
            // Before 0.1.8 biceps and triceps were saved together as arms.
            val arms = if (sets.has("Arms")) sets.getDouble("Arms").toFloat() else 0f
            TrainedDay(LocalDate.parse(d.getString("date")), if (arms > 0f) known + mapOf(Muscle.Biceps to arms, Muscle.Triceps to arms) else known)
        })
    }
}
