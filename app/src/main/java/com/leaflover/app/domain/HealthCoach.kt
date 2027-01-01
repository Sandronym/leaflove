package com.leaflover.app.domain

import java.time.LocalDateTime
import java.time.Month
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SeasonalReminderMatch(
    val seasonKey: String,
    val seasonLabel: String,
    val note: String,
    val dueAtEpochMs: Long,
    val formattedDue: String,
)

private val SEASON_RULES = listOf(
    Triple(listOf("frühling", "fruhling", "fruehling", "frühjahr", "fruehjahr"), "spring" to "im Frühling", Month.MARCH),
    Triple(listOf("sommer"), "summer" to "im Sommer", Month.JUNE),
    Triple(listOf("herbst"), "autumn" to "im Herbst", Month.SEPTEMBER),
    Triple(listOf("winter"), "winter" to "im Winter", Month.DECEMBER),
)
private val REMINDER_TRIGGER_REGEX = Regex(
    "(erinner|kalender|termin|merk\\s+dir|bescheid|notier|einplan)",
    RegexOption.IGNORE_CASE,
)
private val EXPLICIT_TIME_REGEX = Regex(
    "(\\b\\d{1,2}:\\d{2}\\b|\\bum\\s+\\d{1,2}\\s*uhr\\b|\\bheute\\b|\\bmorgen\\b|\\bübermorgen\\b|\\buebermorgen\\b)",
    RegexOption.IGNORE_CASE,
)

/**
 * Parses seasonal reminder requests like "Erinnere mich im Frühling an die Ableger"
 * into the next season start (1st of March/June/September/December) at 12:00 local time.
 */
fun parseSeasonalReminder(
    input: String,
    nowMs: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): SeasonalReminderMatch? {
    val raw = input.trim()
    if (raw.isEmpty() || !REMINDER_TRIGGER_REGEX.containsMatchIn(raw)) return null
    if (EXPLICIT_TIME_REGEX.containsMatchIn(raw)) return null

    val lowered = raw.lowercase(Locale.GERMAN)
    val match = SEASON_RULES.firstOrNull { (keywords, _, _) ->
        keywords.any { lowered.contains(it) }
    } ?: return null

    val (seasonInfo, month) = match.second to match.third
    val nowLocal = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), zone)
    var dueLocal = LocalDateTime.of(nowLocal.year, month, 1, 12, 0).atZone(zone)
    if (!dueLocal.isAfter(nowLocal)) {
        dueLocal = LocalDateTime.of(nowLocal.year + 1, month, 1, 12, 0).atZone(zone)
    }

    val note = inferCareActionFromText(raw)
    val formatted = dueLocal.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.GERMAN))
    return SeasonalReminderMatch(
        seasonKey = seasonInfo.first,
        seasonLabel = seasonInfo.second,
        note = note,
        dueAtEpochMs = dueLocal.toInstant().toEpochMilli(),
        formattedDue = formatted,
    )
}

/** The deterministic, local PlantDoc logic used for the first app version. */
data class PlantCareContext(
    val nickname: String,
    val scientificName: String,
    val waterAmountMl: Int,
    val waterIntervalDays: Int,
    val light: String,
    val substrate: String,
    val fertilizeDays: Int,
)

data class PlantDocReply(
    val sender: String = MessageSender.PLANTDOC,
    val kind: String,
    val text: String,
    val healthRelevant: Boolean,
    val priority: Int,
    val diagnosisTitle: String? = null,
    val diagnosisBody: String? = null,
    val treatmentTip: String? = null,
    val productKey: String? = null,
)

private val PEST_KEYWORDS = listOf(
    "thrip", "schädling", "schaedling", "milbe", "laus", "tierchen", "insekt", "mücke", "muecke", "wurm",
)
private val BROWN_KEYWORDS = listOf("braun", "fleck", "trocken", "spitze", "dürr", "duerr", "vertrocknet")
private val YELLOW_KEYWORDS = listOf("gelb", "gelblich", "blass", "verfärb", "verfaerb")
private val WILT_KEYWORDS = listOf("roll", "wellig", "eingerollt", "welk", "häng", "haeng")
private val FUNGUS_KEYWORDS = listOf("schimmel", "pilz", "faul", "fäul", "faeul", "matsch")

