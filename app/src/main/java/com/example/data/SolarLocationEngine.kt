package com.example.data

import androidx.compose.ui.graphics.Color
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class LocationZoneSpec(
    val label: String,
    val zoneId: String,
    val keywords: List<String>
)

data class SolarLightState(
    val locationLabel: String,
    val isRandomLocation: Boolean,
    val zoneId: String,
    val localTimeFormatted: String,
    val hourDecimal: Float,
    val isNight: Boolean,
    val phaseLabel: String,
    val elevation: Float,          // 0f..1f brightness intensity
    val sunColor: Color,
    val secondaryLightColor: Color,
    val plasticBaseColor: Color
)

object SolarLocationEngine {

    private val KNOWN_LOCATIONS = listOf(
        LocationZoneSpec("Italy", "Europe/Rome", listOf("italy", "italia", "rome", "roma", "milan", "milano", "naples", "napoli", "florence", "firenze", "venice", "venezia", "turin", "torino", "bologna", "palermo")),
        LocationZoneSpec("France", "Europe/Paris", listOf("france", "paris", "lyon", "marseille", "nice", "bordeaux")),
        LocationZoneSpec("United Kingdom", "Europe/London", listOf("uk", "united kingdom", "england", "london", "manchester", "edinburgh", "scotland", "britain")),
        LocationZoneSpec("Spain", "Europe/Madrid", listOf("spain", "españa", "madrid", "barcelona", "valencia", "seville")),
        LocationZoneSpec("Germany", "Europe/Berlin", listOf("germany", "deutschland", "berlin", "munich", "hamburg", "frankfurt")),
        LocationZoneSpec("Portugal", "Europe/Lisbon", listOf("portugal", "lisbon", "lisboa", "porto")),
        LocationZoneSpec("Iceland", "Atlantic/Reykjavik", listOf("iceland", "reykjavik")),
        LocationZoneSpec("Norway", "Europe/Oslo", listOf("norway", "oslo", "bergen")),
        LocationZoneSpec("Sweden", "Europe/Stockholm", listOf("sweden", "stockholm")),
        LocationZoneSpec("Switzerland", "Europe/Zurich", listOf("switzerland", "zurich", "geneva")),
        LocationZoneSpec("Netherlands", "Europe/Amsterdam", listOf("netherlands", "holland", "amsterdam", "rotterdam")),
        LocationZoneSpec("Greece", "Europe/Athens", listOf("greece", "athens", "santorini")),
        LocationZoneSpec("Egypt", "Africa/Cairo", listOf("egypt", "cairo", "alexandria")),
        LocationZoneSpec("Morocco", "Africa/Casablanca", listOf("morocco", "marrakech", "casablanca")),
        LocationZoneSpec("Japan", "Asia/Tokyo", listOf("japan", "tokyo", "kyoto", "osaka", "sapporo")),
        LocationZoneSpec("South Korea", "Asia/Seoul", listOf("korea", "south korea", "seoul", "busan")),
        LocationZoneSpec("India", "Asia/Kolkata", listOf("india", "mumbai", "delhi", "bangalore", "kolkata")),
        LocationZoneSpec("China", "Asia/Shanghai", listOf("china", "beijing", "shanghai", "hong kong")),
        LocationZoneSpec("Singapore", "Asia/Singapore", listOf("singapore")),
        LocationZoneSpec("Australia", "Australia/Sydney", listOf("australia", "sydney", "melbourne", "brisbane", "perth")),
        LocationZoneSpec("New Zealand", "Pacific/Auckland", listOf("new zealand", "auckland", "wellington")),
        LocationZoneSpec("New York, USA", "America/New_York", listOf("new york", "nyc", "boston", "miami", "washington", "atlanta", "est", "usa", "us")),
        LocationZoneSpec("Chicago, USA", "America/Chicago", listOf("chicago", "austin", "dallas", "houston", "cst")),
        LocationZoneSpec("California, USA", "America/Los_Angeles", listOf("california", "los angeles", "san francisco", "seattle", "pst", "la", "sf")),
        LocationZoneSpec("Canada", "America/Toronto", listOf("canada", "toronto", "montreal", "ottawa")),
        LocationZoneSpec("Vancouver, Canada", "America/Vancouver", listOf("vancouver")),
        LocationZoneSpec("Brazil", "America/Sao_Paulo", listOf("brazil", "brasil", "sao paulo", "rio", "rio de janeiro")),
        LocationZoneSpec("Argentina", "America/Argentina/Buenos_Aires", listOf("argentina", "buenos aires")),
        LocationZoneSpec("Mexico", "America/Mexico_City", listOf("mexico", "mexico city"))
    )

