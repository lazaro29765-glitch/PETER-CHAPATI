package com.example.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LocalCartFlyController
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils

/**
 * Ranks available products by live letter-by-letter relevance:
 * 1) Product name starts with typed prefix
 * 2) Any word in product name starts with typed prefix
 * 3) Product name contains typed query
 * 4) Subtitle contains typed query
 */
fun rankAssistedSearchMatches(
  query: String,
  items: List<MenuItem>
): List<MenuItem> {
  val trimmed = query.trim()
  if (trimmed.isEmpty()) return emptyList()
  val q = trimmed.lowercase()

  return items
    .asSequence()
    .filter { it.isAvailable }
    .mapNotNull { item ->
      val nameLower = item.name.lowercase()
      val subLower = item.subtitle.lowercase()
      val words = nameLower.split(' ', '-', '_')
      val rank = when {
        nameLower.startsWith(q) -> 0
        words.any { it.startsWith(q) } -> 1
        nameLower.contains(q) -> 2
        subLower.startsWith(q) -> 3
        subLower.contains(q) -> 4
        else -> -1
      }
      if (rank >= 0) rank to item else null
    }
    .sortedWith(compareBy<Pair<Int, MenuItem>> { it.first }.thenBy { it.second.displayOrder }.thenBy { it.second.name })
    .map { it.second }
    .toList()
}

/**
 * Frosted-glass search overlay placed over the blurred Home screen.
 * Keeps only the typing bar crisp when idle and streams live assisted product matches
 * below as soon as the customer begins typing any letter.
 */
@Composable
fun GlassSearchOverlay(
  menuItems: List<MenuItem>,
  onDismiss: () -> Unit,
  onSelectItem: (String) -> Unit,
  onAddToCart: (MenuItem) -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onDismiss)

  val cartFlyController = LocalCartFlyController.current
  val overlayView = LocalView.current
  val focusRequester = remember { FocusRequester() }
  var searchQuery by remember { mutableStateOf("") }

  LaunchedEffect(Unit) {
    focusRequester.requestFocus()
  }

  val assistedMatches = remember(searchQuery, menuItems) {
    rankAssistedSearchMatches(searchQuery, menuItems)
  }

  val glassScrim = remember {
    Brush.verticalGradient(
      colors = listOf(
        Color(0xFFF8FAFC).copy(alpha = 0.56f),
        Color(0xFFF3F4F6).copy(alpha = 0.48f),
        Color(0xFFF8FAFC).copy(alpha = 0.60f)
      )
    )
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(glassScrim)
      .statusBarsPadding()
      .imePadding()
      .testTag("search_glass_overlay")
  ) {
    // Backdrop scrim dismisses on outside tap without merging foreground search bar semantics
    Box(
      modifier = Modifier
        .matchParentSize()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
    )

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Crisp, unblurred frosted typing bar
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 12.dp,
        border = BorderStroke(1.2.dp, Color.White),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 56.dp)
          .staggeredEntrance(index = 0, triggerKey = "search_glass_bar")
          .testTag("search_glass_bar")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("search_close_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Close search",
              tint = TextOnSurface
            )
          }

          Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
              .weight(1f)
              .padding(horizontal = 4.dp)
          ) {
            if (searchQuery.isEmpty()) {
              Text(
                text = "Search chapati, beans, juice...",
                fontSize = 15.sp,
                color = TextSubdued,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            BasicTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              singleLine = true,
              textStyle = TextStyle(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextOnSurface
              ),
              cursorBrush = SolidColor(BrandBlue),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .testTag("search_food_input")
            )
          }

          if (searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { searchQuery = "" },
              modifier = Modifier
                .size(48.dp)
                .testTag("search_clear_button")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Clear search",
                tint = TextSubdued,
                modifier = Modifier.size(20.dp)
              )
            }
          } else {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(44.dp)
            ) {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }

      // Assisted live suggestions: appears only as soon as the user starts typing letters
      if (searchQuery.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = SurfacePure.copy(alpha = 0.96f),
          shadowElevation = 10.dp,
          border = BorderStroke(1.dp, Color.White),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .testTag("search_assisted_list")
        ) {
          if (assistedMatches.isEmpty()) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp)
                .testTag("search_empty_results")
            ) {
              Text(
                text = "No matching products for \"${searchQuery.trim()}\"",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface
              )
              Text(
                text = "Try typing chapati, beans, maini, milk, or juice.",
                fontSize = 12.sp,
                color = TextSubdued
              )
            }
          } else {
            val searchListState = rememberLazyListState()
            ScrollRevealContainer(listState = searchListState) { viewportModifier ->
            LazyColumn(
              state = searchListState,
              contentPadding = PaddingValues(vertical = 8.dp),
              modifier = Modifier
                .fillMaxWidth()
                .then(viewportModifier)
            ) {
              itemsIndexed(
                items = assistedMatches,
                key = { _, item -> item.id }
              ) { idx, item ->
                var thumbCoords by remember(item.id) { mutableStateOf<LayoutCoordinates?>(null) }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(
                      index = idx.coerceAtMost(5),
                      triggerKey = item.id
                    )
                    .clickable { onSelectItem(item.id) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("search_item_${item.id}")
                ) {
                  MenuFoodImage(
                    imageRes = item.imageRes,
                    imageUrl = item.imageUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .size(44.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .onGloballyPositioned { coords -> thumbCoords = coords }
                  )

                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = highlightMatchedText(item.name, searchQuery.trim()),
                      fontSize = 14.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = TextOnSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = FormatUtils.formatTzs(item.priceTzs),
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrandBlue,
                      maxLines = 1
                    )
                  }

                  Button(
                    onClick = {
                      val startRect = cartFlyController?.captureRectInOverlay(thumbCoords, overlayView)
                      cartFlyController?.launchFly(
                        imageRes = item.imageRes,
                        imageUrl = item.imageUrl,
                        contentDescription = item.name,
                        startRectInOverlay = startRect,
                        startCornerRadius = 10.dp
                      )
                      onAddToCart(item)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                      .height(34.dp)
                      .testTag("search_add_${item.id}")
                  ) {
                    Icon(
                      imageVector = Icons.Default.Add,
                      contentDescription = null,
                      modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Add", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                  }
                }

                if (idx < assistedMatches.lastIndex) {
                  HorizontalDivider(
                    color = BorderMuted.copy(alpha = 0.30f),
                    modifier = Modifier.padding(horizontal = 14.dp)
                  )
                }
              }
            }
            }
          }
        }
      }
    }
  }
}

private fun highlightMatchedText(fullText: String, query: String) = buildAnnotatedString {
  if (query.isBlank()) {
    append(fullText)
    return@buildAnnotatedString
  }
  val matchStart = fullText.indexOf(query, ignoreCase = true)
  if (matchStart < 0) {
    append(fullText)
    return@buildAnnotatedString
  }
  val matchEnd = (matchStart + query.length).coerceAtMost(fullText.length)
  append(fullText.substring(0, matchStart))
  withStyle(SpanStyle(color = BrandBlue, fontWeight = FontWeight.ExtraBold)) {
    append(fullText.substring(matchStart, matchEnd))
  }
  append(fullText.substring(matchEnd))
}
