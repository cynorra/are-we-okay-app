package com.cynorra.areweokay.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.cynorra.areweokay.R
import com.cynorra.areweokay.data.MoodScale
import com.cynorra.areweokay.ui.wellbeing.BreathingScreen
import com.cynorra.areweokay.ui.wellbeing.CrisisScreen
import com.cynorra.areweokay.ui.wellbeing.JournalScreen
import com.cynorra.areweokay.ui.wellbeing.Overlay
import com.cynorra.areweokay.ui.psych.PsychHub
import com.cynorra.areweokay.data.PsychDeepLink
import com.cynorra.areweokay.ui.wellbeing.PrivacyAndRemindersCard
import com.cynorra.areweokay.ui.wellbeing.ReportDialog
import com.cynorra.areweokay.ui.wellbeing.ShareCard
import com.cynorra.areweokay.ui.wellbeing.WellbeingHub
import com.cynorra.areweokay.ui.insights.MoodCalendar
import com.cynorra.areweokay.data.Checkin
import com.cynorra.areweokay.data.Comment
import com.cynorra.areweokay.data.LocalDataRepository
import com.cynorra.areweokay.data.MoodState
import com.cynorra.areweokay.data.Post
import com.cynorra.areweokay.data.UserProfile
import com.cynorra.areweokay.theme.OkBeige
import com.cynorra.areweokay.theme.OkBlack
import com.cynorra.areweokay.theme.OkBorder
import com.cynorra.areweokay.theme.OkMuted
import com.cynorra.areweokay.theme.OkOrange
import com.cynorra.areweokay.theme.OkOrangeLight
import com.cynorra.areweokay.theme.OkOrangeShade
import com.cynorra.areweokay.theme.OkSurface
import com.cynorra.areweokay.theme.OkTeal
import com.cynorra.areweokay.theme.OkTealLight