    private val RANDOM_POOL = listOf(
        KNOWN_LOCATIONS[0],  // Italy
        KNOWN_LOCATIONS[14], // Japan
        KNOWN_LOCATIONS[6],  // Iceland
        KNOWN_LOCATIONS[5],  // Portugal
        KNOWN_LOCATIONS[27], // Argentina
        KNOWN_LOCATIONS[19], // Australia
        KNOWN_LOCATIONS[12], // Egypt
        KNOWN_LOCATIONS[21]  // New York
    )

    // Session-stable random pick when the user hasn't stated a location
    val sessionRandomLocation: LocationZoneSpec by lazy {
        RANDOM_POOL.random()
    }

    private val PLACE_PATTERNS = listOf(
        Regex("(?:i\\s+live\\s+in|living\\s+in|i'?m\\s+from|from|based\\s+in|here\\s+in)\\s+([A-Za-z][A-Za-z\\s,]{1,28})", RegexOption.IGNORE_CASE)
    )

    fun detectLocationFromEntries(entries: List<DiaryEntry>): String {
        for (entry in entries.take(25)) {
            val text = "${entry.title}\n${entry.content}"
            for (pattern in PLACE_PATTERNS) {
                val match = pattern.find(text) ?: continue
                val candidate = match.groupValues.getOrNull(1)?.trim() ?: continue
                val resolved = matchKnownLocation(candidate)
                if (resolved != null) return resolved.label
            }
        }
        return ""
    }

    fun matchKnownLocation(rawInput: String): LocationZoneSpec? {
        val cleaned = rawInput.trim()
        if (cleaned.isBlank()) return null

        val lower = cleaned.lowercase()
        // Direct match against known cities/countries (longest keyword first to avoid "la" matching inside "italy")
        val sortedBySpecificity = KNOWN_LOCATIONS
            .flatMap { spec -> spec.keywords.map { kw -> kw to spec } }
            .sortedByDescending { it.first.length }

        for ((kw, spec) in sortedBySpecificity) {
            val regex = Regex("\\b${Regex.escape(kw)}\\b")
            if (regex.containsMatchIn(lower)) {
                return spec
            }
        }

        // Check if the user passed an explicit IANA ZoneId like "Europe/Rome"
        return try {
            val zone = ZoneId.of(cleaned)
            LocationZoneSpec(label = cleaned.substringAfterLast('/').replace('_', ' '), zoneId = zone.id, keywords = emptyList())
        } catch (_: Exception) {
            null
        }
    }

    fun resolveLocation(rawLocation: String): Pair<LocationZoneSpec, Boolean> {
        val matched = matchKnownLocation(rawLocation)
        return if (matched != null) {
            matched to false
        } else {
            sessionRandomLocation to true
        }
    }

    fun computeSolarState(
        rawLocation: String,
        hourOverride: Float? = null
    ): SolarLightState {
        val (spec, isRandom) = resolveLocation(rawLocation)
        val zone = try {
            ZoneId.of(spec.zoneId)
        } catch (_: Exception) {
            ZoneId.systemDefault()
        }
        val now = ZonedDateTime.now(zone)
        val hourDecimal = hourOverride ?: (now.hour + now.minute / 60f)
        val formattedTime = if (hourOverride != null) {
            val h = hourOverride.toInt().coerceIn(0, 23)
            val m = ((hourOverride - h) * 60f).toInt().coerceIn(0, 59)
            String.format("%02d:%02d", h, m)
        } else {
            String.format("%02d:%02d", now.hour, now.minute)
        }

        return stateForHour(
            locationLabel = spec.label,
            isRandomLocation = isRandom,
            zoneId = spec.zoneId,
            localTimeFormatted = formattedTime,
            hourDecimal = hourDecimal
        )
    }

