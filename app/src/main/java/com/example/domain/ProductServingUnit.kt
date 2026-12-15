package com.example.domain

/**
 * Resolves customer-facing serving unit labels, quantity stepper hints, hero badges,
 * and serving option labels for both built-in and Admin-created menu products.
 */
enum class ProductServingUnit(
  val id: String,
  val displayName: String,
  val unitSuffix: String,
  val quantityHint: String,
  val isDrink: Boolean,
  val isBowl: Boolean,
  val servedLabel: String,
  val takeawayLabel: String,
  val defaultBadgeText: String
) {
  PIECE(
    id = "piece",
    displayName = "Piece",
    unitSuffix = "/ piece",
    quantityHint = "Choose pieces",
    isDrink = false,
    isBowl = false,
    servedLabel = "Dine-in",
    takeawayLabel = "Takeaway Wrap",
    defaultBadgeText = "Served Hot"
  ),
  BOWL(
    id = "bowl",
    displayName = "Bowl",
    unitSuffix = "/ bowl",
    quantityHint = "Choose no. of bowls",
    isDrink = false,
    isBowl = true,
    servedLabel = "Served",
    takeawayLabel = "Packaged",
    defaultBadgeText = "Served Hot"
  ),
  MUG(
    id = "mug",
    displayName = "Mug",
    unitSuffix = "/ mug",
    quantityHint = "Choose no. of mugs",
    isDrink = true,
    isBowl = false,
    servedLabel = "Dine-in / Hot",
    takeawayLabel = "Takeaway",
    defaultBadgeText = "Served Hot"
  ),
  GLASS(
    id = "glass",
    displayName = "Glass",
    unitSuffix = "/ glass",
    quantityHint = "Choose no. of glasses",
    isDrink = true,
    isBowl = false,
    servedLabel = "Drink Here",
    takeawayLabel = "Takeaway",
    defaultBadgeText = "Chilled & Fresh"
  ),
  BOTTLE(
    id = "bottle",
    displayName = "Bottle",
    unitSuffix = "/ bottle",
    quantityHint = "Choose no. of bottles",
    isDrink = true,
    isBowl = false,
    servedLabel = "Drink Here",
    takeawayLabel = "Takeaway",
    defaultBadgeText = "Chilled & Fresh"
  ),
  PLATE(
    id = "plate",
    displayName = "Plate",
    unitSuffix = "/ plate",
    quantityHint = "Choose no. of plates",
    isDrink = false,
    isBowl = false,
    servedLabel = "Dine-in",
    takeawayLabel = "Packaged",
    defaultBadgeText = "Served Hot"
  ),
  ITEM(
    id = "item",
    displayName = "Item",
    unitSuffix = "/ item",
    quantityHint = "Choose quantity",
    isDrink = false,
    isBowl = false,
    servedLabel = "Dine-in",
    takeawayLabel = "Takeaway",
    defaultBadgeText = "Served Hot"
  );

  companion object {
    val SELECTABLE_UNITS: List<ProductServingUnit> = listOf(
      PIECE,
      BOWL,
      GLASS,
      MUG,
      BOTTLE,
      PLATE
    )

    private val BOWL_KEYWORDS = setOf(
      "beans", "maharage", "maini", "liver", "stew", "soup", "supu",
      "mchuzi", "curry", "gravy", "porridge", "uji", "choroko", "ndengu", "kunde"
    )
    private val BOTTLE_DRINK_KEYWORDS = setOf(
      "soda", "cola", "coke", "fanta", "sprite", "pepsi", "water",
      "maji", "bottle", "malt", "energy"
    )
    private val MUG_DRINK_KEYWORDS = setOf(
      "milk", "maziwa", "tea", "chai", "coffee", "kahawa", "cocoa",
      "espresso", "latte", "cappuccino", "chocolate"
    )
    private val GLASS_DRINK_KEYWORDS = setOf(
      "juice", "drink", "beverage", "smoothie", "shake", "milkshake",
      "lemonade", "passion", "hibiscus", "tamarind", "ukwaju"
    )
    private val PIECE_KEYWORDS = setOf(
      "chapati", "mandazi", "maandazi", "sambusa", "samosa", "vitumbua",
      "bagia", "kebab", "katlesi", "skonz", "bun", "roll", "donut", "doughnut"
    )
    private val PLATE_KEYWORDS = setOf(
      "biryani", "pilau", "rice", "wali", "chips", "fries", "ugali", "platter", "plate"
    )

    fun fromExplicitOrNull(raw: String?): ProductServingUnit? {
      val clean = raw?.trim()?.lowercase().orEmpty()
      if (clean.isBlank() || clean == "auto") return null
      return when (clean) {
        "piece", "pieces" -> PIECE
        "bowl", "bowls" -> BOWL
        "mug", "mugs", "cup", "cups" -> MUG
        "glass", "glasses" -> GLASS
        "bottle", "bottles" -> BOTTLE
        "plate", "plates" -> PLATE
        "item", "items" -> ITEM
        else -> null
      }
    }

    fun resolve(
      productId: String,
      name: String = "",
      subtitle: String = "",
      explicitServingUnit: String? = null
    ): ProductServingUnit {
      fromExplicitOrNull(explicitServingUnit)?.let { return it }

      val cleanId = productId.trim().lowercase()
      when (cleanId) {
        "chapati" -> return PIECE
        "beans", "maini" -> return BOWL
        "milk" -> return MUG
        "juice" -> return GLASS
      }

      val combinedText = "$cleanId ${name.lowercase()} ${subtitle.lowercase()}"
      val tokens = combinedText
        .split(Regex("[^a-z0-9]+"))
        .filter { it.isNotBlank() }
        .toSet()

      return when {
        tokens.any { it in BOWL_KEYWORDS } -> BOWL
        tokens.any { it in BOTTLE_DRINK_KEYWORDS } -> BOTTLE
        tokens.any { it in MUG_DRINK_KEYWORDS } -> MUG
        tokens.any { it in GLASS_DRINK_KEYWORDS } -> GLASS
        tokens.any { it in PIECE_KEYWORDS } -> PIECE
        tokens.any { it in PLATE_KEYWORDS } -> PLATE
        else -> ITEM
      }
    }
  }
}