@Composable
fun HomeScreen(
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    BackHandler(enabled = overlay != null) { overlay = null }
    // Shared psychologist profile link (https://<host>/p/<id>) opens the directory profile.
    LaunchedEffect(PsychDeepLink.pendingId) { if (PsychDeepLink.pendingId != null) overlay = Overlay.Psych }
    
    val navigationItems = listOf(
        Triple(stringResource(R.string.nav_checkin), Icons.Default.Check, 0),
        Triple(stringResource(R.string.nav_feed), Icons.Default.Home, 1),
        Triple(stringResource(R.string.nav_friends), Icons.Default.Person, 2),
        Triple(stringResource(R.string.nav_insights), Icons.Default.Star, 3),
        Triple(stringResource(R.string.nav_settings), Icons.Default.Settings, 4)
    )

    AccountTypeDialog(onPsychologist = { overlay = Overlay.Psych })

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = OkSurface,
                tonalElevation = 8.dp,
                modifier = Modifier.border(1.dp, OkBorder, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            ) {
                navigationItems.forEach { (label, icon, index) ->
                    val isSelected = selectedTab == index
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTab = index },
                        icon = { Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(24.dp)) },
                        label = { Text(text = label, fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OkOrange,
                            selectedTextColor = OkOrange,
                            indicatorColor = OkOrangeLight,
                            unselectedIconColor = OkMuted,
                            unselectedTextColor = OkMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OkBeige)
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.Start
                ) {
                    TextButton(onClick = { overlay = Overlay.Psych }) {
                        Text("🩺 " + stringResource(R.string.psy_entry), color = OkTeal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                if (selectedTab == 0) DailyMotivationCard()
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> CheckinTab(onOpen = { overlay = it })
                        1 -> FeedTab()
                        2 -> FriendsTab()
                        3 -> InsightsTab()
                        4 -> SettingsTab(onSignOut = onSignOut)
                    }
                }
            }
            when (overlay) {
                Overlay.Crisis -> CrisisScreen(onClose = { overlay = null }, onBreathe = { overlay = Overlay.Breathing })
                Overlay.Breathing -> BreathingScreen(onClose = { overlay = null })
                Overlay.Journal -> JournalScreen(onClose = { overlay = null })
                Overlay.Psych -> PsychHub(onClose = { overlay = null }, onCrisis = { overlay = Overlay.Crisis })
                null -> {}
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 1: CHECK-IN
// -------------------------------------------------------------
@Composable
fun CheckinTab(onOpen: (Overlay) -> Unit = {}) {
    val dataRepository = LocalDataRepository.current
    val coroutineScope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var level by remember { mutableStateOf<Int?>(null) }
    var emotions by remember { mutableStateOf(setOf<String>()) }
    var shareStreak by remember { mutableStateOf(0) }
    var note by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(true) }
    var checkinSuccess by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.home_title),
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = OkBlack
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_subtitle),
            fontSize = 15.sp,
            color = OkMuted
        )
        Spacer(modifier = Modifier.height(32.dp))

        if (checkinSuccess) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = OkSurface),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "🫂", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.home_recorded),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = OkBlack
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.home_thanks),
                        fontSize = 14.sp,
                        color = OkMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    LaunchedEffect(Unit) { shareStreak = dataRepository.getUserStats().streak }
                    Button(
                        onClick = {
                            val lv = level ?: 3
                            ShareCard.share(
                                ctx, lv,
                                emotions.mapNotNull { k -> emotionRes[k]?.let { ctx.getString(it) } },
                                shareStreak, dataRepository.getCurrentUserSync()?.id
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OkTeal),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("📤 " + stringResource(R.string.share_mood_card), fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            level = null
                            emotions = emptySet()
                            note = ""
                            checkinSuccess = false
                            errorMsg = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OkOrange),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(stringResource(R.string.home_new_checkin), fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Mood v2 selector: 5 levels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val moodNames = listOf(R.string.mood_1, R.string.mood_2, R.string.mood_3, R.string.mood_4, R.string.mood_5)
                (1..5).forEach { lv ->
                    val isSelected = level == lv
                    Column(
                        modifier = Modifier
                            .width(62.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) OkOrangeLight else OkSurface)
                            .border(1.dp, if (isSelected) OkOrange else OkBorder, RoundedCornerShape(18.dp))
                            .clickable { level = lv }
                            .padding(vertical = 10.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = MoodScale.emojis[lv - 1], fontSize = 28.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(moodNames[lv - 1]),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            color = if (isSelected) OkOrangeShade else OkBlack
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (level != null) {
                // Emotion labels (multi-select)
                Text(
                    text = stringResource(R.string.emotions_prompt),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = OkBlack,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                MoodScale.emotionKeys.chunked(3).forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowKeys.forEach { k ->
                            val on = k in emotions
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (on) OkOrangeLight else OkSurface)
                                    .border(1.dp, if (on) OkOrange else OkBorder, RoundedCornerShape(14.dp))
                                    .clickable { emotions = if (on) emotions - k else emotions + k }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(emotionRes.getValue(k)),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    color = if (on) OkOrangeShade else OkBlack
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = OkSurface),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stringResource(R.string.home_note_label),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = OkBlack
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            placeholder = { Text(stringResource(R.string.home_note_hint), color = OkMuted) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = OkOrange,
                                unfocusedBorderColor = OkBorder
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Share publicly row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isPublic = !isPublic }
                        ) {
                            Checkbox(
                                checked = isPublic,
                                onCheckedChange = { isPublic = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = OkOrange,
                                    uncheckedColor = OkBorder
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.home_share_public),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OkBlack
                                )
                                Text(
                                    text = stringResource(R.string.home_share_public_desc),
                                    fontSize = 12.sp,
                                    color = OkMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        if (errorMsg != null) {
                            Text(
                                text = errorMsg!!,
                                color = Color.Red,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    val result = dataRepository.createCheckin(level!!, emotions.toList(), note, isPublic)
                                    if (result.isSuccess) {
                                        checkinSuccess = true
                                    } else {
                                        errorMsg = result.exceptionOrNull()?.message ?: "Check-in failed"
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OkBlack),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(stringResource(R.string.home_complete_checkin), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        WellbeingHub(onOpen)
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private val emotionRes = mapOf(
    "calm" to R.string.emo_calm, "happy" to R.string.emo_happy, "grateful" to R.string.emo_grateful,
    "hopeful" to R.string.emo_hopeful, "energetic" to R.string.emo_energetic, "tired" to R.string.emo_tired,
    "anxious" to R.string.emo_anxious, "stressed" to R.string.emo_stressed, "sad" to R.string.emo_sad,
    "lonely" to R.string.emo_lonely, "angry" to R.string.emo_angry, "overwhelmed" to R.string.emo_overwhelmed
)

// -------------------------------------------------------------
// TAB 2: COMMUNITY FEED
// -------------------------------------------------------------
@Composable
fun FeedTab() {
    val dataRepository = LocalDataRepository.current
    val allPosts by dataRepository.feedPosts.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    // 0 all, 1 good, 2 bad, 3 unsure, 4 psychologists
    var filter by remember { mutableStateOf(0) }
    val posts = when (filter) {
        1 -> allPosts.filter { it.mood == MoodState.good }
        2 -> allPosts.filter { it.mood == MoodState.bad }
        3 -> allPosts.filter { it.mood == MoodState.unsure }
        4 -> allPosts.filter { it.verifiedPsychologist }
        else -> allPosts
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(OkSurface)
                .border(1.dp, OkBorder)
                .padding(vertical = 16.dp, horizontal = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.feed_title),
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = OkBlack
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                R.string.feed_filter_all, R.string.feed_filter_good, R.string.feed_filter_bad,
                R.string.feed_filter_unsure, R.string.feed_filter_psy
            ).forEachIndexed { i, res ->
                androidx.compose.material3.FilterChip(
                    selected = filter == i,
                    onClick = { filter = i },
                    label = { Text(stringResource(res), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        if (posts.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = "⛅", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.feed_empty_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = OkBlack
                )
                Text(
                    text = stringResource(R.string.feed_empty_body),
                    fontSize = 13.sp,
                    color = OkMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
            ) {
                items(posts) { post ->
                    FeedPostCard(
                        post = post,
                        onReactionClick = { reaction ->
                            coroutineScope.launch {
                                val active = post.userReactions.contains(reaction)
                                if (active) {
                                    dataRepository.removeReaction(post.id, reaction)
                                } else {
                                    dataRepository.addReaction(post.id, reaction)
                                }
                            }
                        },
                        onAddComment = { content ->
                            coroutineScope.launch {
                                dataRepository.addComment(post.id, content)
                            }
                        },
                        onReport = { reason -> coroutineScope.launch { dataRepository.reportContent("post", post.id, reason) } },
                        onBlock = { coroutineScope.launch { dataRepository.blockUser(post.user_id) } }
                    )
                }
            }
        }
    }
}

@Composable
fun FeedPostCard(
    post: Post,
    onReactionClick: (String) -> Unit,
    onAddComment: (String) -> Unit,
    onReport: (String) -> Unit = {},
    onBlock: () -> Unit = {}
) {
    var showReport by remember { mutableStateOf(false) }
    if (showReport) ReportDialog(onDismiss = { showReport = false }, onReport = onReport, onBlock = onBlock)
    var expandedComments by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = OkSurface),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(OkBeige),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = post.avatar_emoji, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.username + if (post.verifiedPsychologist) "  ✔ " + stringResource(R.string.psy_verified) else "",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (post.verifiedPsychologist) OkTeal else OkBlack
                    )
                    Text(
                        text = if (post.is_anonymous) "Shared Anonymously" else "Shared Profile",
                        fontSize = 11.sp,
                        color = OkMuted
                    )
                }
                
                // Mood Badge
                val moodDetails = when (post.mood) {
                    MoodState.good -> Triple("😎 Good", OkOrangeLight, OkOrangeShade)
                    MoodState.bad -> Triple("😔 Not Okay", OkTealLight, OkTeal)
                    else -> Triple("🤔 Unsure", OkBeige, OkMuted)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(moodDetails.second)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = moodDetails.first,
                        color = moodDetails.third,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = { showReport = true }) {
                    Text("⋯", fontSize = 20.sp, color = OkMuted, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Content
            Text(
                text = post.content,
                fontSize = 15.sp,
                color = OkBlack,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Reactions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val reactionsList = listOf(
                    Triple("hug", "🫂", post.reactions.hug),
                    Triple("feel_this", "💙", post.reactions.feel_this),
                    Triple("strength", "⚡", post.reactions.strength),
                    Triple("you_got_this", "🔥", post.reactions.you_got_this)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    reactionsList.forEach { (rType, emoji, count) ->
                        val isReacted = post.userReactions.contains(rType)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isReacted) OkOrangeLight else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (isReacted) OkOrange else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onReactionClick(rType) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = emoji, fontSize = 14.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = count.toString(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isReacted) OkOrangeShade else OkMuted
                            )
                        }
                    }
                }

                // Comment Toggle Button
                Row(
                    modifier = Modifier
                        .clickable { expandedComments = !expandedComments }
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${post.comments.size} Comments",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = OkMuted
                    )
                    Text(
                        text = if (expandedComments) " ▲" else " ▼",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = OkMuted
                    )
                }
            }

            // Expanded Comments Section
            if (expandedComments) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(OkBorder)
                )
                Spacer(modifier = Modifier.height(12.dp))

                // List comments
                if (post.comments.isEmpty()) {
                    Text(
                        text = stringResource(R.string.comments_empty),
                        fontSize = 13.sp,
                        color = OkMuted,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    post.comments.forEach { comment ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(text = comment.avatar_emoji, fontSize = 18.sp, modifier = Modifier.padding(top = 2.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = comment.username,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = OkBlack
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = relativeTimeLabel(comment.created_at),
                                        fontSize = 10.sp,
                                        color = OkMuted
                                    )
                                }
                                Text(
                                    text = comment.content,
                                    fontSize = 13.sp,
                                    color = OkBlack,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Add comment row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text(stringResource(R.string.comment_hint), fontSize = 13.sp, color = OkMuted) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (commentText.isNotEmpty()) {
                                    onAddComment(commentText)
                                    commentText = ""
                                }
                                focusManager.clearFocus()
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OkOrange,
                            unfocusedBorderColor = OkBorder
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OkBlack)
                            .clickable {
                                if (commentText.isNotEmpty()) {
                                    onAddComment(commentText)
                                    commentText = ""
                                }
                                focusManager.clearFocus()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = stringResource(R.string.action_send),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 3: FRIENDS
// -------------------------------------------------------------
@Composable
fun FriendsTab() {
    val dataRepository = LocalDataRepository.current
    val coroutineScope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf(emptyList<UserProfile>()) }
    var friendRequests by remember { mutableStateOf<List<com.cynorra.areweokay.data.FriendRequestItem>>(emptyList()) }
    var friendsWithMoods by remember { mutableStateOf<List<com.cynorra.areweokay.data.FriendWithMood>>(emptyList()) }

    // Search query update
    val performSearch = { query: String ->
        coroutineScope.launch {
            searchResults = if (query.isEmpty()) emptyList() else dataRepository.searchUsers(query)
        }
    }

    val refreshLists = {
        coroutineScope.launch {
            friendRequests = dataRepository.getFriendRequests()
            friendsWithMoods = dataRepository.getFriendsWithMoods()
            if (searchQuery.isNotEmpty()) {
                performSearch(searchQuery)
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshLists()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_friends),
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = OkBlack
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Search card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = OkSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        performSearch(it)
                    },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = stringResource(R.string.action_search), tint = OkMuted) },
                    placeholder = { Text(stringResource(R.string.friends_search_hint), color = OkMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OkOrange,
                        unfocusedBorderColor = OkBorder
                    )
                )

                if (searchResults.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.friends_search_results),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = OkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    searchResults.forEach { resultUser ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(OkBeige),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = resultUser.avatar_emoji, fontSize = 16.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = resultUser.username,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = OkBlack
                                )
                            }

                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        if (dataRepository.sendFriendRequest(resultUser.id)) {
                                            refreshLists()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = OkOrange),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(stringResource(R.string.friends_add), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Incoming Friend Requests
        if (friendRequests.isNotEmpty()) {
            Text(
                text = stringResource(R.string.friends_pending),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = OkBlack
            )
            Spacer(modifier = Modifier.height(8.dp))
            friendRequests.forEach { req ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = OkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = req.user.avatar_emoji, fontSize = 24.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = req.user.username,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = OkBlack
                            )
                        }

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    if (dataRepository.acceptFriendRequest(req.id)) {
                                        refreshLists()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = OkBlack),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(stringResource(R.string.friends_accept), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Friends List
        Text(
            text = stringResource(R.string.friends_circle),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = OkBlack
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (friendsWithMoods.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = OkSurface),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "🤝", fontSize = 36.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.friends_circle_empty_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OkBlack
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.friends_circle_empty_body),
                        fontSize = 12.sp,
                        color = OkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            friendsWithMoods.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = OkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(OkBeige),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = item.user.avatar_emoji, fontSize = 18.sp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item.user.username,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = OkBlack
                              )
                        }

                        // Friend's mood indicator
                        if (item.lastCheckin != null) {
                            val (badgeLabel, badgeBg, badgeColor) = when (item.lastCheckin.mood) {
                                MoodState.good -> Triple("😎 Good", OkOrangeLight, OkOrangeShade)
                                MoodState.bad -> Triple("😔 Not Okay", OkTealLight, OkTeal)
                                else -> Triple("🤔 Unsure", OkBeige, OkMuted)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(badgeBg)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    color = badgeColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.insights_no_checkin),
                                color = OkMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 4: INSIGHTS
// -------------------------------------------------------------
@Composable
fun InsightsTab() {
    val dataRepository = LocalDataRepository.current
    var stats by remember { mutableStateOf(com.cynorra.areweokay.data.UserStats(0, 0, com.cynorra.areweokay.data.MoodCounts(0,0,0))) }
    var weeklyMoods by remember { mutableStateOf<List<com.cynorra.areweokay.data.WeeklyMood>>(emptyList()) }

    LaunchedEffect(Unit) {
        stats = dataRepository.getUserStats()
        weeklyMoods = dataRepository.getWeeklyMoods()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_insights),
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = OkBlack
        )
        Spacer(modifier = Modifier.height(16.dp))

        MoodCalendar()
        Spacer(modifier = Modifier.height(20.dp))

        // Streak & Support Cards Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = OkSurface),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "🔥", fontSize = 36.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.insights_days, stats.streak),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OkBlack
                    )
                    Text(
                        text = stringResource(R.string.insights_daily_streak),
                        fontSize = 12.sp,
                        color = OkMuted
                    )
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = OkSurface),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "🫂", fontSize = 36.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.insights_times, stats.supportGiven),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = OkBlack
                    )
                    Text(
                        text = stringResource(R.string.insights_support_given),
                        fontSize = 12.sp,
                        color = OkMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Weekly Mood History Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = OkSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.insights_weekly_history),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = OkBlack
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weeklyMoods.forEach { item ->
                        val emoji = when (item.mood) {
                            MoodState.good -> "😎"
                            MoodState.bad -> "😔"
                            MoodState.unsure -> "🤔"
                            else -> "⚪"
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(OkBeige),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = emoji, fontSize = 16.sp)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.day,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = OkMuted
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Mood Distribution Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = OkSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.insights_mood_distribution),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = OkBlack
                )
                Spacer(modifier = Modifier.height(16.dp))

                val total = (stats.moodCounts.good + stats.moodCounts.bad + stats.moodCounts.unsure).coerceAtLeast(1)
                
                // Good Row
                MoodDistributionRow(
                    label = "😎 " + stringResource(R.string.mood_4),
                    count = stats.moodCounts.good,
                    percentage = stats.moodCounts.good.toFloat() / total.toFloat(),
                    color = OkOrange
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Bad Row
                MoodDistributionRow(
                    label = "😔 " + stringResource(R.string.mood_2),
                    count = stats.moodCounts.bad,
                    percentage = stats.moodCounts.bad.toFloat() / total.toFloat(),
                    color = OkTeal
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Unsure Row
                MoodDistributionRow(
                    label = "🤔 " + stringResource(R.string.mood_not_sure),
                    count = stats.moodCounts.unsure,
                    percentage = stats.moodCounts.unsure.toFloat() / total.toFloat(),
                    color = OkMuted
                )
            }
        }
    }
}

@Composable
fun MoodDistributionRow(
    label: String,
    count: Int,
    percentage: Float,
    color: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OkBlack)
            Text(text = stringResource(R.string.insights_count, count, (percentage * 100).toInt()), fontSize = 12.sp, color = OkMuted)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = percentage,
            color = color,
            trackColor = OkBeige,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

// -------------------------------------------------------------
// TAB 5: SETTINGS & PROFILE
// -------------------------------------------------------------
@Composable
fun SettingsTab(
    onSignOut: () -> Unit
) {
    val dataRepository = LocalDataRepository.current
    val currentUser by dataRepository.currentUser.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var username by remember { mutableStateOf(currentUser?.username ?: "") }
    var selectedEmoji by remember { mutableStateOf(currentUser?.avatar_emoji ?: "🌙") }
    var updateSuccess by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val emojis = listOf("🌙", "😎", "😔", "🤔", "💻", "🎓", "⛵", "🌱", "🍕", "🐱", "🐶", "🦊")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_settings),
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = OkBlack
        )
        Spacer(modifier = Modifier.height(20.dp))

        // Profile details card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = OkSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.settings_edit_profile),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = OkBlack
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (updateSuccess) {
                    Text(
                        text = stringResource(R.string.settings_profile_updated),
                        color = Color(0xFF2E7D32),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = Color.Red,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        updateSuccess = false
                        errorMsg = null
                    },
                    label = { Text(stringResource(R.string.settings_username)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OkOrange,
                        unfocusedBorderColor = OkBorder
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Avatar emoji picker
                Text(
                    text = stringResource(R.string.settings_choose_avatar),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OkBlack
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            emojis.take(6).forEach { emoji ->
                                val isSelected = selectedEmoji == emoji
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) OkOrangeLight else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isSelected) OkOrange else OkBorder,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedEmoji = emoji
                                            updateSuccess = false
                                        }
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 18.sp)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            emojis.drop(6).take(6).forEach { emoji ->
                                val isSelected = selectedEmoji == emoji
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) OkOrangeLight else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isSelected) OkOrange else OkBorder,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedEmoji = emoji
                                            updateSuccess = false
                                        }
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                SocialHandlesEditor()

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (username.isEmpty()) {
                            errorMsg = "Username cannot be empty."
                            return@Button
                        }
                        coroutineScope.launch {
                            val result = dataRepository.updateProfile(username, selectedEmoji)
                            if (result.isSuccess) {
                                updateSuccess = true
                            } else {
                                errorMsg = result.exceptionOrNull()?.message ?: "Update failed."
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OkBlack),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.settings_save), fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        PrivacyAndRemindersCard(onAccountDeleted = onSignOut)

        Spacer(modifier = Modifier.height(24.dp))

        // Sign Out Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = OkSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.settings_sign_out),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = OkBlack
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_sign_out_desc),
                    fontSize = 13.sp,
                    color = OkMuted
                )
                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        dataRepository.signOut()
                        onSignOut()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.settings_sign_out), fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

