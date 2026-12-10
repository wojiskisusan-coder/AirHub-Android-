package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.example.crypto.E2eeCryptoManager
import com.example.data.GifItem
import com.example.realtime.RelayUploadClient
import com.example.ui.theme.LocalAirHubColors
import java.text.BreakIterator

@Composable
fun rememberAirHubGifImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
            }
            .build()
    }
}

fun emojiToApplePngUrl(emoji: String): String {
    val codes = ArrayList<String>()
    var i = 0
    while (i < emoji.length) {
        val cp = emoji.codePointAt(i)
        codes.add(cp.toString(16).lowercase())
        i += Character.charCount(cp)
    }
    if (codes.isEmpty()) return ""
    return "https://cdn.jsdelivr.net/npm/emoji-datasource-apple@15.1.2/img/apple/64/${codes.joinToString("-")}.png"
}

private fun splitGraphemeRuns(input: String): List<Pair<Boolean, String>> {
    if (input.isEmpty()) return emptyList()
    val out = ArrayList<Pair<Boolean, String>>()
    val it = BreakIterator.getCharacterInstance()
    it.setText(input)
    var start = it.first()
    var end = it.next()
    val textBuf = StringBuilder()
    while (end != BreakIterator.DONE) {
        val g = input.substring(start, end)
        val firstCp = g.codePointAt(0)
        val type = Character.getType(firstCp)
        val isEmoji = (firstCp in 0x1F000..0x1FAFF) ||
            (firstCp in 0x2600..0x27BF) ||
            (g.length > 1 && g.contains('\uFE0F')) ||
            (g.length > 1 && g.contains('\u20E3')) ||
            type == Character.OTHER_SYMBOL.toInt()
        if (isEmoji) {
            if (textBuf.isNotEmpty()) {
                out.add(false to textBuf.toString())
                textBuf.setLength(0)
            }
            out.add(true to g)
        } else {
            textBuf.append(g)
        }
        start = end
        end = it.next()
    }
    if (textBuf.isNotEmpty()) out.add(false to textBuf.toString())
    return out
}