private fun String.containsAny(words: List<String>): Boolean = words.any { contains(it) }

private val PLANT_GREETING_WORDS = listOf(
    "hallo", "hi ", "hey", "servus", "moin", "guten tag", "guten morgen", "was geht", "wie geht",
)
private val PLANT_IDENTITY_WORDS = listOf(
    "nicht der doc", "nicht plantdoc", "nicht plant doc", "plantdoc", "plant doc", "wer bist du", "wer bist denn du",
)
private val PLANT_THIRST_WORDS = listOf("durst", "wasser", "gieß", "giess", "trinken", "trocken")
private val PLANT_LIGHT_WORDS = listOf("licht", "standort", "sonne", "hell", "dunkel")
private val PLANT_FERTILIZER_WORDS = listOf("düng", "dueng", "nährstoff", "naehrstoff")
private val PLANT_THANKS_WORDS = listOf("danke", "top", "super", "cool", "nice", "perfekt")

/**
 * First-person reply of the selected plant in normal Chat mode. Plants can now diagnose
 * and recommend products themselves (with the same health-card contract and AI disclaimer),
 * so the plant chat fully compensates when the separate PlantDoc tab is hidden.
 */
fun plantChatReplyFor(
    input: String,
    context: PlantCareContext?,
    seasonalReminder: SeasonalReminderMatch? = null,
): PlantDocReply {
    val normalized = input.trim().lowercase()
    val name = context?.nickname ?: "deine Pflanze"
    val species = context?.scientificName?.takeIf { it.isNotBlank() } ?: "Zimmerpflanze"
    val healthRelevant = isHealthRelevant(input)

    val directText: String? = when {
        normalized.isEmpty() ->
            "Hallo! 🌿 Ich bin $name, deine $species. Was möchtest du wissen?"
        seasonalReminder != null ->
            if (seasonalReminder.note.equals("Ableger", ignoreCase = true)) {
                "Oh ja! Ich erinnere dich ${seasonalReminder.seasonLabel} (${seasonalReminder.formattedDue} Uhr) an unsere Ableger. 🌱"
            } else {
                "Alles klar! Ich erinnere dich ${seasonalReminder.seasonLabel} (${seasonalReminder.formattedDue} Uhr) an: ${seasonalReminder.note}. 🌿"
            }
        normalized.containsAny(PLANT_IDENTITY_WORDS) ->
            "Sorry! 😅 Ich bin $name, deine $species – nicht PlantDoc. Ich rede hier als Pflanze mit dir, kann dir aber genauso bei Gesundheitsfragen und Pflegetipps helfen."
        normalized.containsAny(PLANT_GREETING_WORDS) ->
            "Hey! 🌿 Schön, dass du vorbeischaust – ich bin $name, deine $species. Mir geht's gut, danke der Nachfrage!"
        normalized.containsAny(PLANT_THIRST_WORDS) && context != null ->
            if (context.waterIntervalDays > 0) {
                "Meine Erde fühlt sich gerade " +
                    (if (normalized.contains("durst")) "ein bisschen trocken an. 💧" else "okay an.") +
                    " Laut Plan bekomme ich alle ${context.waterIntervalDays} Tage ${context.waterAmountMl} ml – lieber etwas zu wenig als zu viel."
            } else {
                "Ich trinke am liebsten lauwarmes Wasser, wenn meine oberste Erdschicht abgetrocknet ist."
            }
        normalized.containsAny(PLANT_LIGHT_WORDS) && context != null ->
            "Ich stehe am liebsten bei: ${context.light}. Ein fester Platz ohne Zugluft tut mir richtig gut."
        normalized.containsAny(PLANT_FERTILIZER_WORDS) && context != null ->
            "Dünger brauche ich in der Wachstumsphase etwa alle ${context.fertilizeDays} Tage – im Winter deutlich weniger."
        normalized.containsAny(PLANT_THANKS_WORDS) ->
            "Sehr gerne! 🌱 Ich melde mich, wenn ich Durst habe."
        else -> null
    }
    if (directText != null) {
        return PlantDocReply(
            sender = MessageSender.PLANT,
            kind = MessageKind.TEXT,
            text = directText,
            healthRelevant = healthRelevant,
            priority = hiddenPriorityFor(input, healthRelevant),
        )
    }

    if (healthRelevant) {
        return plantDocReplyFor(input, context).copy(sender = MessageSender.PLANT)
    }

    val text = when {
        normalized.containsAny(listOf("wie oft", "pflege", "tipp")) && context != null ->
            "Für mich gilt: alle ${context.waterIntervalDays} Tage ${context.waterAmountMl} ml, Standort ${context.light.lowercase()} und Substrat ${context.substrate}. 🌿"
        else ->
            "Ich bin $name, deine $species. 🌿 Frag mich gern, wie es mir geht, ob ich Durst habe oder was ich für Licht mag – oder erzähl mir einfach was."
    }
    return PlantDocReply(
        sender = MessageSender.PLANT,
        kind = MessageKind.TEXT,
        text = text,
        healthRelevant = healthRelevant,
        priority = hiddenPriorityFor(input, healthRelevant),
    )
}

