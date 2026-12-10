package com.example.coursepaymentmanager.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CourseRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    @Synchronized
    fun getCourses(): List<Course> {
        val raw = prefs.getString(KEY_COURSES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    add(parseCourse(array.getJSONObject(i)))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun getCourseById(courseId: String): Course? {
        return getCourses().firstOrNull { it.id == courseId }
    }

    @Synchronized
    fun saveCourses(courses: List<Course>) {
        val array = JSONArray()
        courses.forEach { array.put(serializeCourse(it)) }
        prefs.edit().putString(KEY_COURSES, array.toString()).apply()
    }

    @Synchronized
    fun upsertCourse(course: Course) {
        val current = getCourses().toMutableList()
        val index = current.indexOfFirst { it.id == course.id }
        if (index >= 0) {
            current[index] = course
        } else {
            current.add(course)
        }
        saveCourses(current)
    }

    @Synchronized
    fun deleteCourse(courseId: String) {
        saveCourses(getCourses().filterNot { it.id == courseId })
    }

    @Synchronized
    fun markEventNotified(courseId: String, eventStartMillis: Long) {
        val current = getCourses().map { course ->
            if (course.id == courseId) {
                course.copy(lastNotifiedEventStartMillis = eventStartMillis)
            } else {
                course
            }
        }
        saveCourses(current)
    }

    @Synchronized
    fun hasSessionOnDate(course: Course, dateMillis: Long): Boolean {
        val targetDate = toLocalDate(dateMillis)
        return course.currentCycleSessions.any { toLocalDate(it.dateMillis) == targetDate }
    }

    /**
     * Records a Held or Cancelled session.
     * Returns the updated Course, or null if not found.
     */
    @Synchronized
    fun recordSessionOutcome(
        courseId: String,
        dateMillis: Long,
        held: Boolean,
        note: String = ""
    ): Course? {
        val current = getCourses().toMutableList()
        val idx = current.indexOfFirst { it.id == courseId }
        if (idx < 0) return null

        val course = current[idx]
        val targetDate = toLocalDate(dateMillis)

        // Prevent duplicate entry on the same date; replace if user changes decision
        val updatedSessions = course.currentCycleSessions
            .filterNot { toLocalDate(it.dateMillis) == targetDate }
            .toMutableList()

        // If already at 4 held sessions and trying to add another held one, keep capped until payment confirmed
        if (held && updatedSessions.count { it.held } >= 4) {
            return course
        }

        updatedSessions.add(
            SessionRecord(
                dateMillis = dateMillis,
                held = held,
                note = note
            )
        )

        val updated = course.copy(currentCycleSessions = updatedSessions)
        current[idx] = updated
        saveCourses(current)
        return updated
    }

    /**
     * Confirms payment after 4 sessions and resets the session counter to 0 (ready for 1..4 again).
     */
    @Synchronized
    fun confirmPaymentAndReset(courseId: String): Course? {
        val current = getCourses().toMutableList()
        val idx = current.indexOfFirst { it.id == courseId }
        if (idx < 0) return null

        val course = current[idx]
        val paidDates = course.heldSessions.map { it.dateMillis }
        val newPayment = PaymentRecord(
            paidAtMillis = System.currentTimeMillis(),
            amount = course.amount,
            sessionDates = paidDates
        )

        val updated = course.copy(
            currentCycleSessions = emptyList(),
            paymentHistory = listOf(newPayment) + course.paymentHistory,
            isPrePaidCycleFunded = course.paymentType == PaymentType.PRE_PAID
        )
        current[idx] = updated
        saveCourses(current)
        return updated
    }

    private fun toLocalDate(millis: Long): LocalDate {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    private fun serializeCourse(c: Course): JSONObject {
        val sessionsArr = JSONArray()
        c.currentCycleSessions.forEach { s ->
            sessionsArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("dateMillis", s.dateMillis)
                    put("held", s.held)
                    put("note", s.note)
                }
            )
        }

        val paymentsArr = JSONArray()
        c.paymentHistory.forEach { p ->
            val datesArr = JSONArray()
            p.sessionDates.forEach { datesArr.put(it) }
            paymentsArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("paidAtMillis", p.paidAtMillis)
                    put("amount", p.amount)
                    put("sessionDates", datesArr)
                }
            )
        }

        return JSONObject().apply {
            put("id", c.id)
            put("name", c.name)
            put("trainingDay", c.trainingDay)
            put("amount", c.amount)
            put("currency", c.currency)
            put("paymentType", c.paymentType.name)
            put("contactName", c.contactName)
            put("contactPhone", c.contactPhone)
            put("currentCycleSessions", sessionsArr)
            put("paymentHistory", paymentsArr)
            if (c.lastNotifiedEventStartMillis != null) {
                put("lastNotifiedEventStartMillis", c.lastNotifiedEventStartMillis)
            }
            put("isPrePaidCycleFunded", c.isPrePaidCycleFunded)
        }
    }

    private fun parseCourse(obj: JSONObject): Course {
        val sessionsArr = obj.optJSONArray("currentCycleSessions") ?: JSONArray()
        val sessions = buildList {
            for (i in 0 until sessionsArr.length()) {
                val s = sessionsArr.getJSONObject(i)
                add(
                    SessionRecord(
                        id = s.optString("id"),
                        dateMillis = s.getLong("dateMillis"),
                        held = s.getBoolean("held"),
                        note = s.optString("note", "")
                    )
                )
            }
        }

        val paymentsArr = obj.optJSONArray("paymentHistory") ?: JSONArray()
        val payments = buildList {
            for (i in 0 until paymentsArr.length()) {
                val p = paymentsArr.getJSONObject(i)
                val dArr = p.optJSONArray("sessionDates") ?: JSONArray()
                val dates = buildList {
                    for (j in 0 until dArr.length()) add(dArr.getLong(j))
                }
                add(
                    PaymentRecord(
                        id = p.optString("id"),
                        paidAtMillis = p.getLong("paidAtMillis"),
                        amount = p.getDouble("amount"),
                        sessionDates = dates
                    )
                )
            }
        }

        val typeName = obj.optString("paymentType", PaymentType.POST_PAID.name)
        val paymentType = runCatching { PaymentType.valueOf(typeName) }
            .getOrDefault(PaymentType.POST_PAID)

        return Course(
            id = obj.getString("id"),
            name = obj.getString("name"),
            trainingDay = obj.optString("trainingDay", ""),
            amount = obj.optDouble("amount", 0.0),
            currency = obj.optString("currency", "€"),
            paymentType = paymentType,
            contactName = obj.optString("contactName", ""),
            contactPhone = obj.optString("contactPhone", ""),
            currentCycleSessions = sessions,
            paymentHistory = payments,
            lastNotifiedEventStartMillis = if (obj.has("lastNotifiedEventStartMillis")) {
                obj.getLong("lastNotifiedEventStartMillis")
            } else {
                null
            },
            isPrePaidCycleFunded = obj.optBoolean("isPrePaidCycleFunded", false)
        )
    }

    companion object {
        private const val PREFS_NAME = "course_payment_prefs"
        private const val KEY_COURSES = "courses_json"
    }
}
