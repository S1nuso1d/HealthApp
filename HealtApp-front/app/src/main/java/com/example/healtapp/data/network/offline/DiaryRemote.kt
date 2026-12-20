package com.example.healtapp.data.network.offline

import com.example.healtapp.data.network.api.ActivityApi
import com.example.healtapp.data.network.api.HydrationApi
import com.example.healtapp.data.network.api.MealApi
import com.example.healtapp.data.network.api.SleepApi
import com.example.healtapp.data.network.api.StatesApi
import com.example.healtapp.data.network.dto.activity.ActivityCreateRequestDto
import com.example.healtapp.data.network.dto.hydration.CreateHydrationRequestDto
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.dto.sleep.CreateSleepRequestDto
import com.example.healtapp.data.network.dto.wellness.UserStateCreateDto
import com.google.gson.Gson
import com.google.gson.JsonObject
import javax.inject.Inject

class DiaryRemote @Inject constructor(
    private val hydration: HydrationApi,
    private val meal: MealApi,
    private val sleep: SleepApi,
    private val activity: ActivityApi,
    private val states: StatesApi,
    private val gson: Gson,
) {
    internal suspend fun history(owner: Int, diary: String): List<JsonObject> {
        val records = when (diary) {
            "hydration" -> hydration.getHydrationHistory(owner)
            "meal" -> meal.getMealHistory(owner)
            "sleep" -> sleep.getSleepHistory(owner)
            "activity" -> activity.getActivityHistory(owner)
            "states" -> states.listStates(owner)
            else -> error("Unknown diary")
        }
        return records.map { gson.toJsonTree(it).asJsonObject }
    }

    internal suspend fun send(owner: Int, record: DiaryRecord): JsonObject? {
        val id = record.row.serverId
        val match = record.row.revision?.let { "\"$it\"" }
        val (body, key) = record.row.pending.first()
        val result: Any = when (record.diary) {
            "hydration" -> if (body == null) {
                hydration.deleteHydration(requireNotNull(id), owner, key, match)
            } else {
                val request = gson.fromJson(body, CreateHydrationRequestDto::class.java)
                if (id == null) hydration.addHydration(request, owner, key)
                else hydration.updateHydration(id, request, owner, key, match)
            }
            "meal" -> if (body == null) {
                meal.deleteMeal(requireNotNull(id), owner, key, match)
            } else {
                val request = gson.fromJson(body, MealCreateRequestDto::class.java)
                if (id == null) meal.createMeal(request, owner, key)
                else meal.updateMeal(id, request, owner, key, match)
            }
            "sleep" -> if (body == null) {
                sleep.deleteSleep(requireNotNull(id), owner, key, match)
            } else {
                val request = gson.fromJson(body, CreateSleepRequestDto::class.java)
                if (id == null) sleep.addSleep(request, owner, key)
                else sleep.updateSleep(id, request, owner, key, match)
            }
            "activity" -> if (body == null) {
                activity.deleteActivity(requireNotNull(id), owner, key, match)
            } else {
                val request = gson.fromJson(body, ActivityCreateRequestDto::class.java)
                if (id == null) activity.createActivity(request, owner, key)
                else activity.updateActivity(id, request, owner, key, match)
            }
            "states" -> if (body == null) {
                states.deleteState(requireNotNull(id), owner, key, match)
            } else {
                val request = gson.fromJson(body, UserStateCreateDto::class.java)
                if (id == null) states.createState(request, owner, key)
                else states.updateState(id, request, owner, key, match)
            }
            else -> error("Unknown diary")
        }
        return if (body == null) null else gson.toJsonTree(result).asJsonObject
    }
}