    internal fun stateForHour(
        locationLabel: String,
        isRandomLocation: Boolean,
        zoneId: String,
        localTimeFormatted: String,
        hourDecimal: Float
    ): SolarLightState {
        val h = ((hourDecimal % 24f) + 24f) % 24f
        val isNight = h < 5.75f || h >= 19.75f

        return when {
            isNight -> {
                // Nighttime -> Moonlight (darker, cool silver-cobalt reflective glow)
                val moonPhase = if (h >= 19.75f) (h - 19.75f) / 10f else (h + 4.25f) / 10f
                val moonAlt = (0.30f + 0.35f * sin(moonPhase.coerceIn(0f, 1f) * PI).toFloat()).coerceIn(0.25f, 0.65f)
                SolarLightState(
                    locationLabel = locationLabel,
                    isRandomLocation = isRandomLocation,
                    zoneId = zoneId,
                    localTimeFormatted = localTimeFormatted,
                    hourDecimal = h,
                    isNight = true,
                    phaseLabel = "Moonlight",
                    elevation = moonAlt,
                    sunColor = Color(0xFF9AB8EA),
                    secondaryLightColor = Color(0xFF5D7BB8),
                    plasticBaseColor = Color(0xFF101522)
                )
            }
            h < 7.75f -> {
                // Sunrise / Dawn
                val t = ((h - 5.75f) / 2f).coerceIn(0f, 1f)
                SolarLightState(
                    locationLabel = locationLabel,
                    isRandomLocation = isRandomLocation,
                    zoneId = zoneId,
                    localTimeFormatted = localTimeFormatted,
                    hourDecimal = h,
                    isNight = false,
                    phaseLabel = "Sunrise",
                    elevation = 0.45f + 0.30f * t,
                    sunColor = lerpColor(Color(0xFFFF8F6B), Color(0xFFFFD39B), t),
                    secondaryLightColor = Color(0xFFF48FB1),
                    plasticBaseColor = Color(0xFFDDE0E6)
                )
            }
            h < 11.5f -> {
                // Crisp Morning Sun
                val t = ((h - 7.75f) / 3.75f).coerceIn(0f, 1f)
                SolarLightState(
                    locationLabel = locationLabel,
                    isRandomLocation = isRandomLocation,
                    zoneId = zoneId,
                    localTimeFormatted = localTimeFormatted,
                    hourDecimal = h,
                    isNight = false,
                    phaseLabel = "Morning Sun",
                    elevation = 0.75f + 0.20f * t,
                    sunColor = lerpColor(Color(0xFFFFE5B4), Color(0xFFFFF8E8), t),
                    secondaryLightColor = Color(0xFFBAE6FD),
                    plasticBaseColor = Color(0xFFE1E5EC)
                )
            }
            h < 16.0f -> {
                // Solar Noon
                SolarLightState(
                    locationLabel = locationLabel,
                    isRandomLocation = isRandomLocation,
                    zoneId = zoneId,
                    localTimeFormatted = localTimeFormatted,
                    hourDecimal = h,
                    isNight = false,
                    phaseLabel = "Daylight Sun",
                    elevation = 0.96f,
                    sunColor = Color(0xFFFFFDF4),
                    secondaryLightColor = Color(0xFF93C5FD),
                    plasticBaseColor = Color(0xFFE3E7EE)
                )
            }
            else -> {
                // Golden Hour -> Sunset (16.0..19.75)
                val t = ((h - 16.0f) / 3.75f).coerceIn(0f, 1f)
                SolarLightState(
                    locationLabel = locationLabel,
                    isRandomLocation = isRandomLocation,
                    zoneId = zoneId,
                    localTimeFormatted = localTimeFormatted,
                    hourDecimal = h,
                    isNight = false,
                    phaseLabel = if (t > 0.6f) "Dusk Light" else "Golden Hour",
                    elevation = 0.85f - 0.35f * t,
                    sunColor = lerpColor(Color(0xFFFFC078), Color(0xFFFF7A59), t),
                    secondaryLightColor = Color(0xFFE879A9),
                    plasticBaseColor = lerpColor(Color(0xFFDCDFE6), Color(0xFFCDD1DC), t)
                )
            }
        }
    }

    private fun lerpColor(a: Color, b: Color, t: Float): Color {
        val f = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * f,
            green = a.green + (b.green - a.green) * f,
            blue = a.blue + (b.blue - a.blue) * f,
            alpha = 1f
        )
    }

    fun angleDegToUnitVector(angleDeg: Float): Pair<Float, Float> {
        val rad = angleDeg * (PI / 180.0)
        return cos(rad).toFloat() to sin(rad).toFloat()
    }
}
