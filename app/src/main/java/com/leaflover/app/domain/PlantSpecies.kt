package com.leaflover.app.domain

data class PlantSpecies(
    val scientificName: String,
    val germanName: String? = null,
    val family: String? = null,
    val gbifKey: Long? = null,
)

/**
 * Common German houseplant names, checked against the GBIF backbone. GBIF knows
 * only some of them ("Bogenhanf" is missing), and these also work offline.
 */
val COMMON_HOUSEPLANTS = listOf(
    PlantSpecies("Monstera deliciosa", "Fensterblatt", "Araceae"),
    PlantSpecies("Dracaena trifasciata", "Bogenhanf", "Asparagaceae"),
    PlantSpecies("Epipremnum aureum", "Efeutute", "Araceae"),
    PlantSpecies("Spathiphyllum wallisii", "Einblatt", "Araceae"),
    PlantSpecies("Chlorophytum comosum", "Grünlilie", "Asparagaceae"),
    PlantSpecies("Crassula ovata", "Geldbaum", "Crassulaceae"),
    PlantSpecies("Zamioculcas zamiifolia", "Glücksfeder", "Araceae"),
    PlantSpecies("Pilea peperomioides", "Ufopflanze", "Urticaceae"),
    PlantSpecies("Ficus elastica", "Gummibaum", "Moraceae"),
    PlantSpecies("Ficus benjamina", "Birkenfeige", "Moraceae"),
    PlantSpecies("Ficus lyrata", "Geigenfeige", "Moraceae"),
    PlantSpecies("Aspidistra elatior", "Schusterpalme", "Asparagaceae"),
    PlantSpecies("Kroenleinia grusonii", "Goldkugelkaktus", "Cactaceae"),
    PlantSpecies("Schlumbergera truncata", "Weihnachtskaktus", "Cactaceae"),
    PlantSpecies("Opuntia ficus-indica", "Feigenkaktus", "Cactaceae"),
    PlantSpecies("Astrophytum myriostigma", "Bischofsmütze-Kaktus", "Cactaceae"),
    PlantSpecies("Cephalocereus senilis", "Greisenhaupt-Kaktus", "Cactaceae"),
    PlantSpecies("Cereus repandus", "Säulenkaktus", "Cactaceae"),
    PlantSpecies("Rhipsalis baccifera", "Korallenkaktus", "Cactaceae"),
    PlantSpecies("Mammillaria elongata", "Warzenkaktus", "Cactaceae"),
    PlantSpecies("Aloe vera", "Echte Aloe", "Asphodelaceae"),
    PlantSpecies("Haworthiopsis attenuata", "Zebra-Haworthie", "Asphodelaceae"),
    PlantSpecies("Echeveria elegans", "Echeverie", "Crassulaceae"),
    PlantSpecies("Curio rowleyanus", "Erbsenpflanze", "Asteraceae"),
    PlantSpecies("Ceropegia woodii", "Leuchterblume", "Apocynaceae"),
    PlantSpecies("Anthurium andraeanum", "Flamingoblume", "Araceae"),
    PlantSpecies("Phalaenopsis amabilis", "Schmetterlingsorchidee", "Orchidaceae"),
    PlantSpecies("Dracaena fragrans", "Duftender Drachenbaum", "Asparagaceae"),
    PlantSpecies("Yucca gigantea", "Yucca-Palme", "Asparagaceae"),
    PlantSpecies("Strelitzia reginae", "Strelitzie", "Strelitziaceae"),
    PlantSpecies("Dypsis lutescens", "Goldfruchtpalme", "Arecaceae"),
    PlantSpecies("Chamaedorea elegans", "Bergpalme", "Arecaceae"),
    PlantSpecies("Howea forsteriana", "Kentiapalme", "Arecaceae"),
    PlantSpecies("Fatsia japonica", "Zimmeraralie", "Araliaceae"),
    PlantSpecies("Hedera helix", "Efeu", "Araliaceae"),
    PlantSpecies("Dieffenbachia seguine", "Dieffenbachie", "Araceae"),
    PlantSpecies("Goeppertia orbifolia", "Korbmarante", "Marantaceae"),
    PlantSpecies("Maranta leuconeura", "Pfeilwurz", "Marantaceae"),
    PlantSpecies("Alocasia macrorrhizos", "Elefantenohr", "Araceae"),
    PlantSpecies("Syngonium podophyllum", "Purpurtute", "Araceae"),
    PlantSpecies("Codiaeum variegatum", "Wunderstrauch", "Euphorbiaceae"),
    PlantSpecies("Euphorbia pulcherrima", "Weihnachtsstern", "Euphorbiaceae"),
    PlantSpecies("Euphorbia milii", "Christusdorn", "Euphorbiaceae"),
    PlantSpecies("Euphorbia trigona", "Dreikantige Wolfsmilch", "Euphorbiaceae"),
    PlantSpecies("Streptocarpus ionanthus", "Usambaraveilchen", "Gesneriaceae"),
    PlantSpecies("Kalanchoe blossfeldiana", "Flammendes Käthchen", "Crassulaceae"),
    PlantSpecies("Hoya carnosa", "Wachsblume", "Apocynaceae"),
    PlantSpecies("Beaucarnea recurvata", "Elefantenfuß", "Asparagaceae"),
    PlantSpecies("Pachira aquatica", "Glückskastanie", "Malvaceae"),
    PlantSpecies("Nephrolepis exaltata", "Schwertfarn", "Nephrolepidaceae"),
    PlantSpecies("Platycerium bifurcatum", "Geweihfarn", "Polypodiaceae"),
    PlantSpecies("Asplenium nidus", "Nestfarn", "Aspleniaceae"),
    PlantSpecies("Adiantum raddianum", "Frauenhaarfarn", "Pteridaceae"),
    PlantSpecies("Coleus scutellarioides", "Buntnessel", "Lamiaceae"),
    PlantSpecies("Tradescantia zebrina", "Zebra-Ampelkraut", "Commelinaceae"),
    PlantSpecies("Cyperus alternifolius", "Zyperngras", "Cyperaceae"),
    PlantSpecies("Persea americana", "Avocado", "Lauraceae"),
    PlantSpecies("Peperomia obtusifolia", "Zwergpfeffer", "Piperaceae"),
)