@Composable
fun RichEmojiText(
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onGifClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val gifPayload = remember(text) { E2eeCryptoManager.parseGifMessage(text) }
    if (gifPayload != null) {
        val gifLoader = rememberAirHubGifImageLoader()
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .clickable(enabled = onGifClick != null) { onGifClick?.invoke(gifPayload.url) }
        ) {
            AsyncImage(
                model = gifPayload.url,
                imageLoader = gifLoader,
                contentDescription = gifPayload.title ?: "GIF",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            )
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            ) {
                Text(
                    text = "GIF",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        return
    }

    val runs = remember(text) { splitGraphemeRuns(text) }
    val emojiRuns = runs.filter { it.first }
    val hasNonWsText = runs.any { !it.first && it.second.isNotBlank() }

    if (!hasNonWsText && emojiRuns.size in 1..3) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.padding(vertical = 2.dp)
        ) {
            emojiRuns.forEach { (_, glyph) ->
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp)) {
                    Text(text = glyph, fontSize = 34.sp)
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(emojiToApplePngUrl(glyph))
                            .crossfade(false)
                            .build(),
                        contentDescription = glyph,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
        return
    }

    if (emojiRuns.isEmpty()) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }

    val inlineContent = HashMap<String, InlineTextContent>()
    val annotated = buildAnnotatedString {
        runs.forEachIndexed { idx, (isEmoji, value) ->
            if (!isEmoji) {
                append(value)
            } else {
                val id = "e_$idx"
                appendInlineContent(id, value)
                inlineContent[id] = InlineTextContent(
                    Placeholder(
                        width = 18.sp,
                        height = 18.sp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                    )
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = emojiToApplePngUrl(value),
                            contentDescription = value,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    Text(
        text = annotated,
        inlineContent = inlineContent,
        style = style,
        color = color,
        modifier = modifier
    )
}

private data class EmojiCategorySpec(
    val label: String,
    val icon: ImageVector,
    val emojis: List<String>
)

private val EMOJI_KEYWORDS: Map<String, String> = mapOf(
    "😀" to "grin happy smile face",
    "😃" to "happy smile joy",
    "😄" to "laugh happy grin",
    "😁" to "beam grin teeth",
    "😅" to "sweat laugh nervous",
    "😂" to "lol tears laugh funny",
    "🤣" to "rofl laugh funny",
    "😊" to "blush smile warm",
    "😇" to "angel halo innocent",
    "🥰" to "love hearts adore",
    "😍" to "heart eyes love crush",
    "🤩" to "star wow excited",
    "😘" to "kiss love heart",
    "😜" to "wink tongue playful",
    "🤪" to "crazy goofy silly",
    "🥳" to "party celebrate birthday",
    "😎" to "cool sunglasses shades",
    "🤓" to "nerd glasses smart",
    "🧐" to "monocle think inspect",
    "😭" to "cry sad sob",
    "😡" to "angry mad rage",
    "🤯" to "mindblown shock wow",
    "😱" to "scream shock omg",
    "😴" to "sleep tired zzz",
    "👍" to "thumbs up yes like ok",
    "👎" to "thumbs down no dislike",
    "👏" to "clap applause bravo",
    "🙌" to "hooray celebrate praise",
    "🤝" to "handshake deal agree",
    "🙏" to "pray thanks please hope",
    "✌️" to "peace victory two",
    "🤞" to "fingers crossed luck",
    "🫶" to "heart hands love",
    "💪" to "strong muscle flex gym",
    "👋" to "wave hello hi bye",
    "🤙" to "call shaka chill",
    "👌" to "ok perfect",
    "🫡" to "salute respect",
    "❤️" to "heart love red",
    "🩷" to "pink heart love",
    "🧡" to "orange heart love",
    "💛" to "yellow heart love",
    "💚" to "green heart love",
    "💙" to "blue heart love",
    "💜" to "purple heart love",
    "🖤" to "black heart",
    "🤍" to "white heart",
    "💔" to "broken heart sad",
    "❤️‍🔥" to "fire heart passion",
    "✨" to "sparkles stars magic",
    "🔥" to "fire hot lit flame",
    "🎉" to "party confetti celebrate",
    "🎊" to "celebrate confetti",
    "🚀" to "rocket launch space fast",
    "⚡" to "lightning bolt fast energy",
    "🌟" to "star glow shine",
    "💯" to "100 percent perfect",
    "✅" to "check done verified yes",
    "❌" to "cross no wrong",
    "🔒" to "lock encrypted private",
    "🛡️" to "shield security safe",
    "🎧" to "music headphones audio",
    "📸" to "camera photo snap",
    "🎬" to "movie video action",
    "☕" to "coffee tea morning drink",
    "🍕" to "pizza food",
    "🍔" to "burger food",
    "🌍" to "earth world globe",
    "✈️" to "plane travel flight",
    "🏆" to "trophy win champion",
    "⚽" to "soccer football sport",
    "💡" to "idea lightbulb smart",
    "💻" to "laptop code tech",
    "📱" to "phone mobile"
)

@Composable
fun ExpressionTray(
    recentEmojis: List<String>,
    selectedSkinTone: String,
    onSelectEmoji: (String) -> Unit,
    onSelectGif: (GifItem) -> Unit,
    onSkinToneChanged: (String) -> Unit,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    var activeTab by remember { mutableIntStateOf(0) }
    var emojiCategory by remember { mutableIntStateOf(1) }
    var emojiQuery by remember { mutableStateOf("") }
    var gifQuery by remember { mutableStateOf("") }
    var gifCategory by remember { mutableStateOf("") }
    var gifs by remember { mutableStateOf<List<GifItem>>(RelayUploadClient.FALLBACK_GIFS) }
    var loadingGifs by remember { mutableStateOf(false) }

    val skinTones = remember {
        listOf(
            "" to Color(0xFFFACC15),
            "\uD83C\uDFFB" to Color(0xFFFDE0C8),
            "\uD83C\uDFFC" to Color(0xFFE7BA95),
            "\uD83C\uDFFD" to Color(0xFFC48C62),
            "\uD83C\uDFFE" to Color(0xFF8C5A3C),
            "\uD83C\uDFFF" to Color(0xFF4F3424)
        )
    }

    val emojiCategories = remember(recentEmojis) {
        listOf(
            EmojiCategorySpec("Recent", LucideIcons.Clock, recentEmojis.ifEmpty { listOf("😀", "😂", "❤️", "👍", "🔥", "🎉", "🙏") }),
            EmojiCategorySpec("Smileys", LucideIcons.Smile, listOf("😀", "😃", "😄", "😁", "😅", "😂", "🤣", "😊", "😇", "🥰", "😍", "🤩", "😘", "😜", "🤪", "🥳", "😎", "🤓", "🧐", "😭", "😡", "🤯", "😱", "😴", "🥺", "🥹", "😏", "😌")),
            EmojiCategorySpec("People", LucideIcons.User, listOf("👍", "👎", "👏", "🙌", "🤝", "🙏", "✌️", "🤞", "🫶", "💪", "👋", "🤙", "👌", "🫵", "🫡", "✍️", "👀", "🧠", "🫂", "💁", "🙋")),
            EmojiCategorySpec("Nature", LucideIcons.Sparkles, listOf("✨", "🌟", "🔥", "⚡", "🌈", "☀️", "🌙", "⭐", "🌸", "🌿", "🍀", "🌊", "🦋", "🐶", "🐱")),
            EmojiCategorySpec("Food", LucideIcons.Coffee, listOf("☕", "🍵", "🧋", "🍕", "🍔", "🍟", "🌮", "🍣", "🍰", "🍩", "🍓", "🥑", "🍿", "🥂")),
            EmojiCategorySpec("Travel", LucideIcons.MapPin, listOf("✈️", "🚀", "🚗", "🚆", "🌍", "🏝️", "🏔️", "🏙️", "🧭", "📍", "🗺️", "🏕️")),
            EmojiCategorySpec("Activities", LucideIcons.Activity, listOf("🎉", "🎊", "🏆", "⚽", "🏀", "🎮", "🎧", "🎵", "🎨", "🎬", "📸", "🎤")),
            EmojiCategorySpec("Objects", LucideIcons.Lightbulb, listOf("💡", "💻", "📱", "🔒", "🛡️", "🔑", "💎", "📦", "📝", "📅", "⏰", "🔔")),
            EmojiCategorySpec("Symbols", LucideIcons.Hash, listOf("❤️", "🩷", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "💔", "❤️‍🔥", "💕", "💯", "✅", "❌", "⚠️", "➕", "♾️"))
        )
    }

    LaunchedEffect(activeTab, gifQuery, gifCategory) {
        if (activeTab == 1) {
            loadingGifs = true
            val effective = gifQuery.trim().ifBlank { gifCategory }
            gifs = RelayUploadClient.searchGifs(effective)
            loadingGifs = false
        }
    }

    Surface(
        color = airColors.card,
        border = BorderStroke(1.dp, airColors.border),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(316.dp)
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top search pill + skin-tone cycler + close X matching Pages 4-5
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = airColors.input,
                    border = BorderStroke(1.dp, airColors.border.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Search,
                            contentDescription = null,
                            tint = airColors.mutedForeground,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        val activeQuery = if (activeTab == 0) emojiQuery else gifQuery
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.weight(1f)) {
                            if (activeQuery.isEmpty()) {
                                Text(
                                    text = if (activeTab == 0) "Search animated emojis..." else "Search thousands of GIFs...",
                                    fontSize = 13.sp,
                                    color = airColors.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = activeQuery,
                                onValueChange = { q -> if (activeTab == 0) emojiQuery = q else gifQuery = q },
                                singleLine = true,
                                textStyle = LocalTextStyle.current.copy(color = airColors.foreground, fontSize = 13.sp),
                                cursorBrush = SolidColor(airColors.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (activeQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { if (activeTab == 0) emojiQuery = "" else gifQuery = "" },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(LucideIcons.Close, contentDescription = "Clear", tint = airColors.mutedForeground, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }

                if (activeTab == 0) {
                    val activeIdx = skinTones.indexOfFirst { it.first == selectedSkinTone }.coerceAtLeast(0)
                    val toneColor = skinTones[activeIdx].second
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(airColors.secondary)
                            .clickable {
                                val next = skinTones[(activeIdx + 1) % skinTones.size].first
                                onSkinToneChanged(next)
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(toneColor)
                        )
                    }
                }

                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = LucideIcons.Close,
                        contentDescription = "Close tray",
                        tint = airColors.mutedForeground,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (activeTab == 0) {
                // 9 Lucide category icon buttons matching Page 4
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                ) {
                    items(emojiCategories.size) { idx ->
                        val cat = emojiCategories[idx]
                        val selected = emojiCategory == idx && emojiQuery.isBlank()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (selected) airColors.accent else Color.Transparent)
                                .clickable {
                                    emojiQuery = ""
                                    emojiCategory = idx
                                }
                        ) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = cat.label,
                                tint = if (selected) airColors.accentForeground else airColors.mutedForeground,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                val shownEmojis = remember(emojiQuery, emojiCategory, emojiCategories) {
                    val q = emojiQuery.trim().lowercase()
                    if (q.isNotBlank()) {
                        emojiCategories.flatMap { it.emojis }.distinct().filter { e ->
                            (EMOJI_KEYWORDS[e]?.contains(q) == true) || e.contains(q)
                        }
                    } else {
                        emojiCategories.getOrNull(emojiCategory)?.emojis ?: emptyList()
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(shownEmojis) { emoji ->
                        val effective = applySkinToneIfSupported(emoji, selectedSkinTone)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectEmoji(effective) }
                        ) {
                            AsyncImage(
                                model = emojiToApplePngUrl(effective),
                                contentDescription = effective,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            } else {
                val gifLoader = rememberAirHubGifImageLoader()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                ) {
                    items(RelayUploadClient.GIF_CATEGORIES) { (label, queryVal) ->
                        val selected = gifCategory == queryVal && gifQuery.isBlank()
                        Surface(
                            shape = CircleShape,
                            color = if (selected) airColors.primary else airColors.secondary,
                            modifier = Modifier
                                .height(30.dp)
                                .clip(CircleShape)
                                .clickable {
                                    gifQuery = ""
                                    gifCategory = queryVal
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) airColors.onPrimary else airColors.mutedForeground
                                )
                            }
                        }
                    }
                }
                if (loadingGifs) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = airColors.primary)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(gifs, key = { it.id }) { gif ->
                            AsyncImage(
                                model = gif.previewUrl.ifBlank { gif.gifUrl },
                                imageLoader = gifLoader,
                                contentDescription = gif.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.45f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(airColors.secondary)
                                    .clickable { onSelectGif(gif) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = airColors.border.copy(alpha = 0.7f))

            // Bottom centered [ Emoji | GIF ] switcher matching Pages 4-5
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = airColors.secondary,
                    border = BorderStroke(1.dp, airColors.border.copy(alpha = 0.7f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(3.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (activeTab == 0) airColors.card else Color.Transparent,
                            shadowElevation = if (activeTab == 0) 1.dp else 0.dp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { activeTab = 0 }
                                .testTag("expression_tab_emoji")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Smile,
                                    contentDescription = null,
                                    tint = if (activeTab == 0) airColors.foreground else airColors.mutedForeground,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Emoji",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activeTab == 0) airColors.foreground else airColors.mutedForeground
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (activeTab == 1) airColors.card else Color.Transparent,
                            shadowElevation = if (activeTab == 1) 1.dp else 0.dp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { activeTab = 1 }
                                .testTag("expression_tab_gif")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Sparkles,
                                    contentDescription = null,
                                    tint = if (activeTab == 1) airColors.foreground else airColors.mutedForeground,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "GIF",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activeTab == 1) airColors.foreground else airColors.mutedForeground
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun applySkinToneIfSupported(emoji: String, modifier: String): String {
    if (modifier.isBlank()) return emoji
    return if (emoji in setOf("👍", "👎", "👏", "🙌", "🤝", "🙏", "✌️", "🤞", "🫶", "💪", "👋", "🤙", "👌", "✍️")) {
        "$emoji$modifier"
    } else emoji
}
