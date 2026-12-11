package dev.`fun`.dot

/** Nothing and CMF audio with a dial or roller, and a picture of each colour (the default first). */
class Product(
    val key: String,
    val colours: List<Pair<String, Int>>,
    /** Pictures of the shut case, in the same order, where Nothing publishes them. */
    val closed: List<Int> = emptyList(),
    /** Pictures of the buds on their own, in the same order. */
    val alone: List<Int> = emptyList(),
)

object Products {
    private val budsPro2 = Product(
        "budspro2",
        listOf(
            "Black" to R.drawable.buds_black,
            "Light grey" to R.drawable.buds_grey,
            "Blue" to R.drawable.buds_blue,
            "Orange" to R.drawable.buds_orange,
        ),
        listOf(R.drawable.closed_black, R.drawable.closed_grey, R.drawable.closed_blue, R.drawable.closed_orange),
        listOf(R.drawable.out_black, R.drawable.out_grey, R.drawable.out_blue, R.drawable.out_orange),
    )

    // A longer name has to come before any name it contains.
    private val all = listOf(
        Product("headphone1pro", listOf("Black" to R.drawable.hp1pro_black, "White" to R.drawable.hp1pro_white)),
        Product("headphone1", listOf("Black" to R.drawable.hp1_black, "White" to R.drawable.hp1_white)),
        Product(
            "headphonea",
            listOf(
                "Black" to R.drawable.hpa_black,
                "White" to R.drawable.hpa_white,
                "Yellow" to R.drawable.hpa_yellow,
                "Pink" to R.drawable.hpa_pink,
            ),
        ),
        Product(
            "headphonepro",
            listOf(
                "Dark grey" to R.drawable.cmfhp_dark,
                "Light grey" to R.drawable.cmfhp_light,
                "Light green" to R.drawable.cmfhp_green,
            ),
        ),
        budsPro2,
    )

    /** Matches the Bluetooth name, ignoring spaces and brackets. */
    fun find(name: String): Product? {
        val plain = name.lowercase().filter { it.isLetterOrDigit() }
        return all.firstOrNull { it.key in plain }
    }

    fun byKey(key: String?) = all.firstOrNull { it.key == key } ?: budsPro2
}
