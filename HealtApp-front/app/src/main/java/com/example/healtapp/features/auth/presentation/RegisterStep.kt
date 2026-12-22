package com.example.healtapp.features.auth.presentation

enum class RegisterStep(val index: Int, val title: String) {
    Credentials(0, "Аккаунт"),
    Verify(1, "Подтверждение"),
    Profile(2, "О вас"),
    ;

    companion object {
        val wizardSteps = entries
        const val totalWizardSteps = 3
    }
}
