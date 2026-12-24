package com.deckmaster

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.deckmaster.data.*
import com.deckmaster.engine.SpreadEngine
import com.deckmaster.engine.SpreadEngine.Planet
import com.deckmaster.engine.SpreadEngine.SpreadType
import com.deckmaster.ui.theme.*
import com.deckmaster.viewmodel.DeckViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DeckMasterTheme {
                DeckMasterApp()
            }
        }
    }
}

@Composable
fun DeckMasterApp(vm: DeckViewModel = viewModel()) {
    val tabletsReady by vm.tabletsReady.collectAsStateWithLifecycle()
    val birthData    by vm.birthData.collectAsStateWithLifecycle()
    val spreads      by vm.spreads.collectAsStateWithLifecycle()
    val birthCard    by vm.birthCard.collectAsStateWithLifecycle()
    val isCalculating by vm.isCalculating.collectAsStateWithLifecycle()
    val error        by vm.error.collectAsStateWithLifecycle()

    // Trigger recalc after tablets finish loading
    LaunchedEffect(tabletsReady) {
        if (tabletsReady) vm.onTabletsReady()
    }

    if (!tabletsReady) {
        LoadingScreen()
        return
    }

    if (birthData == null) {
        BirthDateScreen(onConfirm = { y, m, d, sunrise ->
            vm.setBirthData(y, m, d, sunrise)
        })
        return
    }

    var showHelp by rememberSaveable { mutableStateOf(false) }
    if (showHelp) {
        HelpScreen(onBack = { showHelp = false })
        return
    }

    MainSpreadScreen(
        vm = vm,
        spreads = spreads,
        birthCard = birthCard,
        isCalculating = isCalculating,
        error = error,
        birthData = birthData!!,
        onResetBirth = vm::clearBirthData,
        onHelp = { showHelp = true }
    )

    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { vm.clearError() },
            title = { Text("Error") },
            text  = { Text(msg) },
            confirmButton = { TextButton(onClick = { vm.clearError() }) { Text("OK") } }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Loading Screen
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(MidnightBlue), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("🃏", fontSize = 64.sp)
            Text("DeckMaster", color = CardGold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            CircularProgressIndicator(color = CardGold)
            Text("Preparing card tablets...", color = OnSurface.copy(alpha = 0.7f), fontSize = 14.sp)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Birth Date Entry Screen
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun BirthDateScreen(onConfirm: (Int, Int, Int, Boolean) -> Unit) {
    val context = LocalContext.current
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var showSunriseDialog by remember { mutableStateOf(false) }
    var pendingDate by remember { mutableStateOf<LocalDate?>(null) }

    fun showDatePicker() {
        val today = LocalDate.now()
        DatePickerDialog(
            context,
            { _, y, m, d -> pendingDate = LocalDate.of(y, m + 1, d); showSunriseDialog = true },
            today.year - 30, today.monthValue - 1, today.dayOfMonth
        ).show()
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepPurple, MidnightBlue))),
        contentAlignment = Alignment.Center
    ) {
        Card(
            Modifier.fillMaxWidth(0.88f).padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text("🃏", fontSize = 56.sp)
                Text("DeckMaster", color = CardGold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Enter your date of birth to reveal your life spread",
                    color = OnSurface.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Divider(color = CardGold.copy(alpha = 0.3f))

                selectedDate?.let { d ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.DateRange, "date", tint = CardGold)
                        Text(
                            d.format(DateTimeFormatter.ofPattern("MMMM d, yyyy")),
                            color = CardGoldLight,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                    }
                }

                Button(
                    onClick = { showDatePicker() },
                    colors = ButtonDefaults.buttonColors(containerColor = CardGold, contentColor = DeepPurple),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.DateRange, "pick date")
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedDate == null) "Select Birth Date" else "Change Date",
                         fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showSunriseDialog) {
        AlertDialog(
            onDismissRequest = { showSunriseDialog = false },
            containerColor = SurfaceDark,
            title = {
                Text("Sunrise Question", color = CardGold, fontWeight = FontWeight.Bold)
            },
            text = {
                val d = pendingDate
                Text(
                    "Were you born before or after sunrise on " +
                    (d?.format(DateTimeFormatter.ofPattern("MMMM d, yyyy")) ?: "") + "?\n\n" +
                    "If born before sunrise, your card day begins the previous day.",
                    color = OnSurface
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSunriseDialog = false
                    pendingDate?.let {
                        selectedDate = it
                        onConfirm(it.year, it.monthValue, it.dayOfMonth, true)
                    }
                }) { Text("Before Sunrise", color = HeartsRed) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSunriseDialog = false
                    pendingDate?.let {
                        selectedDate = it
                        onConfirm(it.year, it.monthValue, it.dayOfMonth, false)
                    }
                }) { Text("After Sunrise", color = CardGold) }
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Help Screen
// ─────────────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("How to Read the Spread", color = CardGold, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = CardGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        },
        containerColor = MidnightBlue
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            item {
                Text(
                    "Court-card influences",
                    color = CardGoldLight,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Use these rules when a line contains a Jack, Queen, or King. Read cards from the court card outward; a face-down card stops the influence.",
                    color = OnSurface.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            item {
                HelpRuleCard(
                    title = "Jacks do not specify gender",
                    body = "A Jack may represent a male or female person. Do not assign gender unless the spread or your situation gives you a specific reason to do so.",
                    example = "Example: J♣ can represent a young man, young woman, or another person whose role fits the Jack."
                )
            }
            item {
                HelpRuleCard(
                    title = "Three-card influence",
                    body = "A court card's influence can extend up to three cards away. The first card shows the represented person's feelings, the second shows their thoughts, and the third shows the interaction between that person and the person whose birthday was entered.",
                    example = "Example: Q♥ · 7♣ · K♠ · 3♦\nQ♥ = feelings, K♠ = thoughts, 3♦ = interaction."
                )
            }
            item {
                HelpRuleCard(
                    title = "When the court card is near an edge",
                    body = "If only two cards lie between the court card and the edge of the line, the card closest to the court card is the reason for the contact and the outer card is the interaction. If only one card lies between the court card and the edge, that card is the interaction.",
                    example = "Two cards: Q♥ · 8♣ · 4♦ → 8♣ is the reason; 4♦ is the interaction.\nOne card: K♠ · 9♥ → 9♥ is the interaction."
                )
            }
            item {
                HelpRuleCard(
                    title = "Two court cards in one line",
                    body = "When two or more cards are between court cards, the cards between them are important. For 1, 3, or 5 cards between them, the middle card shows their interaction with each other; read the remaining cards using the court-card rules above. For 2 or 4 cards between them, the two middle cards show each court card's interaction with the birthday person, not with each other.",
                    example = "One card: Q♥ · 6♣ · K♠ → 6♣ shows how they relate.\nTwo cards: Q♥ · 6♣ · 9♦ · K♠ → 6♣ and 9♦ show each person's interaction with the birthday person."
                )
            }
            item {
                HelpRuleCard(
                    title = "A face-down card blocks influence",
                    body = "A court card's influence cannot pass an upside-down (face-down) card. Interpret cards beyond that card independently of the court card.",
                    example = "Example: Q♥ · 7♣ · [face-down] · K♠ → Q♥ does not influence K♠ through the face-down card."
                )
            }
            item {
                HelpRuleCard(
                    title = "Relationships between court cards",
                    body = "If two court cards on the same line have the same suit, the people they represent are closely related or in a relationship. If they are the same color but different suits, they are distantly related or are exes.",
                    example = "Same suit: Q♥ + K♥ → close relationship or family connection.\nSame color, different suits: Q♥ + K♦ → distant relation or exes."
                )
            }
            item {
                Text(
                    "These are interpretive guidelines. Let the surrounding cards and the situation provide the final context.",
                    color = OnSurface.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun HelpRuleCard(title: String, body: String, example: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Info, contentDescription = null, tint = CardGold, modifier = Modifier.size(18.dp))
                Text(title, color = CardGoldLight, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text(body, color = OnSurface, fontSize = 14.sp, lineHeight = 19.sp)
            Text(
                example,
                color = PlanetGlow,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.background(MidnightBlue, RoundedCornerShape(8.dp)).padding(9.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Main Spread Screen
// ─────────────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainSpreadScreen(
    vm: DeckViewModel,
    spreads: List<SpreadEngine.SpreadResult>,
    birthCard: String,
    isCalculating: Boolean,
    error: String?,
    birthData: DeckViewModel.BirthData,
    onResetBirth: () -> Unit,
    onHelp: () -> Unit
) {
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = { showResetConfirm = true })
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = SurfaceDark,
            title = { Text("Change birth date?", color = CardGold, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This clears the saved birth date and returns to the entry screen.",
                    color = OnSurface
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    onResetBirth()
                }) { Text("Change", color = HeartsRed) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = CardGold)
                }
            }
        )
    }

    val context = LocalContext.current
    val selectedSpreadIdx by vm.selectedSpreadIndex.collectAsStateWithLifecycle()
    val selectedCardIdx   by vm.selectedCardIndex.collectAsStateWithLifecycle()
    val targetDate        by vm.targetDate.collectAsStateWithLifecycle()

    val currentSpread = spreads.getOrNull(selectedSpreadIdx)
    val spreadTypes   = SpreadType.values()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("DeckMaster", color = CardGold, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        if (birthCard.isNotBlank()) {
                            Text(
                                "Birth card: ${CARD_NAMES[birthCard] ?: birthCard}  •  " +
                                targetDate.format(DateTimeFormatter.ofPattern("MMM d yyyy")),
                                color = OnSurface.copy(alpha = 0.6f),
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark),
                actions = {
                    IconButton(onClick = onHelp) {
                        Icon(Icons.Default.Info, "Help", tint = CardGold)
                    }
                    IconButton(onClick = {
                        val t = targetDate
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> vm.setTargetDate(LocalDate.of(y, m + 1, d)) },
                            t.year, t.monthValue - 1, t.dayOfMonth
                        ).show()
                    }) { Icon(Icons.Default.DateRange, "target date", tint = CardGold) }
                }
            )
        },
        containerColor = MidnightBlue
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {

            // Spread type tabs
            ScrollableTabRow(
                selectedTabIndex = selectedSpreadIdx,
                containerColor = SurfaceDark,
                contentColor = CardGold,
                edgePadding = 8.dp
            ) {
                spreadTypes.forEachIndexed { i, type ->
                    val available = spreads.getOrNull(i)?.available ?: true
                    Tab(
                        selected = selectedSpreadIdx == i,
                        enabled = available,
                        onClick  = { vm.selectSpread(i) },
                        text = {
                            Text(
                                type.label,
                                fontWeight = if (selectedSpreadIdx == i) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    !available -> OnSurface.copy(alpha = 0.25f)
                                    selectedSpreadIdx == i -> CardGold
                                    else -> OnSurface.copy(alpha = 0.6f)
                                }
                            )
                        }
                    )
                }
            }

            if (isCalculating) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CardGold)
                }
                return@Column
            }

            currentSpread?.let { spread ->
              if (!spread.available) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        spread.unavailableReason
                            ?: "This spread is not available on this date.",
                        color = OnSurface.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
              } else {
                Column(Modifier.fillMaxSize()) {
                    // Ruler row (ruler = -1, planet cards = -2..-8)
                    RulerRow(
                        spread, selectedCardIdx,
                        onRulerTap = { vm.selectCard(-1) },
                        onPlanetTap = { planetIdx -> vm.selectCard(-planetIdx - 2) }
                    )

                    // Card grid  ← main body
                    Box(Modifier.weight(1f)) {
                        CardGrid(
                            spread = spread,
                            selectedCardIdx = selectedCardIdx,
                            onCardTap = { vm.selectCard(it) }
                        )
                    }

                    // Interpretation panel
                    selectedCardIdx?.let { idx ->
                        val planetIdx = if (idx <= -2) -idx - 2 else null
                        val (cardCode, cardIndex) = when {
                            idx == -1 -> Pair(spread.rulerCard, null)
                            planetIdx != null ->
                                Pair(spread.planetCards.getOrElse(planetIdx) { "" }, null)
                            else -> Pair(spread.quad.getOrElse(idx) { "" }, idx)
                        }
                        val lineRange = when {
                            cardIndex == null -> null
                            cardIndex in 0..2 -> 0..2
                            else -> {
                                val rowStart = 3 + ((cardIndex - 3) / 7) * 7
                                rowStart..(rowStart + 6)
                            }
                        }
                        InterpretationPanel(
                            cardCode  = cardCode,
                            cardIndex = cardIndex,
                            planetIndex = planetIdx,
                            lineCards = lineRange?.map { spread.quad.getOrElse(it) { "0A" } },
                            linePosition = lineRange?.let { cardIndex!! - it.first },
                            onDismiss = { vm.selectCard(idx) }
                        )
                    }
                }
              }
            } ?: run {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Select a birth date to begin.", color = OnSurface.copy(alpha = 0.5f))
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Ruler Row
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun RulerRow(spread: SpreadEngine.SpreadResult, selectedCardIdx: Int?, onRulerTap: () -> Unit, onPlanetTap: (Int) -> Unit = {}) {
    val planetLabels = listOf("☿","♀","♂","♃","♄","☉","☽")
    val planets = listOf("Mercury","Venus","Mars","Jupiter","Saturn","Sun","Moon")

    Card(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceMid),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Ruler — tappable
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clickable { onRulerTap() }
                ) {
                    Text("Ruler", color = RulerGlow, fontSize = 8.sp)
                    PlayingCard(
                        code = spread.rulerCard,
                        isRuler = true,
                        isHighlighted = true,
                        isSmall = true,
                        isSelected = selectedCardIdx == -1
                    )
                }

                Divider(Modifier.width(1.dp).height(44.dp), color = CardGold.copy(alpha = 0.3f))

                // Planet cards
                spread.planetCards.take(7).forEachIndexed { i, card ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).clickable { onPlanetTap(i) }
                    ) {
                        Text(planetLabels.getOrElse(i){"?"}, color = PlanetGlow, fontSize = 10.sp)
                        PlayingCard(
                            code = card, isRuler = false, isHighlighted = false,
                            isSmall = true, isSelected = selectedCardIdx == -i - 2
                        )
                    }
                }
            }

            // Info label
            Text(
                "${spread.spreadType.label}  ${spread.info}",
                color = CardGold.copy(alpha = 0.7f),
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 2.dp).align(Alignment.End)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Card Grid
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun CardGrid(
    spread: SpreadEngine.SpreadResult,
    selectedCardIdx: Int?,
    onCardTap: (Int) -> Unit
) {
    val planetCards = spread.planetCards.toSet()

    // Group headers: Crown(0-2), then 7 planets × 7 cards
    val sectionLabels = mapOf(
        0 to "Crown", 3 to "Mercury", 10 to "Venus", 17 to "Mars",
        24 to "Jupiter", 31 to "Saturn", 38 to "Sun", 45 to "Moon"
    )

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        // Render by planet group
        val groups = listOf(
            "Crown"   to (0..2),
            "Mercury" to (3..9),
            "Venus"   to (10..16),
            "Mars"    to (17..23),
            "Jupiter" to (24..30),
            "Saturn"  to (31..37),
            "Sun"     to (38..44),
            "Moon"    to (45..51)
        )
        groups.forEachIndexed { grpIdx, (label, range) ->
            // grpIdx 0 = Crown (no date label), 1..7 = Mercury..Moon (labels index 0..6)
            val dateLabelIdx = grpIdx - 1
            val dateLabel = if (dateLabelIdx >= 0) spread.rowDateLabels.getOrNull(dateLabelIdx) else null
            item {
                PlanetSectionHeader(label, dateLabel)
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    range.forEach { idx ->
                        val code = spread.quad.getOrElse(idx) { "0A" }
                        val isPlanetCard = code in planetCards
                        val isSelected  = selectedCardIdx == idx
                        Box(
                            Modifier.weight(1f).clickable { onCardTap(idx) }
                        ) {
                            PlayingCard(
                                code = code,
                                isRuler = false,
                                isHighlighted = isPlanetCard,
                                isSmall = false,
                                isSelected = isSelected
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
fun PlanetSectionHeader(label: String, dateLabel: Pair<String, String>? = null) {
    val symbol = when (label) {
        "Crown"   -> "✦"
        "Mercury" -> "☿"
        "Venus"   -> "♀"
        "Mars"    -> "♂"
        "Jupiter" -> "♃"
        "Saturn"  -> "♄"
        "Sun"     -> "☉"
        "Moon"    -> "☽"
        else      -> "·"
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp, start = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(symbol, color = PlanetGlow, fontSize = 14.sp)
        Text(label,  color = PlanetGlow, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        if (dateLabel != null) {
            Text(
                dateLabel.first,
                color = CardGold.copy(alpha = 0.7f),
                fontSize = 10.sp
            )
            Divider(Modifier.weight(1f).height(1.dp), color = PlanetGlow.copy(alpha = 0.2f))
            Text(
                dateLabel.second,
                color = CardGold.copy(alpha = 0.7f),
                fontSize = 10.sp
            )
        } else {
            Divider(Modifier.weight(1f).height(1.dp), color = PlanetGlow.copy(alpha = 0.2f))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Playing Card composable
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun PlayingCard(
    code: String,
    isRuler: Boolean,
    isHighlighted: Boolean,
    isSmall: Boolean,
    isSelected: Boolean = false
) {
    val isNull = (code == "0A")
    val suit   = cardSuit(code)
    val red    = isRed(code)

    val borderColor = when {
        isSelected    -> CardGold
        isRuler       -> RulerGlow
        isHighlighted -> PlanetGlow
        isNull        -> NullCard
        else          -> SurfaceMid
    }
    val borderWidth = when {
        isSelected || isRuler || isHighlighted -> 2.dp
        else -> 1.dp
    }
    val bgColor = when {
        isNull     -> SurfaceMid.copy(alpha = 0.5f)
        isSelected -> CardGold.copy(alpha = 0.15f)
        else       -> Color(0xFFEFEFEF)
    }
    val textColor = if (isNull) NullCard else if (red) HeartsRed else SpadesBlack

    val cardWidth  = if (isSmall) 34.dp else 42.dp
    val cardHeight = if (isSmall) 44.dp else 58.dp
    val fontSize   = if (isSmall) 9.sp else 11.sp

    Card(
        modifier = Modifier.width(cardWidth).height(cardHeight)
            .border(borderWidth, borderColor, RoundedCornerShape(4.dp)),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(if (isSelected) 4.dp else 1.dp)
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (isNull) {
                // Nullified = face-down card (card back)
                Box(
                    Modifier.fillMaxSize().background(CardBack, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⬡", color = CardBackPattern, fontSize = fontSize)
                }
            } else {
                Text(
                    cardLabel(code),
                    color = textColor,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Interpretation Panel
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun InterpretationPanel(
    cardCode: String,
    cardIndex: Int?,          // null = ruler/planet card; 0..51 = spread position
    planetIndex: Int? = null, // 0..6 = Mercury..Moon planet-pattern card
    lineCards: List<String>? = null, // the row this card sits in, for court rules
    linePosition: Int? = null,
    onDismiss: () -> Unit
) {
    val planetNames = listOf("Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Sun", "Moon")
    val cardName = CARD_NAMES[cardCode] ?: cardCode
    val isNull   = cardCode == "0A"

    // Determine section label and data key based on position
    val (sectionLabel, dataKey) = when {
        isNull         -> Pair(null, null)
        planetIndex != null -> Pair(null, planetNames.getOrElse(planetIndex) { "Crown" })
        cardIndex == null  -> Pair("SPREAD RULER", "Crown")
        cardIndex == 0     -> Pair("AFFECTS YOU",  "Crown")
        cardIndex == 1     -> Pair("BIRTH CARD",   "Birthcard")
        cardIndex == 2     -> Pair("LIKELY RESPONSE", "Crown")
        cardIndex in 3..9  -> Pair(null, "Mercury")
        cardIndex in 10..16 -> Pair(null, "Venus")
        cardIndex in 17..23 -> Pair(null, "Mars")
        cardIndex in 24..30 -> Pair(null, "Jupiter")
        cardIndex in 31..37 -> Pair(null, "Saturn")
        cardIndex in 38..44 -> Pair(null, "Sun")
        else               -> Pair(null, "Moon")
    }

    // Planet label for subtitle (Crown/ruler use "Crown" position)
    val planetLabel = when {
        planetIndex != null              -> planetNames.getOrElse(planetIndex) { "Crown" }
        cardIndex == null                -> "Crown"
        cardIndex in 0..2                -> "Crown"
        cardIndex in 3..9                -> "Mercury"
        cardIndex in 10..16              -> "Venus"
        cardIndex in 17..23              -> "Mars"
        cardIndex in 24..30              -> "Jupiter"
        cardIndex in 31..37              -> "Saturn"
        cardIndex in 38..44              -> "Sun"
        else                             -> "Moon"
    }

    // Build text: label description (if any) + card data
    val labelText = if (sectionLabel != null)
        com.deckmaster.data.CardInterpretations.getLabel(sectionLabel)
    else ""

    val cardText = when {
        isNull      -> "This card is placed face down. It has been nullified and its energies do not apply during this period."
        planetIndex != null && dataKey != null ->
            com.deckmaster.data.PlanetPatternData.get(dataKey, cardCode)
        dataKey != null -> com.deckmaster.data.CardInterpretations.get(dataKey, cardCode)
        else -> ""
    }

    val baseText = when {
        labelText.isNotBlank() && cardText.isNotBlank() -> "$labelText\n\n$cardText"
        labelText.isNotBlank() -> labelText
        else -> cardText.ifBlank { "No interpretation available for $cardName." }
    }

    // Zak's court-card rules applied to this card's line (24 Dec 2026)
    val lineReading = if (lineCards != null && linePosition != null)
        com.deckmaster.data.CourtLineReading.describe(lineCards, linePosition) {
            CARD_NAMES[it] ?: it
        }
    else null

    val displayText = if (lineReading != null)
        "$baseText\n\nIn this line\n$lineReading"
    else baseText

    Card(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp, max = 320.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
        elevation = CardDefaults.cardElevation(8.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            // Header
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        cardName,
                        color = if (isRed(cardCode)) HeartsRed else CardGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        "$planetLabel Position",
                        color = PlanetGlow,
                        fontSize = 11.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier.size(42.dp, 56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayingCard(code = cardCode, isRuler = false, isHighlighted = false, isSmall = false)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, "close", tint = OnSurface.copy(alpha = 0.5f))
                    }
                }
            }

            Divider(Modifier.padding(vertical = 8.dp), color = CardGold.copy(alpha = 0.2f))

            // Scrollable text body
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(displayText, color = OnSurface, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}