/** Wraps a Gemini reply for normal plant chat (first-person plant voice). */
fun apiPlantChatReplyFor(
    input: String,
    replyText: String,
    hasPhoto: Boolean = false,
): PlantDocReply {
    val healthRelevant = hasPhoto || isHealthRelevant(input)
    var text = replyText.trim()
    if (healthRelevant && !text.contains("ohne gewähr", ignoreCase = true)) {
        text = "$text\n\n$AI_DISCLAIMER"
    }
    return PlantDocReply(
        sender = MessageSender.PLANT,
        kind = MessageKind.TEXT,
        text = text,
        healthRelevant = healthRelevant,
        priority = hiddenPriorityFor(input, healthRelevant),
    )
}

/** Product recommendation derived from the symptom text, shared by local and API replies. */
fun suggestedProductKeyFor(input: String): String? {
    val normalized = input.trim().lowercase()
    if (normalized.isEmpty()) return null
    return when {
        normalized.containsAny(PEST_KEYWORDS) || normalized.containsAny(BROWN_KEYWORDS) -> "nematoden"
        normalized.containsAny(FUNGUS_KEYWORDS) || normalized.containsAny(WILT_KEYWORDS) -> "aroid_mix"
        normalized.containsAny(YELLOW_KEYWORDS) -> "duenger"
        else -> null
    }
}

private val PRODUCT_REQUEST_WORDS = listOf(
    "produkt", "produkte", "kaufen", "kauf ", "bestellen", "empfehl", "empfiehl",
    "empfehlung", "shop", "market", "mittel", "präparat", "praeparat", "besorgen",
    "anschaffen", "wo bekomm", "wo krieg", "wo gibt",
)

/** True only when the user concretely asks for a product/purchase recommendation. */
fun userAskedForProduct(input: String): Boolean {
    val normalized = input.trim().lowercase(Locale.GERMAN)
    if (normalized.isEmpty()) return false
    if (PRODUCT_REQUEST_WORDS.any { normalized.contains(it) }) return true
    val asksWhich = listOf("welche", "welchen", "welches").any { normalized.contains(it) }
    val productNouns = listOf(
        "dünger", "duenger", "substrat", "erde", "nematoden", "gelbtafel",
        "raubmilbe", "spray", "topf", "pflanzenspray",
    )
    return asksWhich && productNouns.any { normalized.contains(it) }
}

/** Wraps a free-form Gemini/API answer in the same health-card contract as local PlantDoc. */
fun apiPlantDocReplyFor(
    input: String,
    replyText: String,
    hasPhoto: Boolean = false,
): PlantDocReply {
    val healthRelevant = hasPhoto || isHealthRelevant(input)
    val text = replyText.trim()
    if (!healthRelevant) {
        return PlantDocReply(
            kind = MessageKind.TEXT,
            text = text,
            healthRelevant = false,
            priority = HiddenPriority.NORMAL,
        )
    }
    return PlantDocReply(
        kind = MessageKind.HEALTH_CARD,
        text = text,
        healthRelevant = true,
        priority = hiddenPriorityFor(input, healthRelevant = true),
        diagnosisTitle = "PlantDoc AI Einschätzung",
        diagnosisBody = text,
        treatmentTip = null,
        productKey = suggestedProductKeyFor(input) ?: "duenger",
    )
}

