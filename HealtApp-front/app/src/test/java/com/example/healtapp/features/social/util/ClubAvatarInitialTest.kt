package com.example.healtapp.features.social.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ClubAvatarInitialTest {
    @Test fun skipsLeadingWhitespacePunctuationNumbersAndEmoji() {
        assertEquals("Q", clubAvatarInitial("  [QA-demo]"))
        assertEquals("\u0401", clubAvatarInitial("123 — \u0451\u0436"))
        assertEquals("B", clubAvatarInitial("\uD83C\uDF1F (book)"))
    }
    @Test fun fallsBackWhenThereIsNoLetterAndKeepsWholeSupplementaryLetter() {
        assertEquals("?", clubAvatarInitial("123 [--]"))
        assertEquals("?", clubAvatarInitial(""))
        val lowercaseDeseret = String(Character.toChars(0x10428))
        val uppercaseDeseret = String(Character.toChars(0x10400))
        assertEquals(uppercaseDeseret, clubAvatarInitial("[$lowercaseDeseret]"))
    }
}
