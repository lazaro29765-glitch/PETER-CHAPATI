package com.example.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MenuRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.domain.ProductServingUnit
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.staggeredEntrance
import com.example.ui.home.MenuItem
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CategoryChipBg
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import kotlinx.coroutines.launch

private sealed class ProductCatalogSlot {
  data class Existing(val item: MenuItem) : ProductCatalogSlot()
  data object AddNew : ProductCatalogSlot()
}

@Composable
fun AdminProductSettingsSection(
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()
  var isEditorOpen by remember { mutableStateOf(false) }
  var editingItem by remember { mutableStateOf<MenuItem?>(null) }
  var pendingRemovalItem by remember { mutableStateOf<MenuItem?>(null) }
  var isRemovingFromCard by remember { mutableStateOf(false) }
  var sectionError by remember { mutableStateOf<AppError?>(null) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = modifier
      .fillMaxWidth()
      .staggeredEntrance(index = 1, triggerKey = "admin_products")
      .testTag("admin_product_settings_card")
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.RestaurantMenu,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(22.dp)
          )
          Text(
            text = "Menu Products",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = SecondaryContainer
        ) {
          Text(
            text = "${menuItems.size} items",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSubdued,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
      }

      sectionError?.let { err ->
        AppInlineErrorBanner(
          title = err.title,
          message = err.message,
          onDismiss = { sectionError = null },
          testTag = "admin_product_section_error"
        )
      }

      // 2-column grid of current products + empty '+' frame slot at the end
      val slots = remember(menuItems) {
        menuItems.map { ProductCatalogSlot.Existing(it) } + ProductCatalogSlot.AddNew
      }
      val rows = remember(slots) { slots.chunked(2) }
      val canRemoveProducts = menuItems.size > 1

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        rows.forEachIndexed { rowIdx, rowSlots ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 2 + rowIdx, triggerKey = "product_row_$rowIdx"),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            rowSlots.forEach { slot ->
              when (slot) {
                is ProductCatalogSlot.Existing -> {
                  androidx.compose.runtime.key(slot.item.id) {
                    AdminProductThumbnailCard(
                      item = slot.item,
                      canRemove = canRemoveProducts,
                      onClick = {
                        sectionError = null
                        editingItem = slot.item
                        isEditorOpen = true
                      },
                      onRemoveClick = {
                        sectionError = null
                        pendingRemovalItem = slot.item
                      },
                      modifier = Modifier.weight(1f)
                    )
                  }
                }
                ProductCatalogSlot.AddNew -> {
                  AdminAddProductEmptyFrame(
                    onClick = {
                      sectionError = null
                      editingItem = null
                      isEditorOpen = true
                    },
                    modifier = Modifier.weight(1f)
                  )
                }
              }
            }
            if (rowSlots.size == 1) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }

  pendingRemovalItem?.let { itemToRemove ->
    AlertDialog(
      onDismissRequest = { if (!isRemovingFromCard) pendingRemovalItem = null },
      shape = RoundedCornerShape(20.dp),
      containerColor = SurfacePure,
      title = {
        Text(
          text = "Remove ${itemToRemove.name}?",
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
      },
      text = {
        Text(
          text = "This removes ${itemToRemove.name} from the customer menu immediately.",
          fontSize = 13.5.sp,
          color = TextSubdued
        )
      },
      confirmButton = {
        Button(
          enabled = !isRemovingFromCard,
          onClick = {
            isRemovingFromCard = true
            coroutineScope.launch {
              val result = MenuRepository.removeAdminMenuProduct(context, itemToRemove.id)
              isRemovingFromCard = false
              if (result.isSuccess) {
                pendingRemovalItem = null
              } else {
                pendingRemovalItem = null
                sectionError = AppErrorMapper.fromThrowable(
                  result.exceptionOrNull(),
                  ErrorContext.MENU
                )
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("admin_confirm_remove_product_button")
        ) {
          Text("Remove", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          enabled = !isRemovingFromCard,
          onClick = { pendingRemovalItem = null }
        ) {
          Text("Cancel", color = TextSubdued)
        }
      }
    )
  }

  if (isEditorOpen) {
    AdminProductEditorDialog(
      existingItem = editingItem,
      canRemove = menuItems.size > 1,
      onDismiss = { isEditorOpen = false },
      onSaved = { isEditorOpen = false }
    )
  }
}

@Composable
private fun AdminProductThumbnailCard(
  item: MenuItem,
  canRemove: Boolean,
  onClick: () -> Unit,
  onRemoveClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = SurfacePure,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.65f)),
    modifier = modifier.testTag("admin_product_card_${item.id}")
  ) {
    Column(modifier = Modifier.padding(8.dp)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(4f / 3f)
          .clip(RoundedCornerShape(10.dp))
          .background(CategoryChipBg)
      ) {
        MenuFoodImage(
          imageRes = item.imageRes,
          imageUrl = item.imageUrl,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )

        Surface(
          shape = CircleShape,
          color = SurfacePure.copy(alpha = 0.92f),
          shadowElevation = 2.dp,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp)
            .size(26.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.Edit,
              contentDescription = "Edit ${item.name}",
              tint = BrandBlue,
              modifier = Modifier.size(14.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = item.name,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = FormatUtils.formatTzs(item.priceTzs),
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = BrandBlue,
          maxLines = 1
        )
        if (canRemove) {
          Surface(
            onClick = onRemoveClick,
            shape = CircleShape,
            color = SecondaryContainer,
            modifier = Modifier
              .size(28.dp)
              .testTag("admin_card_remove_button_${item.id}")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Remove ${item.name}",
                tint = BrandBlue,
                modifier = Modifier.size(15.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminAddProductEmptyFrame(
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val dashColor = BrandBlue.copy(alpha = 0.55f)
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = BrandBlue.copy(alpha = 0.04f),
    modifier = modifier
      .heightIn(min = 148.dp)
      .drawBehind {
        drawRoundRect(
          color = dashColor,
          cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
          style = Stroke(
            width = 1.6.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
          )
        )
      }
      .testTag("admin_add_product_frame")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Surface(
        shape = CircleShape,
        color = BrandBlue.copy(alpha = 0.14f),
        modifier = Modifier.size(48.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Add new product",
            tint = BrandBlue,
            modifier = Modifier.size(28.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = "Add Product",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = BrandBlue,
        textAlign = TextAlign.Center
      )
      Text(
        text = "Photo & Price",
        fontSize = 11.sp,
        color = TextSubdued,
        textAlign = TextAlign.Center
      )
    }
  }
}

@Composable
private fun AdminProductEditorDialog(
  existingItem: MenuItem?,
  canRemove: Boolean,
  onDismiss: () -> Unit,
  onSaved: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var name by remember(existingItem?.id) { mutableStateOf(existingItem?.name ?: "") }
  var priceInput by remember(existingItem?.id) { mutableStateOf(existingItem?.priceTzs?.toString() ?: "") }
  var subtitle by remember(existingItem?.id) { mutableStateOf(existingItem?.subtitle ?: "") }
  var servingUnit by remember(existingItem?.id) {
    mutableStateOf(existingItem?.servingUnit?.trim()?.lowercase().orEmpty())
  }
  var pickedImageUri by remember(existingItem?.id) { mutableStateOf<Uri?>(null) }
  var isSaving by remember { mutableStateOf(false) }
  var editorError by remember { mutableStateOf<AppError?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      pickedImageUri = uri
      editorError = null
    }
  }

  Dialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurfacePure,
      shadowElevation = 8.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 460.dp)
        .testTag("admin_product_editor_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (existingItem == null) "Add Menu Product" else "Edit Product",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          IconButton(
            onClick = { if (!isSaving) onDismiss() },
            modifier = Modifier.size(40.dp)
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSubdued)
          }
        }

        // Photo Upload Frame (Empty '+' frame when no image selected, or live preview)
        val dashColor = BrandBlue.copy(alpha = 0.55f)
        val previewImageUrl = pickedImageUri?.toString() ?: existingItem?.imageUrl
        val hasVisualPreview = pickedImageUri != null || existingItem != null

        Surface(
          onClick = {
            if (!isSaving) {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            }
          },
          shape = RoundedCornerShape(16.dp),
          color = if (hasVisualPreview) SurfacePure else SecondaryContainer.copy(alpha = 0.5f),
          modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .drawBehind {
              if (!hasVisualPreview) {
                drawRoundRect(
                  color = dashColor,
                  cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                  style = Stroke(
                    width = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                  )
                )
              }
            }
            .testTag("admin_product_image_picker_frame")
        ) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
          ) {
            if (hasVisualPreview) {
              MenuFoodImage(
                imageRes = existingItem?.imageRes ?: com.example.R.drawable.food_chapati,
                imageUrl = previewImageUrl,
                contentDescription = name.ifBlank { "Selected product photo" },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(16.dp))
              )
              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = SurfacePure.copy(alpha = 0.92f),
                shadowElevation = 2.dp,
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(10.dp)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                  Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(16.dp))
                  Text("Change Photo", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
                }
              }
            } else {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = BrandBlue.copy(alpha = 0.14f),
                  modifier = Modifier.size(48.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.Add,
                      contentDescription = "Add product image",
                      tint = BrandBlue,
                      modifier = Modifier.size(26.dp)
                    )
                  }
                }
                Text(
                  text = "Tap + to Add Product Photo",
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = BrandBlue
                )
                Text(
                  text = "Select from gallery",
                  fontSize = 11.sp,
                  color = TextSubdued
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            editorError = null
          },
          label = { Text("Product Name") },
          placeholder = { Text("e.g. Zanzibar Mix / Mandazi") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_product_name_input")
        )

        OutlinedTextField(
          value = priceInput,
          onValueChange = { input ->
            if (input.all { it.isDigit() }) {
              priceInput = input
              editorError = null
            }
          },
          label = { Text("Price (TZS)") },
          placeholder = { Text("e.g. 1500") },
          prefix = { Text("TZS ", fontWeight = FontWeight.Bold, color = BrandBlue) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_product_price_input")
        )

        OutlinedTextField(
          value = subtitle,
          onValueChange = { subtitle = it },
          label = { Text("Short Description (Optional)") },
          placeholder = { Text("Freshly prepared warm snack") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_product_subtitle_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Serving Unit",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            val unitChoices = listOf("" to "Auto") +
              ProductServingUnit.SELECTABLE_UNITS.map { it.id to it.displayName }
            unitChoices.forEach { (unitId, label) ->
              val isSelected = servingUnit == unitId
              Surface(
                onClick = { if (!isSaving) servingUnit = unitId },
                shape = RoundedCornerShape(9999.dp),
                color = if (isSelected) BrandBlue else SecondaryContainer,
                border = if (isSelected) null else BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
                modifier = Modifier
                  .heightIn(min = 38.dp)
                  .testTag("admin_product_unit_${unitId.ifBlank { "auto" }}")
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                  Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) Color.White else TextOnSurface
                  )
                }
              }
            }
          }
        }

        editorError?.let { err ->
          AppInlineErrorBanner(
            title = err.title,
            message = err.message,
            testTag = "admin_product_editor_error"
          )
        }

        Button(
          enabled = !isSaving,
          onClick = {
            val cleanName = name.trim()
            val parsedPrice = priceInput.trim().toIntOrNull() ?: 0
            if (cleanName.isBlank()) {
              editorError = AppError(
                title = "Name Required",
                message = "Please enter the product name before saving.",
                category = ErrorCategory.VALIDATION,
                canRetry = false
              )
              return@Button
            }
            if (parsedPrice <= 0) {
              editorError = AppError(
                title = "Valid Price Required",
                message = "Please enter a valid product price in TZS.",
                category = ErrorCategory.VALIDATION,
                canRetry = false
              )
              return@Button
            }

            isSaving = true
            editorError = null
            coroutineScope.launch {
              val result = MenuRepository.saveAdminMenuProduct(
                context = context,
                existingId = existingItem?.id,
                name = cleanName,
                subtitle = subtitle,
                priceTzs = parsedPrice,
                pickedImageUri = pickedImageUri,
                existingImageUrl = existingItem?.imageUrl,
                servingUnit = servingUnit
              )
              isSaving = false
              if (result.isSuccess) {
                onSaved()
              } else {
                editorError = AppErrorMapper.fromThrowable(
                  result.exceptionOrNull(),
                  ErrorContext.MENU
                )
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(vertical = 12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("admin_save_product_button")
        ) {
          if (isSaving) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier
                .size(18.dp)
                .semantics { contentDescription = "Saving product" }
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            text = if (existingItem == null) "Add to Customer Menu" else "Save Changes",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }

        if (existingItem != null && canRemove) {
          OutlinedButton(
            enabled = !isSaving,
            onClick = {
              isSaving = true
              editorError = null
              coroutineScope.launch {
                val result = MenuRepository.removeAdminMenuProduct(context, existingItem.id)
                isSaving = false
                if (result.isSuccess) {
                  onSaved()
                } else {
                  editorError = AppErrorMapper.fromThrowable(
                    result.exceptionOrNull(),
                    ErrorContext.MENU
                  )
                }
              }
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandBlue),
            border = BorderStroke(1.dp, BorderMuted),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("admin_remove_product_button")
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Remove Product", fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
        }

        TextButton(
          enabled = !isSaving,
          onClick = onDismiss,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("Cancel", color = TextSubdued, fontWeight = FontWeight.Medium)
        }
      }
    }
  }
}