/** Converts a structured Gemini PlantDoc/plant-chat response into a message or health card. */
fun geminiPlantDocReplyFor(
    input: String,
    replyText: String,
    diagnosisTitle: String?,
    diagnosisBody: String?,
    treatmentTip: String?,
    productCategory: String?,
    hasPhoto: Boolean = false,
    sender: String = MessageSender.PLANTDOC,
    allowHealthCard: Boolean = true,
): PlantDocReply {
    val defaultTitle = if (sender == MessageSender.PLANT) {
        "Pflanzen-Einschätzung"
    } else {
        "PlantDoc AI Einschätzung"
    }
    if (!allowHealthCard) {
        return PlantDocReply(
            sender = sender,
            kind = MessageKind.TEXT,
            text = replyText.trim(),
            healthRelevant = false,
            priority = HiddenPriority.NORMAL,
        )
    }
    if (!diagnosisTitle.isNullOrBlank() && !diagnosisBody.isNullOrBlank()) {
        val summary = buildString {
            append(diagnosisTitle)
            append(" – ")
            append(diagnosisBody)
            if (!treatmentTip.isNullOrBlank()) append(" Tipp: $treatmentTip")
        }
        return PlantDocReply(
            sender = sender,
            kind = MessageKind.HEALTH_CARD,
            text = replyText.trim().ifBlank { summary },
            healthRelevant = true,
            priority = hiddenPriorityFor(input, healthRelevant = true),
            diagnosisTitle = diagnosisTitle,
            diagnosisBody = diagnosisBody,
            treatmentTip = treatmentTip?.ifBlank { null },
            // Never fabricate a product CTA: attach products only when explicitly requested.
            productKey = productCategory?.takeIf { it.isNotBlank() },
        )
    }
    val healthRelevant = hasPhoto || isHealthRelevant(input)
    val text = replyText.trim()
    if (!healthRelevant) {
        return PlantDocReply(
            sender = sender,
            kind = MessageKind.TEXT,
            text = text,
            healthRelevant = false,
            priority = HiddenPriority.NORMAL,
        )
    }
    return PlantDocReply(
        sender = sender,
        kind = MessageKind.HEALTH_CARD,
        text = text,
        healthRelevant = true,
        priority = hiddenPriorityFor(input, healthRelevant = true),
        diagnosisTitle = defaultTitle,
        diagnosisBody = text,
        treatmentTip = null,
        productKey = productCategory?.takeIf { it.isNotBlank() },
    )
}

