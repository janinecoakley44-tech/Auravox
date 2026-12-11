package com.example.data

import android.content.Context
import com.example.R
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

private const val ACTIVE_IDENTITY_DOC_ID = "active"

class AuraProfileRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeIdentity(userId: String): Flow<IdentityProfile> = flow {
        require(userId.isNotBlank()) { "UID must not be blank" }
        val path = "users/$userId/identities/$ACTIVE_IDENTITY_DOC_ID"
        emitAll(
            db.collection("users").document(userId)
                .collection("identities").document(ACTIVE_IDENTITY_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            IdentityProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: IdentityProfile(id = ACTIVE_IDENTITY_DOC_ID, userId = userId)
                    } else {
                        IdentityProfile(id = ACTIVE_IDENTITY_DOC_ID, userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(userId: String): Flow<List<RetainedMemory>> = flow {
        require(userId.isNotBlank()) { "UID must not be blank" }
        val path = "users/$userId/memories"
        emitAll(
            db.collection("users").document(userId)
                .collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RetainedMemory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSkills(userId: String): Flow<List<CustomSkill>> = flow {
        require(userId.isNotBlank()) { "UID must not be blank" }
        val path = "users/$userId/skills"
        emitAll(
            db.collection("users").document(userId)
                .collection("skills")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomSkill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveIdentityProfile(profile: IdentityProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/identities/$ACTIVE_IDENTITY_DOC_ID"
        return try {
            val uid = requireUserId()
            val safeName = profile.avatarName.trim().ifBlank { "Aura" }.take(30)
            val safeBio = profile.identityBio.trim().take(300)
            val safeStyle = profile.communicationStyle.trim().ifBlank { "Warm & Direct" }.take(40)
            val safeMode = CompanionMode.safeValueOf(profile.companionMode).name

            val docRef = db.collection("users").document(uid)
                .collection("identities").document(ACTIVE_IDENTITY_DOC_ID)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "companionMode" to safeMode,
                        "avatarName" to safeName,
                        "identityBio" to safeBio,
                        "communicationStyle" to safeStyle,
                        "warmthLevel" to profile.warmthLevel.coerceIn(0, 100),
                        "curiosityLevel" to profile.curiosityLevel.coerceIn(0, 100),
                        "directnessLevel" to profile.directnessLevel.coerceIn(0, 100),
                        "humorLevel" to profile.humorLevel.coerceIn(0, 100),
                        "autoEvolveMemory" to profile.autoEvolveMemory,
                        "evolutionCount" to profile.evolutionCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "companionMode" to safeMode,
                        "avatarName" to safeName,
                        "identityBio" to safeBio,
                        "communicationStyle" to safeStyle,
                        "warmthLevel" to profile.warmthLevel.coerceIn(0, 100),
                        "curiosityLevel" to profile.curiosityLevel.coerceIn(0, 100),
                        "directnessLevel" to profile.directnessLevel.coerceIn(0, 100),
                        "humorLevel" to profile.humorLevel.coerceIn(0, 100),
                        "autoEvolveMemory" to profile.autoEvolveMemory,
                        "evolutionCount" to profile.evolutionCount.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMemory(
        fact: String,
        category: MemoryCategory,
        source: MemorySource,
        confidence: Int = 90
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val trimmed = fact.trim().take(280)
            require(trimmed.isNotEmpty()) { "Memory cannot be empty." }

            val docRef = db.collection("users").document(uid)
                .collection("memories").document()
            docPath = docRef.path

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "fact" to trimmed,
                    "category" to category.name,
                    "source" to source.name,
                    "confidence" to confidence.coerceIn(1, 100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "Memory ID required" }
            val docRef = db.collection("users").document(uid)
                .collection("memories").document(memoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addSkill(
        title: String,
        instruction: String,
        category: SkillCategory
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/skills"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(60)
            val safeInstruction = instruction.trim().take(400)
            require(safeTitle.isNotEmpty() && safeInstruction.isNotEmpty()) {
                "Skill title and instruction are required."
            }

            val docRef = db.collection("users").document(uid)
                .collection("skills").document()
            docPath = docRef.path

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "instruction" to safeInstruction,
                    "category" to category.name,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSkillActive(skillId: String, active: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/skills/$skillId"
        return try {
            val uid = requireUserId()
            require(skillId.isNotBlank()) { "Skill ID required" }
            val docRef = db.collection("users").document(uid)
                .collection("skills").document(skillId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSkill(skillId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/skills/$skillId"
        return try {
            val uid = requireUserId()
            require(skillId.isNotBlank()) { "Skill ID required" }
            val docRef = db.collection("users").document(uid)
                .collection("skills").document(skillId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCheckpoints(userId: String): Flow<List<EvolutionCheckpoint>> = flow {
        require(userId.isNotBlank()) { "UID must not be blank" }
        val path = "users/$userId/checkpoints"
        emitAll(
            db.collection("users").document(userId)
                .collection("checkpoints")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EvolutionCheckpoint::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createCheckpoint(
        label: String,
        stageTitle: String,
        identity: IdentityProfile,
        memoryCount: Int,
        activeSkillCount: Int,
        summary: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkpoints"
        return try {
            val uid = requireUserId()
            val safeLabel = label.trim().ifBlank { "Milestone #${identity.evolutionCount}" }.take(80)
            val safeStage = stageTitle.trim().ifBlank { "Stage I · Awakening Seed" }.take(60)
            val safeName = identity.avatarName.trim().ifBlank { "Aura" }.take(30)
            val safeStyle = identity.communicationStyle.trim().ifBlank { "Warm & Direct" }.take(40)
            val safeMode = CompanionMode.safeValueOf(identity.companionMode).name
            val safeSummary = summary.trim().take(240)

            val docRef = db.collection("users").document(uid)
                .collection("checkpoints").document()
            docPath = docRef.path

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "label" to safeLabel,
                    "stageTitle" to safeStage,
                    "evolutionCount" to identity.evolutionCount.coerceAtLeast(0L),
                    "memoryCount" to memoryCount.coerceAtLeast(0),
                    "activeSkillCount" to activeSkillCount.coerceAtLeast(0),
                    "companionMode" to safeMode,
                    "avatarName" to safeName,
                    "communicationStyle" to safeStyle,
                    "warmthLevel" to identity.warmthLevel.coerceIn(0, 100),
                    "curiosityLevel" to identity.curiosityLevel.coerceIn(0, 100),
                    "directnessLevel" to identity.directnessLevel.coerceIn(0, 100),
                    "humorLevel" to identity.humorLevel.coerceIn(0, 100),
                    "summary" to safeSummary,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCheckpoint(checkpointId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/checkpoints/$checkpointId"
        return try {
            val uid = requireUserId()
            require(checkpointId.isNotBlank()) { "Checkpoint ID required" }
            val docRef = db.collection("users").document(uid)
                .collection("checkpoints").document(checkpointId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
