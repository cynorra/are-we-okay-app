package com.cynorra.areweokay.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.IOException

val LocalDataRepository = staticCompositionLocalOf<DataRepository> {
    error("No DataRepository provided")
}

interface DataRepository {
    val currentUser: StateFlow<UserProfile?>
    val feedPosts: StateFlow<List<Post>>
    fun getCurrentUserSync(): UserProfile?
    suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile>
    fun signOut()
    suspend fun updateProfile(username: String, avatarEmoji: String): Result<UserProfile>
    
    /** Mood v2: [level] 1..5, [emotions] keys from [MoodScale.emotionKeys]. Legacy `mood` column is derived. */
    suspend fun createCheckin(level: Int, emotions: List<String>, note: String, isPublic: Boolean): Result<Checkin>
    val local: LocalStore
    /** Records explicit consent (sensitive health data) locally and, best effort, on the user row. */
    suspend fun recordConsent()
    /** Deletes server data (RPC delete_my_account) and all local data. */
    suspend fun deleteAccount(): Result<Unit>
    suspend fun reportContent(targetType: String, targetId: String, reason: String): Boolean
    suspend fun blockUser(userId: String): Boolean
    fun checkinCount(): Int
    fun lastCheckin(): Checkin?
    fun setPendingInviter(inviterId: String?)
    fun getFeedPosts(): List<Post>
    suspend fun addReaction(postId: String, reactionType: String): Boolean
    suspend fun removeReaction(postId: String, reactionType: String): Boolean
    suspend fun addComment(postId: String, content: String): Comment?
    
    suspend fun searchUsers(query: String): List<UserProfile>
    suspend fun sendFriendRequest(targetUserId: String): Boolean
    suspend fun getFriendRequests(): List<FriendRequestItem>
    suspend fun acceptFriendRequest(requestId: String): Boolean
    suspend fun getFriendsWithMoods(): List<FriendWithMood>
    
    suspend fun getUserStats(): UserStats
    fun getWeeklyMoods(): List<WeeklyMood>
    /** Latest mood level (1..5) per local calendar day, keyed "yyyy-MM-dd". */
    fun moodByDay(): Map<String, Int>
}

class DefaultDataRepository(context: Context) : DataRepository {
    private val prefs: SharedPreferences = context.getSharedPreferences("AreWeOkayPrefs", Context.MODE_PRIVATE)
    private val json = SupabaseApi.json

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _feedPosts = MutableStateFlow<List<Post>>(emptyList())
    override val feedPosts: StateFlow<List<Post>> = _feedPosts.asStateFlow()

    private val _userCheckins = MutableStateFlow<List<Checkin>>(emptyList())
    private val _friendships = MutableStateFlow<List<Friendship>>(emptyList())

    override val local = LocalStore(context)
    private val blockedIds = MutableStateFlow<Set<String>>(emptySet())

    private val repositoryScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var refreshJob: kotlinx.coroutines.Job? = null

