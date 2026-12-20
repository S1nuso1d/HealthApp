# Правила R8 для release-сборки HealthApp.
# Основная задача — не сломать Gson (он читает поля через рефлексию)
# и оставить читаемые стектрейсы в отчётах о падениях.

# Стектрейсы: имена файлов и номера строк
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Дженерики и аннотации нужны Gson/Retrofit для разбора типов
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# ---------- Gson ----------
# DTO и доменные модели сериализуются по именам полей: переименование их ломает.
-keep class com.example.healtapp.data.network.dto.** { *; }
-keep class com.example.healtapp.domain.model.** { *; }

-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# ---------- Retrofit ----------
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# ---------- OkHttp ----------
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ---------- Sentry ----------
-keepattributes *Annotation*
-dontwarn io.sentry.**

# ---------- Kotlin ----------
-keepclassmembers class kotlin.Metadata { public <methods>; }

# ---------- Health Connect / необязательные зависимости ----------
-dontwarn androidx.health.connect.**

# Релиз: отладочные логи не должны попадать в сборку (и в logcat пользователя)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Классы, которые Gson ХРАНИТ НА ДИСКЕ или читает из чужого JSON, а @SerializedName у полей нет.
# Без этих правил R8 переименует поля: данные, записанные одной версией приложения, не прочитает
# следующая (очередь отправки, история веса, дозы лекарств, чат), а Open Food Facts перестанет разбираться.
-keep class com.example.healtapp.features.activity.live.WorkoutWeatherInfo { *; }
-keep class com.example.healtapp.features.activity.live.WorkoutSessionMeta { *; }
-keep class com.example.healtapp.features.activity.live.WorkoutNotesPayload { *; }
-keep class com.example.healtapp.features.activity.live.OpenMeteoCurrentResponse { *; }
-keep class com.example.healtapp.features.sleep.audio.SleepSoundDaySummary { *; }
-keep class com.example.healtapp.features.meal.DishIngredient { *; }
-keep class com.example.healtapp.features.meal.DishIngredientsPayload { *; }
-keep class com.example.healtapp.data.network.offline.OfflineAction { *; }
-keep class com.example.healtapp.data.network.offline.PendingAiQuestion { *; }
-keep class com.example.healtapp.data.preferences.WeightEntry { *; }
-keep class com.example.healtapp.data.preferences.StoredChatMessage { *; }
-keep class com.example.healtapp.data.preferences.StoredChatSession { *; }
-keep class com.example.healtapp.data.preferences.PendingHydrationOp { *; }
-keep class com.example.healtapp.data.preferences.PendingSyncQueue { *; }
-keep class com.example.healtapp.data.preferences.PillDoseLog { *; }
-keep class com.example.healtapp.data.network.api.OpenFoodFactsResponse { *; }
-keep class com.example.healtapp.data.network.api.OpenFoodFactsProduct { *; }
-keep class com.example.healtapp.data.network.api.OpenFoodFactsNutriments { *; }
-keep class com.example.healtapp.data.healthconnect.FeedCursor { *; }
-keep class com.example.healtapp.data.healthconnect.FeedPage { *; }