fun plantDocReplyFor(
    input: String,
    context: PlantCareContext?,
    hasPhoto: Boolean = false,
): PlantDocReply {
    val normalized = input.trim().lowercase()
    val name = context?.nickname ?: "deine Pflanze"
    val healthRelevant = hasPhoto || isHealthRelevant(input)

    if (healthRelevant && !hasPhoto && !normalized.containsAny(
            PEST_KEYWORDS + BROWN_KEYWORDS + YELLOW_KEYWORDS + WILT_KEYWORDS + FUNGUS_KEYWORDS,
        )
    ) {
        return PlantDocReply(
            kind = MessageKind.TEXT,
            text = "Bevor ich sofort eine Diagnose stelle: Beobachte $name erst einmal in Ruhe – prüfe die Erde (zu nass oder zu trocken?), den Standort (Licht und Zugluft), den Gießrhythmus und die Blattunterseiten auf kleine Tierchen. Beschreibe mir gern konkrete Veränderungen (Farbe, Stellen, seit wann), dann sage ich dir gezielt, ob eine Behandlung wirklich nötig ist.",
            healthRelevant = true,
            priority = hiddenPriorityFor(input, healthRelevant = true),
        )
    }

    if (healthRelevant) {
        return when {
            normalized.containsAny(PEST_KEYWORDS) -> healthCard(
                title = "Verdacht: Schädlingsbefall",
                body = "Kleine Tierchen, klebrige Blätter oder feine Gespinste deuten auf Thripse, Trauermücken oder Spinnmilben hin. Isoliere $name und kontrolliere Blattunterseiten sowie die Erdoberfläche.",
                tip = "Blätter abduschen, Gelbtafeln aufstellen und bei Trauermücken Nematoden gießen.",
                productKey = "nematoden",
            )
            normalized.containsAny(FUNGUS_KEYWORDS) -> healthCard(
                title = "Verdacht: Pilz oder Fäulnis",
                body = "Weiche, matschige Stellen oder Schimmel auf der Erde deuten auf zu viel Feuchtigkeit und schlechte Belüftung hin.",
                tip = "Befallene Teile entfernen, $name luftiger stellen und erst wieder gießen, wenn die Erde abgetrocknet ist.",
                productKey = "aroid_mix",
            )
            normalized.containsAny(BROWN_KEYWORDS) -> healthCard(
                title = "Verdacht: Trockene Luft / Thripse",
                body = "Die braunen Blattspitzen und Flecken deuten auf zu geringe Luftfeuchtigkeit oder beginnenden Thripse-Befall hin.",
                tip = "Blätter feucht abwischen, Luftfeuchtigkeit erhöhen und Schädlinge kontrollieren.",
                productKey = "nematoden",
            )
            normalized.containsAny(YELLOW_KEYWORDS) -> {
                val fertilize = context?.fertilizeDays ?: 14
                healthCard(
                    title = "Verdacht: Staunässe oder Nährstoffmangel",
                    body = "Gelbe Blätter entstehen häufig durch zu viel Wasser im Topf oder einen Mangel an Nährstoffen. Prüfe, ob die Erde zu nass steht und wann zuletzt gedüngt wurde.",
                    tip = "Erde antrocknen lassen, Staunässe vermeiden und in der Wachstumsphase alle $fertilize Tage düngen.",
                    productKey = "duenger",
                )
            }
            normalized.containsAny(WILT_KEYWORDS) -> healthCard(
                title = "Verdacht: Wasserstress / Luftfeuchtigkeit",
                body = "Eingerollte oder welke Blätter sind oft eine Reaktion auf zu trockene Luft oder unregelmäßiges Gießen.",
                tip = "Luftfeuchtigkeit erhöhen, gleichmäßig gießen und Staunässe vermeiden.",
                productKey = "aroid_mix",
            )
            else -> healthCard(
                title = "Verdacht: Pflegestress",
                body = "Die Beschreibung oder das Foto zeigt kein eindeutiges Schädlingsmuster. Prüfe Standort, Licht und Gießrhythmus von $name.",
                tip = "Beobachte neue Blätter in den nächsten Tagen und passe die Pflege an den Standort an.",
                productKey = "duenger",
            )
        }
    }

    val text = when {
        normalized.containsAny(listOf("hallo", "hi ", "hey", "servus")) ->
            "Hallo! Ich bin PlantDoc. Beschreibe ein Symptom oder schicke ein Foto – ich ordne es für $name ein. Meine Einschätzung ist eine KI-Hilfe ohne Gewähr."
        normalized.containsAny(listOf("wie oft", "gieß", "giess", "wasser", "ml")) && context != null ->
            "Für $name gilt: alle ${context.waterIntervalDays} Tage ${context.waterAmountMl} ml. Prüfe vor dem Gießen, ob die oberste Erdschicht abgetrocknet ist – lieber etwas zu wenig als zu viel."
        normalized.containsAny(listOf("licht", "standort", "sonne")) && context != null ->
            "$name mag: ${context.light}. Ein fester Platz ohne Zugluft und mit gleichmäßigem Licht bekommt ihr am besten."
        normalized.containsAny(listOf("düng", "dueng", "nährstoff", "naehrstoff")) && context != null ->
            "Dünge $name in der Wachstumsphase etwa alle ${context.fertilizeDays} Tage. Im Winter kannst du die Düngergaben deutlich reduzieren."
        normalized.containsAny(listOf("danke", "top", "super")) ->
            "Sehr gerne! Ich passe auf $name auf. 🌿"
        else -> if (context != null) {
            "Notiert! Für $name: ${context.waterAmountMl} ml alle ${context.waterIntervalDays} Tage, Standort ${context.light.lowercase()}, Substrat ${context.substrate}. Beschreibe gern ein konkretes Symptom, wenn du eine Gesundheits-Einschätzung möchtest."
        } else {
            "Allgemeiner Tipp: Die meisten Zimmerpflanzen vertragen es besser, kurz anzutrocknen, als dauerhaft im Wasser zu stehen. Nenne mir gerne den Namen deiner Pflanze oder beschreibe ein Symptom."
        }
    }
    return PlantDocReply(
        kind = MessageKind.TEXT,
        text = text,
        healthRelevant = false,
        priority = HiddenPriority.NORMAL,
    )
}

