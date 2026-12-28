package com.leavelover.app.domain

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

fun plantDocReplyFor(
    input: String,
    context: PlantCareContext?,
    hasPhoto: Boolean = false,
): PlantDocReply {
    val normalized = input.trim().lowercase()
    val name = context?.nickname ?: "deine Pflanze"
    val healthRelevant = hasPhoto || isHealthRelevant(input)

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
            "Allgemeiner Tipp: Die meisten Zimmerpflanzen vertragen es besser, kurz anzutrocknen, als dauerhaft im Wasser zu stehen. Wähle oben eine Pflanze aus, damit ich konkret auf sie eingehen kann."
        }
    }
    return PlantDocReply(
        kind = MessageKind.TEXT,
        text = text,
        healthRelevant = false,
        priority = HiddenPriority.NORMAL,
    )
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
