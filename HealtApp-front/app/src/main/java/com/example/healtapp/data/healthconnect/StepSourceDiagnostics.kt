package com.example.healtapp.data.healthconnect

internal sealed interface StepSourceDiagnostics {
    data object NotChecked : StepSourceDiagnostics
    data object Checking : StepSourceDiagnostics
    data object Unsupported : StepSourceDiagnostics
    data object PermissionRequired : StepSourceDiagnostics
    data object Empty : StepSourceDiagnostics
    data object Error : StepSourceDiagnostics
    data class Observed(val packages: List<String>) : StepSourceDiagnostics
}

internal fun classifyStepSourceWriters(packages: Iterable<String>): StepSourceDiagnostics {
    val writers = packages.filter(String::isNotBlank).distinct().sorted()
    return if (writers.isEmpty()) StepSourceDiagnostics.Empty else StepSourceDiagnostics.Observed(writers)
}

internal fun stepWriterLabel(packageName: String): String = when (packageName) {
    "com.xiaomi.wearable" -> "Mi Fitness"
    "com.xiaomi.hm.health" -> "Zepp Life"
    "com.huami.watch.hmwatchmanager" -> "Zepp"
    "com.sec.android.app.shealth" -> "Samsung Health"
    "com.garmin.android.apps.connectmobile" -> "Garmin Connect"
    "com.fitbit.FitbitMobile" -> "Google Health (Fitbit)"
    else -> packageName
}
