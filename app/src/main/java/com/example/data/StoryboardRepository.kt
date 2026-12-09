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

class StoryboardRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeStoryboards(): Flow<List<StoryboardProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/storyboards"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("storyboards")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StoryboardProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomShots(): Flow<List<CustomShotRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/customShots"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("customShots")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomShotRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStoryboard(project: StoryboardProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/storyboards"
        return try {
            val uid = requireUserId()
            val cleanTitle = project.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Storyboard title cannot be empty." }

            val col = db.collection("users").document(uid).collection("storyboards")
            val isUpdate = project.id.isNotBlank()
            val docRef = if (isUpdate) col.document(project.id) else col.document()
            docPath = docRef.path

            val mutableFields = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "logline" to project.logline.trim().take(500),
                "q1ShotId" to project.q1ShotId.take(128).ifBlank { "s1" },
                "q2ShotId" to project.q2ShotId.take(128).ifBlank { "s6" },
                "q3ShotId" to project.q3ShotId.take(128).ifBlank { "s20" },
                "q4ShotId" to project.q4ShotId.take(128).ifBlank { "s7" },
                "q1Take" to project.q1Take.coerceIn(1, 100),
                "q2Take" to project.q2Take.coerceIn(1, 100),
                "q3Take" to project.q3Take.coerceIn(1, 100),
                "q4Take" to project.q4Take.coerceIn(1, 100),
                "q1Pinned" to project.q1Pinned,
                "q2Pinned" to project.q2Pinned,
                "q3Pinned" to project.q3Pinned,
                "q4Pinned" to project.q4Pinned,
                "b1Branch" to sanitizeBranch(project.b1Branch),
                "b2Branch" to sanitizeBranch(project.b2Branch),
                "b3Branch" to sanitizeBranch(project.b3Branch),
                "b1StageTitle" to project.b1StageTitle.take(200),
                "b2StageTitle" to project.b2StageTitle.take(200),
                "b3StageTitle" to project.b3StageTitle.take(200),
                "b1Script" to project.b1Script.take(2500),
                "b2Script" to project.b2Script.take(2500),
                "b3Script" to project.b3Script.take(2500),
                "b1FlowPrompt" to project.b1FlowPrompt.take(1500),
                "b2FlowPrompt" to project.b2FlowPrompt.take(1500),
                "b3FlowPrompt" to project.b3FlowPrompt.take(1500),
                "b1Blanks" to sanitizeBlanksMap(project.b1Blanks),
                "b2Blanks" to sanitizeBlanksMap(project.b2Blanks),
                "b3Blanks" to sanitizeBlanksMap(project.b3Blanks),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (project.layoutRows.isNotEmpty()) {
                mutableFields["layoutRows"] = project.layoutRows.take(4).map { it.coerceIn(1, 3) }
            }
            if (project.frames.size in 2..9) {
                mutableFields["frames"] = project.frames
            }
            if (project.bridges.size in 1..8) {
                mutableFields["bridges"] = project.bridges
            }

            if (isUpdate) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (project.id.isNotBlank()) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStoryboard(storyboardId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/storyboards/$storyboardId"
        return try {
            val uid = requireUserId()
            require(storyboardId.isNotBlank()) { "Storyboard ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("storyboards").document(storyboardId)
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

    suspend fun addCustomShot(shot: ShotAsset): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customShots"
        return try {
            val uid = requireUserId()
            val cleanStem = shot.stem.trim().take(140)
            require(cleanStem.isNotEmpty()) { "Shot stem cannot be empty." }
            val docRef = db.collection("users").document(uid).collection("customShots").document()
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "stem" to cleanStem,
                "category" to shot.category.trim().take(80).ifBlank { PreSeededCatalog.CAT_WHISK },
                "origin" to shot.origin.name,
                "role" to shot.role.trim().take(80).ifBlank { "PRIMARY_KEYFRAME_ANCHOR" },
                "visual" to shot.visual.trim().take(600),
                "driveId" to shot.driveId.trim().take(128),
                "takesCount" to shot.takesCount.coerceIn(1, 100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomShot(customDocId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customShots/$customDocId"
        return try {
            val uid = requireUserId()
            require(customDocId.isNotBlank()) { "Shot ID cannot be blank." }
            val docRef = db.collection("users").document(uid).collection("customShots").document(customDocId)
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

    private fun sanitizeBranch(branch: String): String =
        if (branch in setOf("A", "B", "C")) branch else "A"

    private fun sanitizeBlanksMap(map: Map<String, String>): Map<String, String> = mapOf(
        "catalyst" to (map["catalyst"] ?: BlankBanks.catalystOptions.first()).take(300),
        "camera" to (map["camera"] ?: BlankBanks.cameraOptions.first()).take(300),
        "prop" to (map["prop"] ?: BlankBanks.propOptions.first()).take(300),
        "twist" to (map["twist"] ?: BlankBanks.twistOptions.first()).take(300)
    )
}
