package com.example.healtapp.features.social.presentation

import com.example.healtapp.features.profile.presentation.ProfileEditUiState
import com.example.healtapp.features.profile.presentation.canEditSocialProfile
import org.junit.Assert.*
import org.junit.Test

class OwnSocialProfileRulesTest {
    @Test
    fun selfDoesNotShowFriendStatusEvenIfServerReportsIt() {
        assertNull(profileRelationshipLabel(isSelf = true, isFriend = true, isBlocked = false))
        assertEquals("В друзьях", profileRelationshipLabel(isSelf = false, isFriend = true, isBlocked = false))
        assertEquals("Заблокирован", profileRelationshipLabel(isSelf = false, isFriend = true, isBlocked = true))
    }

    @Test
    fun editorRequiresLoadedProfileButAllowsRetryOfValidDraft() {
        val missing = ProfileEditUiState(isLoading = false, error = "Offline")
        assertFalse(missing.canEditSocialProfile)
        val loaded = missing.copy(hasLoadedProfile = true, error = "Correct a field")
        assertTrue(loaded.canEditSocialProfile)
        assertFalse(loaded.copy(isUploadingAvatar = true).canEditSocialProfile)
        assertFalse(loaded.copy(isSaving = true).canEditSocialProfile)
    }
}