/** Real, localized "5 minutes ago" label from a Supabase timestamptz; empty if it cannot be parsed. */
private fun relativeTimeLabel(iso: String): String {
    val millis = runCatching { java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrNull() ?: return ""
    return android.text.format.DateUtils.getRelativeTimeSpanString(
        millis, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS
    ).toString()
}

// -------------------------------------------------------------
// Daily motivation + account type (first run)
// -------------------------------------------------------------
@Composable
private fun DailyMotivationCard() {
    val ctx = LocalContext.current
    val messages = androidx.compose.ui.res.stringArrayResource(R.array.daily_motivation)
    val day = remember { java.time.LocalDate.now().toEpochDay().toInt() }
    val message = messages[Math.floorMod(day, messages.size)]
    val title = stringResource(R.string.motivation_title)
    val shareLabel = stringResource(R.string.motivation_share)
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = OkSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, OkBorder)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = OkOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(message, color = OkBlack, fontSize = 14.sp)
            }
            TextButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, message)
                }
                ctx.startActivity(android.content.Intent.createChooser(send, shareLabel))
            }) { Text(shareLabel, color = OkTeal, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun AccountTypeDialog(onPsychologist: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("ok_ui", android.content.Context.MODE_PRIVATE) }
    var show by remember { mutableStateOf(!prefs.getBoolean("account_type_chosen", false)) }
    if (!show) return
    fun choose(psy: Boolean) {
        prefs.edit().putBoolean("account_type_chosen", true).apply()
        show = false
        if (psy) onPsychologist()
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { choose(false) },
        title = { Text(stringResource(R.string.acct_title), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.acct_desc)) },
        confirmButton = { TextButton(onClick = { choose(false) }) { Text(stringResource(R.string.acct_me), color = OkOrange, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { choose(true) }) { Text(stringResource(R.string.acct_psy), color = OkTeal, fontWeight = FontWeight.Bold) } }
    )
}

// Optional social handles. Stored on the device and synced best-effort once the
// users table has the columns (supabase/p2_social_handles.sql).
@Composable
private fun SocialHandlesEditor() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("ok_ui", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val repo = LocalDataRepository.current
    val keys = listOf("instagram" to R.string.social_instagram, "tiktok" to R.string.social_tiktok, "x_handle" to R.string.social_x, "website" to R.string.social_website)
    val values = remember { androidx.compose.runtime.mutableStateMapOf<String, String>().also { m -> keys.forEach { (k, _) -> m[k] = prefs.getString("social_$k", "") ?: "" } } }
    Text(stringResource(R.string.social_title), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = OkBlack)
    Spacer(Modifier.height(6.dp))
    keys.forEach { (k, label) ->
        androidx.compose.material3.OutlinedTextField(
            value = values[k] ?: "",
            onValueChange = { v ->
                val clean = v.trim().take(60).filter { it.isLetterOrDigit() || it in "._-:/@" }
                values[k] = clean
                prefs.edit().putString("social_$k", clean).apply()
                val uid = repo.getCurrentUserSync()?.id
                if (uid != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        com.cynorra.areweokay.data.SupabaseApi.patch("/users?id=eq.$uid", "{\"$k\":\"$clean\"}")
                    }
                }
            },
            label = { Text(stringResource(label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
        )
    }
}