private val SPECIES_QUERY_WORDS = listOf("gattung", "art", "botanisch", "welche pflanze", "was ist", "was für eine")
private val CREATE_PLANT_INTENT_WORDS = listOf("neu an", "neu anlegen", "anlegen", "hinzufügen", "hinzufuegen", "erstelle")

private fun genusOf(scientificName: String): String? =
    scientificName.trim().substringBefore(" ").takeIf { it.isNotBlank() && scientificName.contains(" ") }

/**
 * Deterministic safeguard for ambiguous follow-up questions like "welche Pflanzengattung meine ich".
 * Resolves the most recently mentioned saved plant from chat history or asks a clear clarification
 * using only exact names stored in the fleet — never invents botanical names.
 */
fun resolveGenusReferenceReply(
    input: String,
    plants: List<com.leaflover.app.data.PlantEntity>,
    recentContext: List<String> = emptyList(),
): PlantDocReply? {
    val normalized = input.trim().lowercase(Locale.GERMAN)
    if (normalized.isEmpty() || plants.isEmpty()) return null
    val asksGenus = normalized.contains("gattung") ||
        (normalized.contains("art") && listOf("welche", "welchen", "welches").any { normalized.contains(it) })
    if (!asksGenus) return null
    val trimmedQuestion = normalized.trim(' ', '?', '.', '!')
    val shortAmbiguousQuestion = trimmedQuestion in setOf(
        "welche pflanzengattung", "welche gattung", "welche art",
        "welche pflanzengattung nochmal", "welche gattung nochmal",
    )
    val refersAmbiguously = shortAmbiguousQuestion || listOf(
        "meine ich", "meinst du", "im bestand", "bei mir", "meine pflanze", "meiner pflanze",
    ).any { normalized.contains(it) }
    if (!refersAmbiguously) return null

    // If the user named a plant directly, the normal fleet lookup handles it.
    val namesDirectPlant = plants.any { plant ->
        val nick = plant.nickname.trim().lowercase(Locale.GERMAN)
        nick.length >= 2 && Regex("\\b${Regex.escape(nick)}\\b").containsMatchIn(normalized)
    }
    if (namesDirectPlant) return null

    val referenced = recentContext.asReversed().firstNotNullOfOrNull { message ->
        val lowerMessage = message.lowercase(Locale.GERMAN)
        plants.mapNotNull { plant ->
            val nick = plant.nickname.trim().lowercase(Locale.GERMAN)
            if (nick.length < 2) return@mapNotNull null
            val index = lowerMessage.lastIndexOf(nick)
            if (index >= 0) index to plant else null
        }.maxByOrNull { it.first }?.second
    }

    val text = if (referenced != null) {
        val scientific = referenced.scientificName.trim()
        val genus = genusOf(scientific)
        val label = speciesLabel(scientific, referenced.germanName)
        when {
            scientific.isBlank() ->
                "Du meinst wahrscheinlich ${referenced.nickname}. Im Bestand ist für ${referenced.nickname} noch kein botanischer Name hinterlegt – trag ihn gern im Pflanzenprofil nach, dann kann ich die Gattung nennen. 🌿"
            genus == null ->
                "Du meinst wahrscheinlich ${referenced.nickname}: Im Bestand ist ${referenced.nickname} als $label eingetragen. Eine Gattung ist daraus nicht eindeutig ableitbar – bitte prüfe den botanischen Namen im Profil. 🌿"
            else ->
                "Du meinst wahrscheinlich ${referenced.nickname}: Im Bestand ist ${referenced.nickname} als $label eingetragen – die Gattung ist $genus. 🌿"
        }
    } else {
        val entries = plants.mapNotNull { plant ->
            val scientific = plant.scientificName.trim()
            val genus = genusOf(scientific) ?: return@mapNotNull null
            "${plant.nickname}: $scientific (Gattung: $genus)"
        }.take(8)
        if (entries.isEmpty()) {
            "Ich bin nicht sicher, welche Pflanze du meinst. Im Bestand sind noch keine botanischen Gattungen hinterlegt – nenn mir gern den Namen deiner Pflanze. 🌿"
        } else {
            "Ich bin nicht sicher, welche Pflanze du meinst. Im Bestand stehen: ${entries.joinToString("; ")}. Sag mir gern den Namen der Pflanze, dann nenne ich dir die Gattung. 🌿"
        }
    }
    return PlantDocReply(
        kind = MessageKind.TEXT,
        text = text,
        healthRelevant = false,
        priority = HiddenPriority.NORMAL,
    )
}