const val MIN_SPECIES_QUERY_LENGTH = 3

fun commonHouseplantMatches(query: String): List<PlantSpecies> {
    val needle = query.trim()
    if (needle.length < MIN_SPECIES_QUERY_LENGTH) return emptyList()
    return COMMON_HOUSEPLANTS.filter {
        it.scientificName.contains(needle, ignoreCase = true) ||
            it.germanName.orEmpty().contains(needle, ignoreCase = true)
    }
}

/** Puts [first] before [second], one entry per scientific name. */
fun mergeSpecies(first: List<PlantSpecies>, second: List<PlantSpecies>): List<PlantSpecies> =
    (first + second).distinctBy { it.scientificName.lowercase() }.take(12)

/** Only the genera we have a photo of; everything else gets the neutral picture. */
fun plantImageFor(scientificName: String): String = when (normalizeGenus(scientificName)) {
    "monstera" -> "plant_brian"
    "calathea", "goeppertia" -> "plant_luna"
    "epipremnum" -> "plant_freddy"
    else -> "plant_generic"
}

/** "Fensterblatt (Monstera deliciosa)", or only the botanical name. */
fun speciesLabel(scientificName: String, germanName: String? = null): String {
    if (scientificName.isBlank()) return "Art noch offen"
    val german = germanName ?: COMMON_HOUSEPLANTS.firstOrNull {
        it.scientificName.equals(scientificName, ignoreCase = true)
    }?.germanName
    return if (german.isNullOrBlank()) scientificName else "$german ($scientificName)"
}
