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
