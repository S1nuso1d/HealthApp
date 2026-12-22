package com.example.healtapp.miband

private val standardBand8Name = Regex(
    """(?:xiaomi\s+)?(?:mi\s+)?(?:smart\s+)?band\s+8|m2239b1""",
    RegexOption.IGNORE_CASE,
)

/** Only a display hint: an advertised name never identifies or authorizes hardware. */
internal fun isStandardBand8NameHint(name: String): Boolean = standardBand8Name.matches(name.trim())
