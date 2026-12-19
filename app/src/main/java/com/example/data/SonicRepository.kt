package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SonicRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDocRef(uid: String) =
        db.collection("users").document(uid)

    private fun conversationsRef(uid: String) =
        userDocRef(uid).collection("conversations")

    private fun messagesRef(uid: String, conversationId: String) =
        conversationsRef(uid).document(conversationId).collection("messages")

    private fun memoriesRef(uid: String) =
        userDocRef(uid).collection("memories")

    private fun securityEventsRef(uid: String) =
        userDocRef(uid).collection("securityEvents")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDocRef(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileInitialized(
        displayName: String?,
        email: String?,
        photoUrl: String?,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName?.trim()?.take(60).takeUnless { it.isNullOrBlank() } ?: "Explorer"
                val safeEmail = email?.trim()?.take(120)
                val safePhoto = photoUrl?.trim()?.take(500)
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail.takeUnless { it.isNullOrBlank() },
                    "photoUrl" to safePhoto.takeUnless { it.isNullOrBlank() },
                    "preferredLanguage" to AppLanguage.AUTO.name,
                    "responseStyle" to ResponseStyle.BALANCED.name,
                    "personalityMode" to PersonalityMode.FRIENDLY.name,
                    "autoSpeak" to false,
                    "continuousVoiceMode" to false,
                    "speechRate" to 1.0,
                    "orbPulseEnabled" to true,
                    "speakerLockEnabled" to false,
                    "guestPublicAllowed" to true,
                    "voiceEnrolled" to false,
                    "voiceSampleCount" to 0L,
                    "voiceThreshold" to 0.72,
                    "pinEnabled" to false,
                    "autoReplyMode" to AutoReplyMode.OFF.name,
                    "autoReplyPrivacyStrict" to true,
                    "wakeWordEnabled" to false,
                    "wakePhrase" to "Hello SONIC",
                    "antiSpoofEnabled" to true,
                    "adultProfanityEnabled" to false,
                    "preferredAiProvider" to AiProviderId.GEMINI.name,
                    "autoFallbackEnabled" to true,
                    "compareModeEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String? = null,
        preferredLanguage: AppLanguage? = null,
        responseStyle: ResponseStyle? = null,
        personalityMode: PersonalityMode? = null,
        autoSpeak: Boolean? = null,
        continuousVoiceMode: Boolean? = null,
        speechRate: Double? = null,
        orbPulseEnabled: Boolean? = null,
        speakerLockEnabled: Boolean? = null,
        guestPublicAllowed: Boolean? = null,
        voiceEnrolled: Boolean? = null,
        voiceSampleCount: Long? = null,
        voiceThreshold: Double? = null,
        pinEnabled: Boolean? = null,
        autoReplyMode: AutoReplyMode? = null,
        autoReplyPrivacyStrict: Boolean? = null,
        wakeWordEnabled: Boolean? = null,
        wakePhrase: String? = null,
        antiSpoofEnabled: Boolean? = null,
        adultProfanityEnabled: Boolean? = null,
        preferredAiProvider: AiProviderId? = null,
        autoFallbackEnabled: Boolean? = null,
        compareModeEnabled: Boolean? = null,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any?>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it }
            preferredLanguage?.let { updates["preferredLanguage"] = it.name }
            responseStyle?.let { updates["responseStyle"] = it.name }
            personalityMode?.let { updates["personalityMode"] = it.name }
            autoSpeak?.let { updates["autoSpeak"] = it }
            continuousVoiceMode?.let { updates["continuousVoiceMode"] = it }
            speechRate?.coerceIn(0.5, 2.0)?.let { updates["speechRate"] = it }
            orbPulseEnabled?.let { updates["orbPulseEnabled"] = it }
            speakerLockEnabled?.let { updates["speakerLockEnabled"] = it }
            guestPublicAllowed?.let { updates["guestPublicAllowed"] = it }
            voiceEnrolled?.let { updates["voiceEnrolled"] = it }
            voiceSampleCount?.coerceIn(0L, 20L)?.let { updates["voiceSampleCount"] = it }
            voiceThreshold?.coerceIn(0.5, 0.95)?.let { updates["voiceThreshold"] = it }
            pinEnabled?.let { updates["pinEnabled"] = it }
            autoReplyMode?.let { updates["autoReplyMode"] = it.name }
            autoReplyPrivacyStrict?.let { updates["autoReplyPrivacyStrict"] = it }
            wakeWordEnabled?.let { updates["wakeWordEnabled"] = it }
            wakePhrase?.trim()?.take(40)?.takeIf { it.isNotEmpty() }?.let { updates["wakePhrase"] = it }
            antiSpoofEnabled?.let { updates["antiSpoofEnabled"] = it }
            adultProfanityEnabled?.let { updates["adultProfanityEnabled"] = it }
            preferredAiProvider?.let { updates["preferredAiProvider"] = it.name }
            autoFallbackEnabled?.let { updates["autoFallbackEnabled"] = it }
            compareModeEnabled?.let { updates["compareModeEnabled"] = it }

            ref.update(updates.filterValues { it != null }).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Conversations & Messages ---

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val path = "users/$userId/conversations"
        emitAll(
            conversationsRef(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Conversation> { it.pinned }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                            .thenByDescending { it.updatedAt?.nanoseconds ?: 0 }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/conversations/$conversationId/messages"
        emitAll(
            messagesRef(userId, conversationId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createConversation(
        title: String,
        preview: String,
        language: AppLanguage,
    ): Result<String> {
        var path = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            val docRef = conversationsRef(uid).document()
            path = docRef.path
            val safeTitle = title.trim().ifEmpty { "New Chat" }.take(120)
            val safePreview = preview.trim().take(200)
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "preview" to safePreview,
                "language" to language.name,
                "messageCount" to 0L,
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        text: String,
        language: AppLanguage,
        voiceInput: Boolean,
        updateTitleIfNeeded: String? = null,
    ): Result<String> {
        var path = "users/unknown/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank." }
            val safeText = text.trim().take(20000)
            require(safeText.isNotEmpty()) { "Message text cannot be blank." }
            val convRef = conversationsRef(uid).document(conversationId)
            val msgRef = messagesRef(uid, conversationId).document()
            path = msgRef.path

            val msgPayload = mapOf(
                "userId" to uid,
                "conversationId" to conversationId,
                "role" to if (role == "model") "model" else "user",
                "text" to safeText,
                "language" to language.name,
                "voiceInput" to voiceInput,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            val convUpdates = mutableMapOf<String, Any>(
                "preview" to safeText.replace("\n", " ").take(180),
                "language" to language.name,
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            updateTitleIfNeeded?.trim()?.take(120)?.takeIf { it.isNotEmpty() }?.let {
                convUpdates["title"] = it
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdates)
            batch.commit().await()

            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinConversation(conversationId: String, pinned: Boolean): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val ref = conversationsRef(uid).document(conversationId)
            path = ref.path
            ref.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/unknown/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = conversationsRef(uid).document(conversationId)
            path = convRef.path

            val messagesSnap = messagesRef(uid, conversationId).get().await()
            val batch = db.batch()
            messagesSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllConversations(): Result<Unit> {
        var path = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            path = "users/$uid/conversations"
            val convsSnap = conversationsRef(uid).get().await()
            for (convDoc in convsSnap.documents) {
                deleteConversation(convDoc.id).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI Memory ---

    fun observeMemories(userId: String): Flow<List<AiMemory>> = flow {
        val path = "users/$userId/memories"
        emitAll(
            memoriesRef(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AiMemory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<AiMemory> { it.pinned }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                            .thenByDescending { it.updatedAt?.nanoseconds ?: 0 }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMemory(
        content: String,
        category: MemoryCategory,
        pinned: Boolean = false,
    ): Result<String> {
        var path = "users/unknown/memories"
        return try {
            val uid = requireUserId()
            val safeContent = content.trim().take(500)
            require(safeContent.isNotEmpty()) { "Memory text cannot be empty." }
            val ref = memoriesRef(uid).document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "content" to safeContent,
                "category" to category.name,
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinMemory(memoryId: String, pinned: Boolean): Result<Unit> {
        var path = "users/unknown/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = memoriesRef(uid).document(memoryId)
            path = ref.path
            ref.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/unknown/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = memoriesRef(uid).document(memoryId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllMemories(): Result<Unit> {
        var path = "users/unknown/memories"
        return try {
            val uid = requireUserId()
            path = "users/$uid/memories"
            val snap = memoriesRef(uid).get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Security Events Audit Log ---

    fun observeSecurityEvents(userId: String): Flow<List<SecurityEvent>> = flow {
        val path = "users/$userId/securityEvents"
        emitAll(
            securityEventsRef(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SecurityEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun logSecurityEvent(
        type: SecurityEventType,
        summary: String,
        blocked: Boolean,
    ): Result<Unit> {
        var path = "users/unknown/securityEvents"
        return try {
            val uid = requireUserId()
            val ref = securityEventsRef(uid).document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "eventType" to type.name,
                "summary" to summary.trim().take(200).ifEmpty { type.label },
                "blocked" to blocked,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSecurityEvents(): Result<Unit> {
        var path = "users/unknown/securityEvents"
        return try {
            val uid = requireUserId()
            path = "users/$uid/securityEvents"
            val snap = securityEventsRef(uid).get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
