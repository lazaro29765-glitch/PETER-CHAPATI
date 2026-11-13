package com.example.data

import android.content.Context
import com.example.R
import com.example.data.firebase.FirestoreMenuRepository
import com.example.ui.home.CategoryItem
import com.example.ui.home.MenuItem

/**
 * Repository for PETER CHAPATI menu items and options.
 * Synchronizes menu items from Cloud Firestore (menu_items collection).
 */
object MenuRepository {

  val DEFAULT_APPROVED_MENU: List<MenuItem> = listOf(
    MenuItem(
      id = "chapati",
      name = "Chapati",
      subtitle = "Fresh handmade flaky chapati",
      priceTzs = 600,
      imageRes = R.drawable.food_chapati
    ),
    MenuItem(
      id = "beans",
      name = "Beans",
      subtitle = "Slow-cooked spiced yellow beans",
      priceTzs = 500,
      imageRes = R.drawable.food_beans
    ),
    MenuItem(
      id = "milk",
      name = "Hot Milk",
      subtitle = "Steaming hot fresh whole milk",
      priceTzs = 1000,
      imageRes = R.drawable.cat_milk
    ),
    MenuItem(
      id = "juice",
      name = "Fresh Juice",
      subtitle = "100% pure cold-pressed fruit juice",
      priceTzs = 1000,
      imageRes = R.drawable.cat_juice
    ),
    MenuItem(
      id = "maini",
      name = "Maini Roast",
      subtitle = "Pan-roasted tender spiced liver",
      priceTzs = 1500,
      imageRes = R.drawable.cat_maini
    )
  )

  @Volatile
  private var cachedMenuItems: List<MenuItem> = DEFAULT_APPROVED_MENU

  fun getCategories(): List<CategoryItem> = listOf(
    CategoryItem("chapati", "Chapati", R.drawable.cat_chapati, isBold = true),
    CategoryItem("beans", "Beans", R.drawable.cat_beans),
    CategoryItem("juice", "Juice", R.drawable.cat_juice),
    CategoryItem("milk", "Milk", R.drawable.cat_milk),
    CategoryItem("maini", "Livers", R.drawable.cat_maini)
  )

  fun getSignatureKitchenMenu(): List<MenuItem> {
    return if (cachedMenuItems.isEmpty()) DEFAULT_APPROVED_MENU else cachedMenuItems
  }

  suspend fun refreshMenuFromFirestore(context: Context): Result<List<MenuItem>> {
    val result = FirestoreMenuRepository(context).getMenuItems()
    if (result.isSuccess) {
      val remoteItems = result.getOrNull().orEmpty()
      if (remoteItems.isNotEmpty()) {
        cachedMenuItems = remoteItems
      }
      return Result.success(if (remoteItems.isNotEmpty()) remoteItems else cachedMenuItems)
    }
    return Result.failure(
      result.exceptionOrNull() ?: IllegalStateException("Unable to load menu from Cloud Firestore.")
    )
  }

  fun setCachedMenuItems(items: List<MenuItem>) {
    cachedMenuItems = items
  }

  fun getImageResForCode(code: String): Int {
    return when (code.lowercase()) {
      "chapati" -> R.drawable.food_chapati
      "beans" -> R.drawable.food_beans
      "milk" -> R.drawable.cat_milk
      "juice" -> R.drawable.cat_juice
      "maini" -> R.drawable.cat_maini
      else -> R.drawable.food_chapati
    }
  }
}