/**
 * Fleet-aware offline fallback for PlantDoc when Gemini is temporarily unavailable (e.g. HTTP 503 or offline).
 * Answers species/genus/care lookups directly from the user's saved plants and gives clear guidance
 * for plant-creation intents instead of a generic watering tip.
 */
fun localFleetDocFallback(
    input: String,
    plants: List<com.leaflover.app.data.PlantEntity>,
): PlantDocReply? {
    val normalized = input.trim().lowercase(Locale.GERMAN)
    if (normalized.isEmpty()) return null

    resolveGenusReferenceReply(input, plants)?.let { return it }

    // 1. Direct lookup if the message mentions a known plant from the user's family.
    val matchedPlant = plants.firstOrNull { plant ->
        val nick = plant.nickname.trim().lowercase(Locale.GERMAN)
        nick.length >= 2 && Regex("\\b${Regex.escape(nick)}\\b").containsMatchIn(normalized)
    }
    if (matchedPlant != null && (normalized.containsAny(SPECIES_QUERY_WORDS) || !isHealthRelevant(input))) {
        val label = speciesLabel(matchedPlant.scientificName, matchedPlant.germanName)
        val genus = matchedPlant.scientificName.trim().substringBefore(" ").takeIf { it.isNotBlank() }
        val text = if (normalized.containsAny(SPECIES_QUERY_WORDS)) {
            buildString {
                append("${matchedPlant.nickname} ist bei dir als $label eingetragen")
                if (genus != null && matchedPlant.scientificName.contains(" ")) {
                    append(" (Gattung: $genus)")
                }
                append(" – Standort: ${matchedPlant.room}, Gießen: ${matchedPlant.waterAmountMl} ml alle ${matchedPlant.waterIntervalDays} Tage. 🌿")
            }
        } else {
            "${matchedPlant.nickname} ($label) steht im Raum ${matchedPlant.room}: ${matchedPlant.waterAmountMl} ml alle ${matchedPlant.waterIntervalDays} Tage, Licht: ${matchedPlant.light}, Substrat: ${matchedPlant.substrate}. 🌿"
        }
        return PlantDocReply(
            kind = MessageKind.TEXT,
            text = text,
            healthRelevant = false,
            priority = HiddenPriority.NORMAL,
        )
    }

    // 2. Graceful offline notice when the user asked the Doc to create a new plant while Gemini is down.
    if (normalized.containsAny(CREATE_PLANT_INTENT_WORDS) &&
        (normalized.contains("pflanze") || normalized.contains("ableger") || normalized.contains("als "))
    ) {
        return PlantDocReply(
            kind = MessageKind.TEXT,
            text = "Google Gemini war gerade kurz nicht erreichbar, deshalb konnte ich die neue Pflanze nicht automatisch anlegen. Versuch es gleich nochmal – oder tippe in der Family auf „+“, dort erkenne ich Art & Bedürfnisse auch direkt per Foto. 🌱",
            healthRelevant = false,
            priority = HiddenPriority.NORMAL,
        )
    }

    return null
}

private fun healthCard(
    title: String,
    body: String,
    tip: String,
    productKey: String?,
): PlantDocReply = PlantDocReply(
    kind = MessageKind.HEALTH_CARD,
    text = "$title – $body Tipp: $tip",
    healthRelevant = true,
    priority = HiddenPriority.HEALTH,
    diagnosisTitle = title,
    diagnosisBody = body,
    treatmentTip = tip,
    productKey = productKey,
)
