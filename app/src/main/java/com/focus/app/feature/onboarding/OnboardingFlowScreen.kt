package com.focus.app.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focus.app.core.permissions.GuidedPermissionType
import com.focus.app.core.permissions.PermissionGrantWatcher
import com.focus.app.core.permissions.PermissionManager
import com.focus.app.feature.permissions.ProminentDisclosureDialog
import com.focus.app.feature.permissions.ProminentDisclosureType
import com.focus.app.feature.permissions.launchGuidedPermission
import com.focus.app.feature.tools.ToolsViewModel
import com.focus.app.ui.components.BentoCard
import com.focus.app.ui.components.RegaMascotVector
import com.focus.app.ui.components.RegaMood
import com.focus.app.ui.components.SilkAlabasterButton
import com.focus.app.ui.components.StatusPillBadge
import com.focus.app.ui.theme.FocusPalette

private data class OnboardingPermissionStep(
    val title: String,
    val description: String,
    val granted: Boolean,
    val disclosureType: ProminentDisclosureType?,
    val intentProvider: () -> Intent,
)

/**
 * 7-Step Regain Onboarding Funnel in Nocturnal Slate & Verdigris Studio theme
 * with Google Play Prominent Disclosures before sensitive permissions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingFlowScreen(
    permissionManager: PermissionManager,
    permissionGrantWatcher: PermissionGrantWatcher,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    toolsViewModel: ToolsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val toolsState by toolsViewModel.uiState.collectAsStateWithLifecycle()
    val uiPrefs = remember { context.getSharedPreferences("focus_ui_prefs", Context.MODE_PRIVATE) }

    var step by rememberSaveable { mutableIntStateOf(0) }
    var displayName by rememberSaveable {
        mutableStateOf(uiPrefs.getString("user_display_name", "").orEmpty())
    }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var selectedGoalHours by rememberSaveable { mutableIntStateOf(6) }
    val selectedCommitments = remember {
        mutableStateListOf(
            "Plan and finish my daily study goals",
            "No Reels or Shorts before studying",
        )
    }
    var snapshot by remember { mutableStateOf(permissionManager.getSnapshot()) }
    var pendingDisclosure by remember { mutableStateOf<ProminentDisclosureType?>(null) }
    val justGranted by permissionGrantWatcher.lastGrantedPermission.collectAsStateWithLifecycle()

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        snapshot = permissionManager.getSnapshot()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = permissionManager.getSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launchIntent(intent: Intent) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun finishOnboarding() {
        uiPrefs.edit()
            .putString("user_display_name", displayName.trim().ifBlank { "Focused Learner" })
            .putString("ob_commitments", selectedCommitments.joinToString("|"))
            .putBoolean("onboarding_completed", true)
            .apply()
        toolsViewModel.saveExamCommitment(selectedGoalHours * 60)
        onCompleted()
    }

    val totalSteps = 7
    val progress = ((step + 1).toFloat() / totalSteps.toFloat()).coerceIn(0.14f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "onboardingProgress",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FocusPalette.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top Progress Header (1:1 with Stitch 10)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (step > 0) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = FocusPalette.TextPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { step -= 1 },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(FocusPalette.ElevatedSurface),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(FocusPalette.Mint, FocusPalette.Indigo),
                            ),
                        ),
                )
            }

            Text(
                text = "Skip",
                color = FocusPalette.TextSecondary,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { finishOnboarding() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }

        // Step Body
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (step) {
                // STEP 0: Welcome & Name
                0 -> {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            RegaMascotVector(size = 112.dp, mood = RegaMood.HAPPY, showHalo = true)
                        }
                    }
                    item {
                        Text(
                            text = "Hi! I'm Rega, your offline focus coach.",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Everything stays 100% private on your phone with zero ads, zero paywalls, and all pro shields unlocked.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    item {
                        BentoCard(contentPadding = PaddingValues(18.dp)) {
                            Text(
                                text = "What should Rega call you?",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                placeholder = { Text("Enter your name (optional)", color = FocusPalette.TextMuted) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FocusPalette.Mint,
                                    unfocusedBorderColor = FocusPalette.BorderHairline,
                                    focusedTextColor = FocusPalette.TextPrimary,
                                    unfocusedTextColor = FocusPalette.TextPrimary,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // STEP 1: Exam Selection (816 Exams)
                1 -> {
                    item {
                        Text(
                            text = "What are you preparing for?",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Search ${toolsState.totalExamCount} competitive exams or study tracks.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    item {
                        val categories = listOf("All", "Medical", "Engineering", "Civil", "Board")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            categories.forEach { cat ->
                                val selected = selectedCategory == cat
                                StatusPillBadge(
                                    text = cat,
                                    accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                    containerColor = if (selected) FocusPalette.Indigo else FocusPalette.CardSurface,
                                    borderColor = if (selected) FocusPalette.Indigo else FocusPalette.BorderHairline,
                                    onClick = {
                                        selectedCategory = cat
                                        toolsViewModel.setExamQuery(if (cat == "All") "" else cat)
                                    },
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = toolsState.examQuery,
                            onValueChange = toolsViewModel::setExamQuery,
                            placeholder = { Text("Search exam (NEET, JEE, UPSC, CBSE...)", color = FocusPalette.TextMuted) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = FocusPalette.TextMuted)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FocusPalette.Indigo,
                                unfocusedBorderColor = FocusPalette.BorderHairline,
                                focusedContainerColor = FocusPalette.CardSurface,
                                unfocusedContainerColor = FocusPalette.CardSurface,
                                focusedTextColor = FocusPalette.TextPrimary,
                                unfocusedTextColor = FocusPalette.TextPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            toolsState.examResults.take(18).forEach { exam ->
                                val selected = toolsState.selectedExamStory?.exam?.id == exam.id
                                StatusPillBadge(
                                    text = exam.name,
                                    accentColor = if (selected) FocusPalette.SilkAlabasterInk else FocusPalette.TextSecondary,
                                    containerColor = if (selected) FocusPalette.Mint else FocusPalette.CardSurface,
                                    borderColor = if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                                    onClick = { toolsViewModel.selectExam(exam) },
                                )
                            }
                        }
                    }
                }

                // STEP 2: Exam Story Stats & Before vs After
                2 -> {
                    val story = toolsState.selectedExamStory
                    val examTitle = story?.exam?.name ?: "NEET"
                    val appearedText = story?.appearedText?.takeIf { it.isNotBlank() } ?: "19,99,895"
                    val seatsText = story?.seatsText?.takeIf { it.isNotBlank() } ?: "64,121"
                    val chanceText = story?.chanceLabel?.takeIf { it.isNotBlank() } ?: "Only 3% chance"

                    item {
                        Text(
                            text = "YOUR EDGE",
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Every focused hour compounds.",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "For $examTitle ($appearedText preparing · $seatsText seats), protecting consistent deep work beats willpower alone.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    // V2 Before -> After Attention Transformation Card (zero F- shame framing)
                    item {
                        BentoCard(
                            containerColor = FocusPalette.CardSurface,
                            borderColor = FocusPalette.BorderHairline,
                            ambientGlowColor = FocusPalette.Mint,
                            ambientGlowAlignment = Alignment.TopEnd,
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Left: Today · Autopilot (fragmented bars)
                                BentoCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = FocusPalette.CoralContainer.copy(alpha = 0.55f),
                                    borderColor = FocusPalette.CoralBorder,
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Text(
                                        text = "Today · Autopilot",
                                        color = FocusPalette.Coral,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "5h 40m",
                                        color = FocusPalette.TextPrimary,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(Modifier.weight(1.2f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.Coral))
                                        Box(Modifier.weight(0.6f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.ElevatedSurface))
                                        Box(Modifier.weight(1.4f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.Coral))
                                        Box(Modifier.weight(0.5f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.ElevatedSurface))
                                        Box(Modifier.weight(0.9f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.Coral))
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Fragmented attention",
                                        color = FocusPalette.TextSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = FocusPalette.TextMuted,
                                    modifier = Modifier.size(16.dp),
                                )

                                // Right: With Focus (steady unbroken Sage flow)
                                BentoCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = FocusPalette.MintContainer.copy(alpha = 0.55f),
                                    borderColor = FocusPalette.MintBorder,
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Text(
                                        text = "With Focus",
                                        color = FocusPalette.Mint,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "3h 10m",
                                        color = FocusPalette.TextPrimary,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(FocusPalette.Mint),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Deep flow daily",
                                        color = FocusPalette.Mint,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            androidx.compose.material3.HorizontalDivider(color = FocusPalette.BorderHairline)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "+38 extra days / year for $examTitle & Deep Work",
                                color = FocusPalette.Gold,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }

                // STEP 3: Daily Screen-Time Self-Report
                3 -> {
                    item {
                        Text(
                            text = "How much screen time do you spend daily?",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "This estimates how many hours Focus can reclaim for your preparation.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    item {
                        val buckets = listOf(
                            "lt3" to "Under 3 hours / day",
                            "h3_6" to "3 – 6 hours / day",
                            "h6_9" to "6 – 9 hours / day",
                            "h9_12" to "9 – 12 hours / day",
                            "h12p" to "12+ hours / day",
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            buckets.forEach { (key, label) ->
                                val selected = toolsState.screenBucketKey == key
                                BentoCard(
                                    containerColor = if (selected) FocusPalette.IndigoContainer else FocusPalette.CardSurface,
                                    borderColor = if (selected) FocusPalette.Indigo else FocusPalette.BorderHairline,
                                    contentPadding = PaddingValues(16.dp),
                                    onClick = { toolsViewModel.selectScreenBucket(key) },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = label,
                                            color = FocusPalette.TextPrimary,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = FocusPalette.Indigo)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        BentoCard(
                            containerColor = FocusPalette.MintContainer.copy(alpha = 0.5f),
                            borderColor = FocusPalette.MintBorder,
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Text(
                                text = "Reclaimed Potential: ~${toolsState.projectedScreenHours} hrs/day",
                                color = FocusPalette.Mint,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Over ${(toolsState.projectedScreenHours * 30).toInt()} extra focused study hours every month.",
                                color = FocusPalette.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                // STEP 4: V2 Identity-First Reclaimed-Time Commitment (1:1 with Stitch 10)
                4 -> {
                    val reclaimedDays = selectedGoalHours * 6 + 2
                    val examLabel = toolsState.selectedExamStory?.exam?.name ?: "IIT JEE"
                    item {
                        Text(
                            text = "YOUR TIME BACK",
                            color = FocusPalette.Mint,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Reclaim $reclaimedDays full days every year.",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Replacing 2.5 hrs of daily autopilot with intentional focus transforms your baseline.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    item {
                        BentoCard(
                            containerColor = FocusPalette.CardSurface,
                            borderColor = FocusPalette.BorderHairline,
                            ambientGlowColor = FocusPalette.Mint,
                            ambientGlowAlignment = Alignment.TopEnd,
                            contentPadding = PaddingValues(18.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BentoCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = FocusPalette.CoralContainer.copy(alpha = 0.55f),
                                    borderColor = FocusPalette.CoralBorder,
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Text(
                                        text = "Today · Autopilot",
                                        color = FocusPalette.Coral,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "5h 40m",
                                        color = FocusPalette.TextPrimary,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(Modifier.weight(1.2f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.Coral))
                                        Box(Modifier.weight(0.6f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.ElevatedSurface))
                                        Box(Modifier.weight(1.4f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.Coral))
                                        Box(Modifier.weight(0.5f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.ElevatedSurface))
                                        Box(Modifier.weight(0.9f).height(5.dp).clip(RoundedCornerShape(999.dp)).background(FocusPalette.Coral))
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Fragmented attention",
                                        color = FocusPalette.TextSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = FocusPalette.TextMuted,
                                    modifier = Modifier.size(16.dp),
                                )

                                BentoCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = FocusPalette.MintContainer.copy(alpha = 0.55f),
                                    borderColor = FocusPalette.MintBorder,
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Text(
                                        text = "With Focus",
                                        color = FocusPalette.Mint,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "3h 10m",
                                        color = FocusPalette.TextPrimary,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(FocusPalette.Mint),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Deep flow daily",
                                        color = FocusPalette.Mint,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            androidx.compose.material3.HorizontalDivider(color = FocusPalette.BorderHairline)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "+$reclaimedDays extra days / year for $examLabel & Deep Work",
                                color = FocusPalette.Gold,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                    item {
                        Text(
                            text = "Choose your daily deep-focus anchor",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(2, 4, 6, 8).forEach { hours ->
                                val selected = selectedGoalHours == hours
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { selectedGoalHours = hours },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) FocusPalette.MintContainer else FocusPalette.CardSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) FocusPalette.Mint else FocusPalette.BorderHairline,
                                    ),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${hours}h",
                                            color = if (selected) FocusPalette.TextPrimary else FocusPalette.TextSecondary,
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        BentoCard(
                            containerColor = FocusPalette.CardSurface,
                            borderColor = FocusPalette.BorderSubtle,
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            val identityQuote = buildAnnotatedString {
                                append("\"I am someone who protects ")
                                withStyle(
                                    SpanStyle(
                                        color = FocusPalette.TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        fontStyle = FontStyle.Normal,
                                    ),
                                ) {
                                    append("$selectedGoalHours")
                                }
                                append(" hours of distraction-free focus every day.\"")
                            }
                            Text(
                                text = identityQuote,
                                color = FocusPalette.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    fontFeatureSettings = "tnum",
                                ),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    item {
                        val allCommitments = listOf(
                            "Plan and finish my daily study goals",
                            "No Reels or Shorts before studying",
                            "Protect my sleep & deep work windows",
                            "Take mindful breaks only after timers",
                        )
                        BentoCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "My Focus Commitments",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            allCommitments.forEach { text ->
                                val checked = selectedCommitments.contains(text)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (checked) selectedCommitments.remove(text)
                                            else selectedCommitments.add(text)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            if (checked) selectedCommitments.remove(text)
                                            else selectedCommitments.add(text)
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = FocusPalette.Mint,
                                            checkmarkColor = FocusPalette.SilkAlabasterInk,
                                        ),
                                    )
                                    Text(
                                        text = text,
                                        color = FocusPalette.TextPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                // STEP 5: Guided Permissions (Play Store Prominent Disclosures)
                5 -> {
                    val permRows = listOf(
                        OnboardingPermissionStep(
                            title = "Usage Access",
                            description = "Measures screen time & app limits locally.",
                            granted = snapshot.usageAccess,
                            disclosureType = ProminentDisclosureType.USAGE_ACCESS,
                            intentProvider = { permissionManager.usageAccessIntent() },
                        ),
                        OnboardingPermissionStep(
                            title = "Display Over Apps",
                            description = "Shows calm breathing & limit overlays.",
                            granted = snapshot.overlay,
                            disclosureType = ProminentDisclosureType.OVERLAY,
                            intentProvider = { permissionManager.overlayIntent() },
                        ),
                        OnboardingPermissionStep(
                            title = "Accessibility Shield",
                            description = "Blocks Shorts/Reels, websites & bypasses.",
                            granted = snapshot.accessibility,
                            disclosureType = ProminentDisclosureType.ACCESSIBILITY,
                            intentProvider = { permissionManager.accessibilityIntent() },
                        ),
                        OnboardingPermissionStep(
                            title = "Notification Access",
                            description = "Batches distracting alerts offline.",
                            granted = snapshot.notificationListener,
                            disclosureType = ProminentDisclosureType.NOTIFICATION_LISTENER,
                            intentProvider = { permissionManager.notificationListenerIntent() },
                        ),
                        OnboardingPermissionStep(
                            title = "Post Notifications",
                            description = "Powers focus timers & streak reminders.",
                            granted = snapshot.postNotifications,
                            disclosureType = null,
                            intentProvider = { permissionManager.appNotificationsIntent() },
                        ),
                        OnboardingPermissionStep(
                            title = "Alarms & Reminders",
                            description = "Triggers exact Pomodoro & schedule alarms.",
                            granted = snapshot.exactAlarms,
                            disclosureType = null,
                            intentProvider = { permissionManager.exactAlarmIntent() },
                        ),
                        OnboardingPermissionStep(
                            title = "Full-Screen Alarms",
                            description = "Lets scheduled alarms wake the screen (Android 14+).",
                            granted = snapshot.fullScreenIntent,
                            disclosureType = null,
                            intentProvider = { permissionManager.fullScreenIntentSettingsIntent() },
                        ),
                        OnboardingPermissionStep(
                            title = "Battery Settings",
                            description = "Keeps focus timers reliable in background.",
                            granted = snapshot.batteryOptimizationIgnored,
                            disclosureType = null,
                            intentProvider = { permissionManager.batteryOptimizationIntent() },
                        ),
                    )

                    item {
                        Text(
                            text = "Setup your on-device shields",
                            color = FocusPalette.TextPrimary,
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${snapshot.grantedCount} of ${snapshot.totalCount} granted · Floating OEM guide + auto-return enabled.",
                            color = FocusPalette.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (justGranted != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusPillBadge(
                                text = "${justGranted?.label} enabled ✓ Returned automatically",
                                accentColor = FocusPalette.Mint,
                                containerColor = FocusPalette.MintContainer,
                                borderColor = FocusPalette.MintBorder,
                                showDot = true,
                                onClick = { permissionGrantWatcher.clearLastGranted() },
                            )
                        }
                    }

                    item {
                        BentoCard(contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                permRows.forEach { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                if (!row.granted && row.disclosureType != null) {
                                                    pendingDisclosure = row.disclosureType
                                                } else if (row.title == "Post Notifications" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                } else if (row.title == "Battery Settings") {
                                                    launchGuidedPermission(context, permissionManager, permissionGrantWatcher, GuidedPermissionType.BATTERY)
                                                } else if (row.title == "Alarms & Reminders") {
                                                    launchGuidedPermission(context, permissionManager, permissionGrantWatcher, GuidedPermissionType.EXACT_ALARMS)
                                                } else if (row.title == "Full-Screen Alarms") {
                                                    launchGuidedPermission(context, permissionManager, permissionGrantWatcher, GuidedPermissionType.FULL_SCREEN_INTENT)
                                                } else {
                                                    launchIntent(row.intentProvider())
                                                }
                                            }
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (row.granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (row.granted) FocusPalette.Mint else FocusPalette.Gold,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column {
                                                Text(
                                                    text = row.title,
                                                    color = FocusPalette.TextPrimary,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = row.description,
                                                    color = FocusPalette.TextMuted,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (row.granted) {
                                            Text("Ready", color = FocusPalette.Mint, style = MaterialTheme.typography.labelLarge)
                                        } else {
                                            StatusPillBadge(
                                                text = "Enable",
                                                accentColor = FocusPalette.SilkAlabasterInk,
                                                containerColor = FocusPalette.Gold,
                                                borderColor = FocusPalette.Gold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // STEP 6: Ready Summary
                else -> {
                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            RegaMascotVector(size = 112.dp, mood = RegaMood.CHEERING, showHalo = true)
                        }
                    }
                    item {
                        val name = displayName.trim().ifBlank { "Focused Learner" }
                        val exam = toolsState.selectedExamStory?.exam?.name ?: "Deep Study"
                        BentoCard(contentPadding = PaddingValues(18.dp)) {
                            Text(
                                text = "You're ready, $name!",
                                color = FocusPalette.TextPrimary,
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SummaryBullet("Target Exam", exam)
                            SummaryBullet("Daily Goal", "${selectedGoalHours}h / day")
                            SummaryBullet("Commitments", "${selectedCommitments.size} active vows")
                            SummaryBullet("Shields", "${snapshot.grantedCount} / ${snapshot.totalCount} active")
                            SummaryBullet("Membership", "All Pro features unlocked offline")
                        }
                    }
                }
            }
        }

        // Sticky Bottom CTA (1:1 with Stitch 10)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(FocusPalette.Canvas)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SilkAlabasterButton(
                text = when (step) {
                    4 -> "Lock In My Commitment"
                    totalSteps - 1 -> "Enter Focus Studio"
                    else -> "Continue"
                },
                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                onClick = {
                    if (step < totalSteps - 1) {
                        step += 1
                    } else {
                        finishOnboarding()
                    }
                },
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (step == 4) {
                    "100% offline on-device · Shield setup next"
                } else {
                    "100% offline on-device · Zero ads or tracking"
                },
                color = FocusPalette.TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }

    val disclosure = pendingDisclosure
    if (disclosure != null) {
        ProminentDisclosureDialog(
            type = disclosure,
            onAgree = {
                pendingDisclosure = null
                launchGuidedPermission(
                    context = context,
                    permissionManager = permissionManager,
                    watcher = permissionGrantWatcher,
                    type = disclosure.guidedType,
                )
            },
            onDecline = { pendingDisclosure = null },
        )
    }
}

@Composable
private fun SummaryBullet(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = FocusPalette.TextMuted, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = FocusPalette.Mint, style = MaterialTheme.typography.labelLarge)
    }
}
