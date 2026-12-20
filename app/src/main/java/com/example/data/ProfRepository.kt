package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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
import java.util.UUID

class ProfRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun newDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun usersRoot(uid: String) = db.collection("users").document(uid)

    fun observeSessions(): Flow<List<SessionDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions"
        emitAll(
            usersRoot(uid).collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(sessionId: String): Flow<List<MessageDoc>> = flow {
        val uid = requireUserId()
        if (sessionId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/sessions/$sessionId/messages"
        emitAll(
            usersRoot(uid).collection("sessions").document(sessionId).collection("messages")
                .orderBy("seq", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLessons(): Flow<List<LessonDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/lessons"
        emitAll(
            usersRoot(uid).collection("lessons")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LessonDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomProfs(): Flow<List<ProfDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profs"
        emitAll(
            usersRoot(uid).collection("profs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProfDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(): Flow<PreferencesDoc?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settings/preferences"
        emitAll(
            usersRoot(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(PreferencesDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSession(
        title: String,
        profId: String,
        seed: String? = null,
        routeFrom: String? = null,
        lessonSlug: String? = null,
        tags: List<String> = emptyList()
    ): Result<String> {
        var path = "users/unauthenticated/sessions"
        return try {
            val uid = requireUserId()
            val id = newDocId("sess")
            val docRef = usersRoot(uid).collection("sessions").document(id)
            path = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to title.take(160),
                "profId" to profId.ifBlank { "dev" }.take(40),
                "seed" to seed?.take(16000),
                "routeFrom" to routeFrom?.take(128),
                "lessonSlug" to lessonSlug?.take(128),
                "tags" to tags.take(10),
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSession(
        sessionId: String,
        title: String? = null,
        profId: String? = null,
        lessonSlug: String? = null,
        tags: List<String>? = null,
        archived: Boolean? = null
    ): Result<Unit> {
        var path = "users/unauthenticated/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("sessions").document(sessionId)
            path = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "title" to title?.take(160),
                "profId" to profId?.take(40),
                "lessonSlug" to lessonSlug?.take(128),
                "tags" to tags?.take(10),
                "archived" to archived,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        var path = "users/unauthenticated/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("sessions").document(sessionId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        sessionId: String,
        role: String,
        content: String,
        seq: Long,
        profId: String? = null,
        corrections: List<String> = emptyList(),
        reviewScore: Int? = null,
        reviewOf: Int? = null,
        forkId: String? = null,
        error: String? = null
    ): Result<String> {
        var path = "users/unauthenticated/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            val id = newDocId("msg")
            val docRef = usersRoot(uid).collection("sessions")
                .document(sessionId).collection("messages").document(id)
            path = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "role" to role,
                "content" to content.take(64000),
                "corrections" to corrections.take(20),
                "reviewScore" to reviewScore?.coerceIn(0, 100),
                "reviewOf" to reviewOf?.coerceIn(0, 100),
                "forkId" to forkId?.take(128),
                "error" to error?.take(2000),
                "profId" to profId?.take(40),
                "seq" to seq.coerceIn(0L, 100000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessage(
        sessionId: String,
        messageId: String,
        content: String? = null,
        corrections: List<String>? = null,
        reviewScore: Int? = null,
        reviewOf: Int? = null,
        reviewQuality: String? = null,
        forkId: String? = null,
        error: String? = null,
        profId: String? = null
    ): Result<Unit> {
        var path = "users/unauthenticated/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("sessions")
                .document(sessionId).collection("messages").document(messageId)
            path = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "content" to content?.take(64000),
                "corrections" to corrections?.take(20),
                "reviewScore" to reviewScore?.coerceIn(0, 100),
                "reviewOf" to reviewOf?.coerceIn(0, 100),
                "reviewQuality" to reviewQuality,
                "forkId" to forkId?.take(128),
                "error" to error?.take(2000),
                "profId" to profId?.take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(sessionId: String, messageId: String): Result<Unit> {
        var path = "users/unauthenticated/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("sessions")
                .document(sessionId).collection("messages").document(messageId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertLesson(
        lesson: ParsedLesson,
        profId: String,
        existing: LessonDoc?
    ): Result<Unit> {
        val slug = lesson.slug
        var path = "users/unauthenticated/lessons/$slug"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("lessons").document(slug)
            path = docRef.path
            if (existing == null) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "title" to lesson.title.take(200).ifBlank { "Untitled Lesson" },
                    "tags" to lesson.tags.take(10),
                    "summary" to lesson.summary.take(500),
                    "markdown" to lesson.markdown.take(100000),
                    "createdDate" to lesson.createdDate.take(20),
                    "profId" to profId.take(40),
                    "reviewStep" to 0L,
                    "nextReviewDate" to ProtocolParser.addDaysIso(1, lesson.createdDate),
                    "reviewCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "title" to lesson.title.take(200).ifBlank { existing.title },
                    "tags" to lesson.tags.take(10),
                    "summary" to lesson.summary.take(500),
                    "markdown" to lesson.markdown.take(100000),
                    "profId" to profId.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun gradeLesson(
        lesson: LessonDoc,
        quality: ReviewQuality,
        score: Int? = null,
        of: Int? = null
    ): Result<String> {
        var path = "users/unauthenticated/lessons/${lesson.id}"
        return try {
            val uid = requireUserId()
            val (nextStep, nextDate) = ProtocolParser.nextReviewSchedule(
                lesson.reviewStep.toInt(),
                quality
            )
            val docRef = usersRoot(uid).collection("lessons").document(lesson.id)
            path = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "reviewStep" to nextStep.toLong(),
                "nextReviewDate" to nextDate,
                "lastQuality" to quality.wireValue,
                "lastScore" to score?.coerceIn(0, 100),
                "lastOf" to of?.coerceIn(0, 100),
                "reviewCount" to (lesson.reviewCount + 1L).coerceAtMost(10000L),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updates).await()
            Result.success(nextDate)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLesson(slug: String): Result<Unit> {
        var path = "users/unauthenticated/lessons/$slug"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("lessons").document(slug)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomProf(
        id: String,
        name: String,
        title: String,
        accent: String,
        description: String,
        keywords: List<String>,
        systemHint: String,
        exists: Boolean
    ): Result<Unit> {
        val safeId = ProtocolParser.slugify(id).take(32)
        var path = "users/unauthenticated/profs/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("profs").document(safeId)
            path = docRef.path
            val cleanKeywords = keywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.take(60)
            if (!exists) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(40).ifBlank { "Prof" },
                    "title" to title.trim().take(100).ifBlank { "Custom Tutor" },
                    "accent" to accent.trim().take(16).ifBlank { "#0d9488" },
                    "description" to description.trim().take(400),
                    "keywords" to cleanKeywords,
                    "systemHint" to systemHint.trim().take(4000).ifBlank { "Teach clearly and warmly." },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to name.trim().take(40),
                    "title" to title.trim().take(100),
                    "accent" to accent.trim().take(16),
                    "description" to description.trim().take(400),
                    "keywords" to cleanKeywords,
                    "systemHint" to systemHint.trim().take(4000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomProf(profId: String): Result<Unit> {
        var path = "users/unauthenticated/profs/$profId"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("profs").document(profId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePreferences(prefs: PreferencesDoc, exists: Boolean): Result<Unit> {
        var path = "users/unauthenticated/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = usersRoot(uid).collection("settings").document("preferences")
            path = docRef.path
            val clampedTheme = ProfThemeMode.fromWire(prefs.theme).wireValue
            val clampedDock = DockSide.fromWire(prefs.dockSide).wireValue
            val base = mapOf(
                "theme" to clampedTheme,
                "ghostMode" to prefs.ghostMode,
                "ghostOpacity" to prefs.ghostOpacity.coerceIn(0.15, 1.0),
                "activeOpacity" to prefs.activeOpacity.coerceIn(0.4, 1.0),
                "fadeDelayMs" to prefs.fadeDelayMs.coerceIn(0L, 3000L),
                "showVisibilityBar" to prefs.showVisibilityBar,
                "autoFork" to prefs.autoFork,
                "defaultProfId" to prefs.defaultProfId.ifBlank { "auto" }.take(40),
                "dockSide" to clampedDock,
                "fontScale" to prefs.fontScale.coerceIn(0.8, 1.3),
                "replyLength" to prefs.replyLength.coerceIn(1L, 5L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                docRef.set(base + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(base).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