    init {
        // Cached profile is only used for instant UI while the real session is restored below;
        // it's discarded if the refresh token is missing or no longer valid.
        val sessionStr = prefs.getString("ok_session", null)
        if (sessionStr != null) {
            try {
                _currentUser.value = json.decodeFromString<UserProfile>(sessionStr)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val storedRefreshToken = prefs.getString("refresh_token", null)
        if (storedRefreshToken != null) {
            repositoryScope.launch {
                try {
                    val session = applySession(SupabaseApi.refreshSession(storedRefreshToken))
                    val userRaw = SupabaseApi.get("/users?id=eq.${session.user.id}")
                    val profile = json.decodeFromString<List<UserProfile>>(userRaw).firstOrNull()
                    if (profile != null) {
                        prefs.edit().putString("ok_session", json.encodeToString(profile)).apply()
                        _currentUser.value = profile
                        fetchUserCheckins(profile.id)
                        fetchFriendships(profile.id)
                        registerReferralIfAny(profile.id)
                    } else {
                        clearSessionState()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    clearSessionState()
                }
                refreshFeed()
            }
        } else {
            // No refresh token means we can't restore a real session (e.g. upgrading from an
            // older build) - drop the stale cached profile rather than showing a logged-in UI
            // that has no working session behind it.
            if (sessionStr != null) clearSessionState()
            refreshFeed()
        }
    }

    // Stores the new access token in memory and the refresh token on disk, and schedules a
    // silent renewal shortly before the access token expires (default lifetime is 1 hour).
    private fun applySession(sessionJson: String): AuthSessionResponse {
        val session = json.decodeFromString<AuthSessionResponse>(sessionJson)
        SupabaseApi.setSession(session.access_token)
        prefs.edit().putString("refresh_token", session.refresh_token).apply()
        scheduleTokenRefresh(session.refresh_token, session.expires_in)
        return session
    }

    private fun scheduleTokenRefresh(refreshToken: String, expiresInSeconds: Long) {
        refreshJob?.cancel()
        refreshJob = repositoryScope.launch {
            delay((expiresInSeconds - 60).coerceAtLeast(30) * 1000)
            try {
                applySession(SupabaseApi.refreshSession(refreshToken))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun clearSessionState() {
        prefs.edit().remove("ok_session").remove("refresh_token").apply()
        SupabaseApi.setSession(null)
        refreshJob?.cancel()
        _currentUser.value = null
        _userCheckins.value = emptyList()
        _friendships.value = emptyList()
        blockedIds.value = emptySet()
    }

    private fun getIsoString(date: java.util.Date = java.util.Date()): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(date)
    }

    private fun parseIsoString(iso: String): java.util.Date? {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return try {
            sdf.parse(iso)
        } catch (e: Exception) {
            try {
                val fallbackSdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
                fallbackSdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                fallbackSdf.parse(iso)
            } catch (ex: Exception) {
                null
            }
        }
    }

    private fun refreshFeed() {
        repositoryScope.launch {
            try {
                // Fetch approved posts and relations
                val rawJson = SupabaseApi.get(
                    "/posts?select=*,users:user_id(username,avatar_emoji),reactions(type,user_id)," +
                        "comments(id,user_id,content,created_at,users:user_id(username,avatar_emoji))" +
                        "&deleted_at=is.null&status=eq.approved&order=created_at.desc"
                )
                val me = _currentUser.value
                if (me != null) {
                    try {
                        val b = SupabaseApi.get("/blocks?blocker_id=eq.${me.id}&select=blocked_id")
                        blockedIds.value = json.decodeFromString<List<BlockRow>>(b).map { it.blocked_id }.toSet()
                    } catch (e: Exception) { /* blocks table may not exist yet */ }
                }
                val blocked = blockedIds.value
                val verifiedPsy = if (me != null) PsychRepo.verifiedIds() else emptySet()
                val supabasePosts = json.decodeFromString<List<SupabasePostResponse>>(rawJson)
                    .filter { it.user_id !in blocked }

                val mappedPosts = supabasePosts.map { sp ->
                    val reactionGroups = sp.reactions.groupBy { it.type }
                    val rc = ReactionCounts(
                        hug = reactionGroups["hug"]?.size ?: 0,
                        feel_this = reactionGroups["feel_this"]?.size ?: 0,
                        strength = reactionGroups["strength"]?.size ?: 0,
                        you_got_this = reactionGroups["you_got_this"]?.size ?: 0
                    )
                    val myReactions = _currentUser.value?.let { user ->
                        sp.reactions.filter { it.user_id == user.id }.map { it.type }
                    } ?: emptyList()

                    Post(
                        id = sp.id,
                        user_id = sp.user_id,
                        username = if (sp.is_anonymous) "Anonymous" else (sp.users?.username ?: "User"),
                        avatar_emoji = if (sp.is_anonymous) "🌙" else (sp.users?.avatar_emoji ?: "👤"),
                        checkin_id = sp.checkin_id,
                        content = sp.content,
                        mood = sp.mood,
                        is_anonymous = sp.is_anonymous,
                        verifiedPsychologist = !sp.is_anonymous && sp.user_id in verifiedPsy,
                        created_at = sp.created_at,
                        reactions = rc,
                        userReactions = myReactions,
                        comments = sp.comments.filter { it.user_id !in blocked }.map { c ->
                            Comment(
                                id = c.id,
                                post_id = sp.id,
                                user_id = c.user_id,
                                username = c.users?.username ?: "User",
                                avatar_emoji = c.users?.avatar_emoji ?: "👤",
                                content = c.content,
                                created_at = c.created_at
                            )
                        }
                    )
                }
                _feedPosts.value = mappedPosts
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun fetchUserCheckins(userId: String) {
        try {
            val rawJson = SupabaseApi.get("/checkins?user_id=eq.$userId&order=created_at.desc")
            val checkins = json.decodeFromString<List<Checkin>>(rawJson)
            _userCheckins.value = checkins
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private suspend fun fetchFriendships(userId: String) {
        try {
            val rawJson = SupabaseApi.get("/friendships?or=(requester_id.eq.$userId,addressee_id.eq.$userId)")
            val friendships = json.decodeFromString<List<Friendship>>(rawJson)
            _friendships.value = friendships
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getCurrentUserSync(): UserProfile? {
        return _currentUser.value
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile> {
        return withContext(Dispatchers.IO) {
            try {
                val session = applySession(SupabaseApi.signInWithIdToken(idToken))
                val uid = session.user.id

                val existingRaw = SupabaseApi.get("/users?id=eq.$uid")
                val existing = json.decodeFromString<List<UserProfile>>(existingRaw).firstOrNull()

                val profile = existing ?: run {
                    val emailPrefix = (session.user.email?.substringBefore("@") ?: "user")
                        .replace(Regex("[^a-zA-Z0-9_]"), "_")
                        .ifBlank { "user" }

                    var created: UserProfile? = null
                    var attempt = 0
                    while (created == null && attempt < 5) {
                        val candidateUsername = if (attempt == 0) emailPrefix else "$emailPrefix${(1000..9999).random()}"
                        val candidate = UserProfile(
                            id = uid,
                            email = session.user.email,
                            username = candidateUsername,
                            avatar_emoji = "😎",
                            role = "user",
                            created_at = getIsoString()
                        )
                        try {
                            SupabaseApi.post("/users", json.encodeToString(candidate))
                            created = candidate
                        } catch (e: IOException) {
                            attempt++
                        }
                    }
                    created ?: return@withContext Result.failure(Exception("Could not create the profile."))
                }

                prefs.edit().putString("ok_session", json.encodeToString(profile)).apply()
                _currentUser.value = profile
                fetchUserCheckins(profile.id)
                fetchFriendships(profile.id)
                registerReferralIfAny(profile.id)
                refreshFeed()

                Result.success(profile)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override fun signOut() {
        clearSessionState()
        refreshFeed()
    }

    override suspend fun updateProfile(username: String, avatarEmoji: String): Result<UserProfile> {
        val current = _currentUser.value ?: return Result.failure(Exception("You must be logged in"))
        return withContext(Dispatchers.IO) {
            try {
                // Check if username is taken
                val checkUsernameRaw = SupabaseApi.get("/users?username=eq.$username&id=neq.${current.id}")
                val existingUsernames = json.decodeFromString<List<UserProfile>>(checkUsernameRaw)
                if (existingUsernames.isNotEmpty()) {
                    return@withContext Result.failure(Exception("Username already taken."))
                }

                val updated = current.copy(username = username, avatar_emoji = avatarEmoji)
                val body = "{\"username\":\"$username\", \"avatar_emoji\":\"$avatarEmoji\"}"
                SupabaseApi.patch("/users?id=eq.${current.id}", body)

                prefs.edit().putString("ok_session", json.encodeToString(updated)).apply()
                _currentUser.value = updated
                refreshFeed()

                Result.success(updated)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun createCheckin(level: Int, emotions: List<String>, note: String, isPublic: Boolean): Result<Checkin> {
        val current = _currentUser.value ?: return Result.failure(Exception("You must be logged in to check in"))
        val lvl = level.coerceIn(1, 5)
        val mood = MoodScale.toLegacy(lvl)
        return withContext(Dispatchers.IO) {
            try {
                val checkinId = UUID.randomUUID().toString()
                val newCheckin = Checkin(
                    id = checkinId,
                    user_id = current.id,
                    mood = mood,
                    note = note.takeIf { it.isNotEmpty() },
                    is_public = isPublic,
                    created_at = getIsoString(),
                    mood_level = lvl,
                    emotions = emotions
                )

                fun payload(v2: Boolean) = buildJsonObject {
                    put("id", checkinId)
                    put("user_id", current.id)
                    put("mood", mood.toString())
                    put("note", newCheckin.note)
                    put("is_public", isPublic)
                    put("created_at", newCheckin.created_at)
                    if (v2) {
                        put("mood_level", lvl)
                        put("emotions", kotlinx.serialization.json.JsonArray(emotions.map { kotlinx.serialization.json.JsonPrimitive(it) }))
                    }
                }.toString()
                try {
                    SupabaseApi.post("/checkins", payload(true))
                } catch (e: IOException) {
                    // Backend migration (mood_level/emotions columns) not applied yet: fall back to a legacy row.
                    SupabaseApi.post("/checkins", payload(false))
                }

                if (isPublic && note.isNotEmpty()) {
                    val postJson = buildJsonObject {
                        put("id", UUID.randomUUID().toString())
                        put("user_id", current.id)
                        put("checkin_id", checkinId)
                        put("content", note)
                        put("mood", mood.toString())
                        put("is_anonymous", true)
                        put("status", "approved")
                    }.toString()
                    SupabaseApi.post("/posts", postJson)
                }

                local.lastCheckinDay = LocalStore.today()
                fetchUserCheckins(current.id)
                refreshFeed()

                Result.success(newCheckin)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override fun checkinCount(): Int = _userCheckins.value.size
    override fun lastCheckin(): Checkin? = _userCheckins.value.firstOrNull()

    override fun setPendingInviter(inviterId: String?) {
        local.pendingInviterId = inviterId
        _currentUser.value?.let { u -> repositoryScope.launch { registerReferralIfAny(u.id) } }
    }

    private suspend fun registerReferralIfAny(myId: String) {
        val inviter = local.pendingInviterId ?: return
        if (inviter == myId) { local.pendingInviterId = null; return }
        try {
            val body = buildJsonObject {
                put("inviter_id", inviter); put("invitee_id", myId); put("source", "mood_card")
            }.toString()
            withContext(Dispatchers.IO) { SupabaseApi.post("/referrals", body) }
            local.pendingInviterId = null
        } catch (e: Exception) {
            // Keep it pending (offline / table missing). A duplicate (409) means already counted.
            if (e.message?.contains("409") == true) local.pendingInviterId = null
        }
    }

    override suspend fun recordConsent() {
        local.consentVersion = LocalStore.CURRENT_CONSENT_VERSION
        val me = _currentUser.value ?: return
        withContext(Dispatchers.IO) {
            try {
                val body = buildJsonObject {
                    put("consent_version", LocalStore.CURRENT_CONSENT_VERSION)
                    put("consent_at", getIsoString())
                }.toString()
                SupabaseApi.patch("/users?id=eq.${me.id}", body)
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    override suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // SECURITY DEFINER function from supabase/p0_migration.sql: removes the user's rows and the auth user.
            // Storage files are not covered by the database function, so remove them first while signed in.
            _currentUser.value?.let { SupabaseApi.deleteFolder("verification-docs", it.id) }
            SupabaseApi.post("/rpc/delete_my_account", "{}")
            local.wipeAll()
            prefs.edit().clear().apply()
            clearSessionState()
            refreshFeed()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun reportContent(targetType: String, targetId: String, reason: String): Boolean {
        val me = _currentUser.value ?: return false
        return withContext(Dispatchers.IO) {
            try {
                val body = buildJsonObject {
                    put("reporter_id", me.id); put("target_type", targetType)
                    put("target_id", targetId); put("reason", reason)
                }.toString()
                SupabaseApi.post("/reports", body)
                true
            } catch (e: Exception) { false }
        }
    }

    override suspend fun blockUser(userId: String): Boolean {
        val me = _currentUser.value ?: return false
        if (userId == me.id) return false
        return withContext(Dispatchers.IO) {
            try {
                SupabaseApi.post("/blocks", buildJsonObject { put("blocker_id", me.id); put("blocked_id", userId) }.toString())
                blockedIds.value = blockedIds.value + userId
                _feedPosts.value = _feedPosts.value.filter { it.user_id != userId }
                true
            } catch (e: Exception) { false }
        }
    }

    override fun getFeedPosts(): List<Post> {
        return _feedPosts.value
    }

    override suspend fun addReaction(postId: String, reactionType: String): Boolean {
        val current = _currentUser.value ?: return false
        return withContext(Dispatchers.IO) {
            try {
                val body = mapOf(
                    "post_id" to postId,
                    "user_id" to current.id,
                    "type" to reactionType
                )
                SupabaseApi.post("/reactions", json.encodeToString(body))
                refreshFeed()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    override suspend fun removeReaction(postId: String, reactionType: String): Boolean {
        val current = _currentUser.value ?: return false
        return withContext(Dispatchers.IO) {
            try {
                SupabaseApi.delete("/reactions?post_id=eq.$postId&user_id=eq.${current.id}&type=eq.$reactionType")
                refreshFeed()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    override suspend fun addComment(postId: String, content: String): Comment? {
        val current = _currentUser.value ?: return null
        return withContext(Dispatchers.IO) {
            try {
                val body = mapOf(
                    "post_id" to postId,
                    "user_id" to current.id,
                    "content" to content
                )
                SupabaseApi.post("/comments", json.encodeToString(body))
                refreshFeed()
                Comment(
                    id = UUID.randomUUID().toString(),
                    post_id = postId,
                    user_id = current.id,
                    username = current.username,
                    avatar_emoji = current.avatar_emoji,
                    content = content,
                    created_at = getIsoString()
                )
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    override suspend fun searchUsers(query: String): List<UserProfile> {
        val current = _currentUser.value ?: return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                val rawJson = SupabaseApi.get("/users?username=ilike.*$query*&id=neq.${current.id}")
                json.decodeFromString<List<UserProfile>>(rawJson)
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    override suspend fun sendFriendRequest(targetUserId: String): Boolean {
        val current = _currentUser.value ?: return false
        return withContext(Dispatchers.IO) {
            try {
                val body = mapOf(
                    "requester_id" to current.id,
                    "addressee_id" to targetUserId,
                    "status" to "pending"
                )
                SupabaseApi.post("/friendships", json.encodeToString(body))
                fetchFriendships(current.id)
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    override suspend fun getFriendRequests(): List<FriendRequestItem> {
        val current = _currentUser.value ?: return emptyList()
        return withContext(Dispatchers.IO) {
            try {
                val rawJson = SupabaseApi.get("/friendships?addressee_id=eq.${current.id}&status=eq.pending&select=*,requester:requester_id(*)")
                val friendships = json.decodeFromString<List<FriendshipWithRequester>>(rawJson)
                friendships.map { FriendRequestItem(id = it.id, user = it.requester) }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    override suspend fun acceptFriendRequest(requestId: String): Boolean {
        val current = _currentUser.value ?: return false
        return withContext(Dispatchers.IO) {
            try {
                SupabaseApi.patch("/friendships?id=eq.$requestId", "{\"status\":\"accepted\"}")
                fetchFriendships(current.id)
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    override suspend fun getFriendsWithMoods(): List<FriendWithMood> {
        val current = _currentUser.value ?: return emptyList()
        val acceptedFriendships = _friendships.value.filter { it.status == "accepted" }
        if (acceptedFriendships.isEmpty()) return emptyList()

        val friendIds = acceptedFriendships.map {
            if (it.requester_id == current.id) it.addressee_id else it.requester_id
        }

        return withContext(Dispatchers.IO) {
            try {
                val idsString = friendIds.joinToString(",") { it }
                val rawUsersJson = SupabaseApi.get("/users?id=in.($idsString)")
                val friendsProfiles = json.decodeFromString<List<UserProfile>>(rawUsersJson)

                val oneDayAgo = getIsoString(java.util.Date(System.currentTimeMillis() - 24 * 60 * 60 * 1000))
                val rawCheckinsJson = SupabaseApi.get("/checkins?user_id=in.($idsString)&created_at=gt.$oneDayAgo&order=created_at.desc")
                val checkins = json.decodeFromString<List<Checkin>>(rawCheckinsJson)

                friendsProfiles.map { friend ->
                    val latestCheckin = checkins.find { it.user_id == friend.id }
                    FriendWithMood(user = friend, lastCheckin = latestCheckin)
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    override suspend fun getUserStats(): UserStats {
        val current = _currentUser.value ?: return UserStats(0, 0, MoodCounts())
        val checkins = _userCheckins.value
        
        val streak = calculateStreak(checkins)

        val supportGiven = withContext(Dispatchers.IO) {
            try {
                val rawJson = SupabaseApi.get("/reactions?user_id=eq.${current.id}&select=count")
                val countList = json.decodeFromString<List<CountResponse>>(rawJson)
                countList.firstOrNull()?.count ?: 0
            } catch (e: Exception) {
                0
            }
        }

        var good = 0
        var bad = 0
        var unsure = 0
        checkins.forEach { c ->
            when (c.mood) {
                MoodState.good -> good++
                MoodState.bad -> bad++
                MoodState.unsure -> unsure++
            }
        }

        return UserStats(
            streak = streak,
            supportGiven = supportGiven,
            moodCounts = MoodCounts(good, bad, unsure)
        )
    }

    private fun calculateStreak(checkins: List<Checkin>): Int {
        if (checkins.isEmpty()) return 0

        val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        format.timeZone = java.util.TimeZone.getTimeZone("UTC")

        val uniqueDates = checkins.mapNotNull {
            val d = parseIsoString(it.created_at) ?: return@mapNotNull null
            format.format(d)
        }.toSet()

        val todayCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        val todayStr = format.format(todayCal.time)

        val yesterdayCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        yesterdayCal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val yesterdayStr = format.format(yesterdayCal.time)

        if (!uniqueDates.contains(todayStr) && !uniqueDates.contains(yesterdayStr)) {
            return 0
        }

        var currentCal = if (uniqueDates.contains(todayStr)) todayCal else yesterdayCal
        var streak = 0

        while (true) {
            val dateStr = format.format(currentCal.time)
            if (uniqueDates.contains(dateStr)) {
                streak++
                currentCal.add(java.util.Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }

        return streak
    }

    override fun moodByDay(): Map<String, Int> {
        val local = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val result = LinkedHashMap<String, Int>()
        // Newest first, so the first value seen for a day is the latest one.
        _userCheckins.value.forEach { c ->
            val d = parseIsoString(c.created_at) ?: return@forEach
            val key = local.format(d)
            if (key !in result) result[key] = c.level
        }
        return result
    }

    override fun getWeeklyMoods(): List<WeeklyMood> {
        val current = _currentUser.value ?: return emptyList()
        val checkins = _userCheckins.value

        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")

        val dayNames = java.text.DateFormatSymbols.getInstance().shortWeekdays.drop(1) // index 0 = Sunday
        val result = mutableListOf<WeeklyMood>()

        for (i in 6 downTo 0) {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.add(java.util.Calendar.DAY_OF_YEAR, -i)
            val dateStr = sdf.format(cal.time)

            val dayCheckin = checkins.find {
                val d = parseIsoString(it.created_at)
                d != null && sdf.format(d) == dateStr
            }

            val dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK)
            val dayName = dayNames[dayOfWeek - 1]

            result.add(WeeklyMood(day = dayName, mood = dayCheckin?.mood))
        }

        return result
    }
}
