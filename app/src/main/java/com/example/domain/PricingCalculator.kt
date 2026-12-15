package com.example.domain

import com.example.model.ActiveOrder
import com.example.model.CartItem

/**
 * Pure pricing calculation and order total consistency checks.
 */
object PricingCalculator {

  fun computeItemsSubtotal(items: List<CartItem>): Int {
    return items.sumOf { item ->
      val safeUnit = item.unitPrice.coerceAtLeast(0)
      val safeQty = item.quantity.coerceAtLeast(0)
      safeUnit * safeQty
    }
  }

  fun computeEffectiveDeliveryFee(
    isDelivery: Boolean,
    configuredBaseFee: Int,
    freeDeliveryThreshold: Int?,
    itemsSubtotal: Int
  ): Int {
    if (!isDelivery) return 0
    val safeFee = configuredBaseFee.coerceAtLeast(0)
    if (freeDeliveryThreshold != null && freeDeliveryThreshold > 0 && itemsSubtotal >= freeDeliveryThreshold) {
      return 0
    }
    return safeFee
  }

  fun computeTotal(itemsSubtotal: Int, deliveryFee: Int, serviceFee: Int): Int {
    return itemsSubtotal.coerceAtLeast(0) +
      deliveryFee.coerceAtLeast(0) +
      serviceFee.coerceAtLeast(0)
  }

  fun hasConsistentTotals(order: ActiveOrder): Boolean {
    if (order.itemsSubtotal < 0 || order.deliveryFee < 0 || order.serviceFee < 0 || order.totalSpent < 0) {
      return false
    }
    val expectedTotal = order.itemsSubtotal + order.deliveryFee + order.serviceFee
    return order.totalSpent == expectedTotal
  }
}
