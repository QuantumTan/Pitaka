package com.pitaka.app.data.sync

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.pitaka.app.domain.model.ChallengeDepositStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class FirestoreChallengeRemoteDataSource(
    context: Context,
) : ChallengeRemoteDataSource {

    private val appContext = context.applicationContext

    private val firestore: FirebaseFirestore? = runCatching {
        val hasApp = FirebaseApp.getApps(appContext).isNotEmpty() ||
            FirebaseApp.initializeApp(appContext) != null
        if (hasApp) FirebaseFirestore.getInstance() else null
    }.getOrNull()

    override val isAvailable: Boolean
        get() = firestore != null

    override suspend fun upsertChallenge(
        doc: RemoteChallengeDoc,
        actingUid: String,
    ): RemoteChallengeDoc {
        val db = firestore ?: throw unavailableError()
        val challengeRef = challengeDoc(db, doc.id)
        val inviteRef = inviteDoc(db, doc.inviteCode)
        return try {
            withTimeout(NETWORK_TIMEOUT_MILLIS) {
                db.runTransaction { tx ->
                    val existingSnap = tx.get(challengeRef)
                    if (!existingSnap.exists()) {
                        val created = doc.copy(
                            creatorUid = actingUid,
                            creatorName = doc.creatorName.trim().ifBlank { "Creator" }.take(80),
                            partnerUid = null,
                            partnerName = doc.partnerName.trim().ifBlank { "Friend" }.take(80),
                            memberUids = listOf(actingUid),
                        )
                        tx.set(challengeRef, created.toFirestoreMap())
                        tx.set(
                            inviteRef,
                            hashMapOf<String, Any?>(
                                FIELD_CHALLENGE_ID to created.id,
                                FIELD_CREATOR_UID to actingUid,
                                FIELD_IS_OPEN to true,
                                FIELD_CREATED_AT to created.createdAtMillis,
                            ),
                        )
                        created
                    } else {
                        val existing = existingSnap.toRemoteChallengeDoc()
                        val merged = existing.copy(
                            title = doc.title.trim().ifBlank { existing.title }.take(100),
                            purposeNote = doc.purposeNote.trim().take(240),
                            targetCentavos = doc.targetCentavos,
                            creatorName = if (actingUid == existing.creatorUid) {
                                doc.creatorName.trim().ifBlank { existing.creatorName }.take(80)
                            } else {
                                existing.creatorName
                            },
                            partnerName = if (actingUid == existing.partnerUid) {
                                doc.partnerName.trim().ifBlank { existing.partnerName }.take(80)
                            } else if (existing.partnerUid == null) {
                                doc.partnerName.trim().ifBlank { existing.partnerName }.take(80)
                            } else {
                                existing.partnerName
                            },
                            updatedAtMillis = maxOf(existing.updatedAtMillis, doc.updatedAtMillis),
                        )
                        tx.set(challengeRef, merged.toFirestoreMap())
                        merged
                    }
                }.await()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                throw ChallengeRemoteException("Sync timed out. Check your internet connection and try again.", isRetryable = true, cause = e)
            }
            throw e
        } catch (e: ChallengeRemoteException) {
            throw e
        } catch (e: Throwable) {
            throw mapError(e)
        }
    }

    override suspend fun joinChallengeByCode(
        inviteCode: String,
        joiningUid: String,
        joiningDisplayName: String,
        nowMillis: Long,
    ): JoinedChallengeBundle {
        val db = firestore ?: throw unavailableError()
        val inviteRef = inviteDoc(db, inviteCode)
        return try {
            withTimeout(NETWORK_TIMEOUT_MILLIS) {
                val inviteSnap = inviteRef.get(Source.SERVER).await()
                if (!inviteSnap.exists()) {
                    throw ChallengeRemoteException("Invite code not found. Double-check the 6 characters.", isRetryable = false)
                }
                val challengeId = inviteSnap.getString(FIELD_CHALLENGE_ID)?.takeIf { it.isNotBlank() }
                    ?: throw ChallengeRemoteException("Invite record is invalid.", isRetryable = false)

                val challengeRef = challengeDoc(db, challengeId)
                val joinedDoc = db.runTransaction { tx ->
                    val freshInvite = tx.get(inviteRef)
                    val challengeSnap = tx.get(challengeRef)
                    if (!challengeSnap.exists()) {
                        throw ChallengeRemoteException("This challenge jar no longer exists.", isRetryable = false)
                    }
                    val existing = challengeSnap.toRemoteChallengeDoc()
                    if (joiningUid in existing.memberUids) {
                        return@runTransaction existing
                    }
                    val isOpen = freshInvite.getBoolean(FIELD_IS_OPEN) ?: false
                    if (!isOpen || existing.partnerUid != null || existing.memberUids.size >= 2) {
                        throw ChallengeRemoteException("This challenge jar already has two friends.", isRetryable = false)
                    }
                    val cleanPartnerName = joiningDisplayName.trim()
                        .ifBlank { existing.partnerName }
                        .ifBlank { "Friend" }
                        .take(80)
                    val updated = existing.copy(
                        partnerUid = joiningUid,
                        partnerName = cleanPartnerName,
                        memberUids = listOf(existing.creatorUid, joiningUid),
                        updatedAtMillis = maxOf(existing.updatedAtMillis + 1L, nowMillis),
                    )
                    tx.set(challengeRef, updated.toFirestoreMap())
                    tx.set(
                        inviteRef,
                        hashMapOf<String, Any?>(
                            FIELD_CHALLENGE_ID to existing.id,
                            FIELD_CREATOR_UID to existing.creatorUid,
                            FIELD_IS_OPEN to false,
                            FIELD_CREATED_AT to (freshInvite.getLong(FIELD_CREATED_AT) ?: existing.createdAtMillis),
                        ),
                    )
                    updated
                }.await()

                val rules = rulesCollection(db, challengeId).get(Source.SERVER).await()
                    .documents.mapNotNull { runCatching { it.toRemoteRuleDoc() }.getOrNull() }
                val slips = slipsCollection(db, challengeId).get(Source.SERVER).await()
                    .documents.mapNotNull { runCatching { it.toRemoteSlipDoc() }.getOrNull() }

                JoinedChallengeBundle(
                    challenge = joinedDoc,
                    rules = rules,
                    slips = slips,
                )
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                throw ChallengeRemoteException("Timed out connecting to Pitaka cloud. Check your internet and try again.", isRetryable = true, cause = e)
            }
            throw e
        } catch (e: ChallengeRemoteException) {
            throw e
        } catch (e: Throwable) {
            val wrapped = findCause<ChallengeRemoteException>(e)
            if (wrapped != null) throw wrapped
            throw mapError(e)
        }
    }

    override suspend fun fetchChallengesForUser(uid: String): List<JoinedChallengeBundle> {
        val db = firestore ?: throw unavailableError()
        return try {
            withTimeout(NETWORK_TIMEOUT_MILLIS) {
                val snaps = db.collection(COLLECTION_CHALLENGES)
                    .whereArrayContains(FIELD_MEMBER_UIDS, uid)
                    .get(Source.SERVER)
                    .await()
                snaps.documents.mapNotNull { doc ->
                    val challenge = runCatching { doc.toRemoteChallengeDoc() }.getOrNull() ?: return@mapNotNull null
                    val rules = rulesCollection(db, challenge.id).get(Source.SERVER).await()
                        .documents.mapNotNull { runCatching { it.toRemoteRuleDoc() }.getOrNull() }
                    val slips = slipsCollection(db, challenge.id).get(Source.SERVER).await()
                        .documents.mapNotNull { runCatching { it.toRemoteSlipDoc() }.getOrNull() }
                    JoinedChallengeBundle(challenge = challenge, rules = rules, slips = slips)
                }
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                throw ChallengeRemoteException("Sync timed out. Check your internet connection and try again.", isRetryable = true, cause = e)
            }
            throw e
        } catch (e: Throwable) {
            throw mapError(e)
        }
    }

    override suspend fun pushRule(challengeId: String, rule: RemoteChallengeRuleDoc) {
        val db = firestore ?: throw unavailableError()
        try {
            withTimeout(NETWORK_TIMEOUT_MILLIS) {
                rulesCollection(db, challengeId)
                    .document(rule.id)
                    .set(rule.toFirestoreMap())
                    .await()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                throw ChallengeRemoteException("Sync timed out while saving rules. Tap Retry to try again.", isRetryable = true, cause = e)
            }
            throw e
        } catch (e: Throwable) {
            throw mapError(e)
        }
    }

    override suspend fun pushSlip(challengeId: String, slip: RemoteChallengeSlipDoc) {
        val db = firestore ?: throw unavailableError()
        try {
            withTimeout(NETWORK_TIMEOUT_MILLIS) {
                slipsCollection(db, challengeId)
                    .document(slip.id)
                    .set(slip.toFirestoreMap())
                    .await()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                throw ChallengeRemoteException("Sync timed out while uploading slip. Tap Retry to try again.", isRetryable = true, cause = e)
            }
            throw e
        } catch (e: Throwable) {
            throw mapError(e)
        }
    }

    override suspend fun uploadProof(challengeId: String, proof: RemoteChallengeProofDoc) {
        val db = firestore ?: throw unavailableError()
        try {
            withTimeout(NETWORK_TIMEOUT_MILLIS) {
                proofsCollection(db, challengeId)
                    .document(proof.slipId)
                    .set(proof.toFirestoreMap())
                    .await()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                throw ChallengeRemoteException("Timed out uploading proof photo. Tap Retry to try again.", isRetryable = true, cause = e)
            }
            throw e
        } catch (e: Throwable) {
            throw mapError(e)
        }
    }

    override suspend fun downloadProof(challengeId: String, slipId: String): RemoteChallengeProofDoc? {
        val db = firestore ?: throw unavailableError()
        return try {
            withTimeout(NETWORK_TIMEOUT_MILLIS) {
                val snap = proofsCollection(db, challengeId)
                    .document(slipId)
                    .get(Source.SERVER)
                    .await()
                if (!snap.exists()) null else snap.toRemoteProofDoc()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                throw ChallengeRemoteException("Timed out downloading proof photo. Tap to retry.", isRetryable = true, cause = e)
            }
            throw e
        } catch (e: Throwable) {
            throw mapError(e)
        }
    }

    override fun observeChallenge(challengeId: String): Flow<RemoteChallengeDoc?> {
        val db = firestore ?: return emptyFlow()
        return callbackFlow {
            val registration = challengeDoc(db, challengeId).addSnapshotListener { snap, error ->
                if (error != null) return@addSnapshotListener
                if (snap == null || !snap.exists()) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snap.metadata.hasPendingWrites()) return@addSnapshotListener
                runCatching { snap.toRemoteChallengeDoc() }
                    .onSuccess { trySend(it) }
            }
            awaitClose { registration.remove() }
        }
    }

    override fun observeRules(challengeId: String): Flow<List<RemoteChallengeRuleDoc>> {
        val db = firestore ?: return emptyFlow()
        return callbackFlow {
            val registration = rulesCollection(db, challengeId).addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                if (snap.metadata.hasPendingWrites()) return@addSnapshotListener
                val items = snap.documents.mapNotNull { runCatching { it.toRemoteRuleDoc() }.getOrNull() }
                trySend(items)
            }
            awaitClose { registration.remove() }
        }
    }

    override fun observeSlips(challengeId: String): Flow<List<RemoteChallengeSlipDoc>> {
        val db = firestore ?: return emptyFlow()
        return callbackFlow {
            val registration = slipsCollection(db, challengeId).addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                if (snap.metadata.hasPendingWrites()) return@addSnapshotListener
                val items = snap.documents.mapNotNull { runCatching { it.toRemoteSlipDoc() }.getOrNull() }
                trySend(items)
            }
            awaitClose { registration.remove() }
        }
    }

    private fun challengeDoc(db: FirebaseFirestore, challengeId: String): DocumentReference =
        db.collection(COLLECTION_CHALLENGES).document(challengeId)

    private fun inviteDoc(db: FirebaseFirestore, inviteCode: String): DocumentReference =
        db.collection(COLLECTION_INVITES).document(inviteCode)

    private fun rulesCollection(db: FirebaseFirestore, challengeId: String) =
        challengeDoc(db, challengeId).collection(SUBCOLLECTION_RULES)

    private fun slipsCollection(db: FirebaseFirestore, challengeId: String) =
        challengeDoc(db, challengeId).collection(SUBCOLLECTION_SLIPS)

    private fun proofsCollection(db: FirebaseFirestore, challengeId: String) =
        challengeDoc(db, challengeId).collection(SUBCOLLECTION_PROOFS)

    private fun RemoteChallengeDoc.toFirestoreMap(): HashMap<String, Any?> = hashMapOf(
        FIELD_ID to id,
        FIELD_TITLE to title,
        FIELD_PURPOSE_NOTE to purposeNote,
        FIELD_TARGET_CENTAVOS to targetCentavos,
        FIELD_CREATOR_UID to creatorUid,
        FIELD_CREATOR_NAME to creatorName,
        FIELD_PARTNER_UID to partnerUid,
        FIELD_PARTNER_NAME to partnerName,
        FIELD_MEMBER_UIDS to memberUids,
        FIELD_INVITE_CODE to inviteCode,
        FIELD_CREATED_AT to createdAtMillis,
        FIELD_UPDATED_AT to updatedAtMillis,
    )

    private fun RemoteChallengeRuleDoc.toFirestoreMap(): HashMap<String, Any?> = hashMapOf(
        FIELD_ID to id,
        FIELD_TITLE to title,
        FIELD_PENALTY_CENTAVOS to penaltyCentavos,
        FIELD_SORT_ORDER to sortOrder,
        FIELD_IS_DELETED to isDeleted,
        FIELD_UPDATED_AT to updatedAtMillis,
        FIELD_UPDATED_BY_UID to updatedByUid,
    )

    private fun RemoteChallengeSlipDoc.toFirestoreMap(): HashMap<String, Any?> = hashMapOf(
        FIELD_ID to id,
        FIELD_RULE_ID to ruleId,
        FIELD_RULE_TITLE to ruleTitle,
        FIELD_AMOUNT_CENTAVOS to amountCentavos,
        FIELD_NOTE to note,
        FIELD_OFFENDER_IS_CREATOR to offenderIsCreator,
        FIELD_LOGGED_BY_CREATOR to loggedByCreator,
        FIELD_DEPOSIT_STATUS to depositStatus.name,
        FIELD_DEPOSITED_AT to depositedAtMillis,
        FIELD_PROOF_SHA256 to proofSha256,
        FIELD_IS_DELETED to isDeleted,
        FIELD_OCCURRED_AT to occurredAtMillis,
        FIELD_UPDATED_AT to updatedAtMillis,
        FIELD_UPDATED_BY_UID to updatedByUid,
    )

    private fun RemoteChallengeProofDoc.toFirestoreMap(): HashMap<String, Any?> = hashMapOf(
        FIELD_SLIP_ID to slipId,
        FIELD_MIME_TYPE to mimeType,
        FIELD_BASE64_DATA to base64Data,
        FIELD_SHA256 to sha256,
        FIELD_UPLOADED_BY_UID to uploadedByUid,
        FIELD_CREATED_AT to createdAtMillis,
    )

    private fun DocumentSnapshot.toRemoteChallengeDoc(): RemoteChallengeDoc {
        @Suppress("UNCHECKED_CAST")
        val members = (get(FIELD_MEMBER_UIDS) as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        return RemoteChallengeDoc(
            id = getString(FIELD_ID) ?: id,
            title = getString(FIELD_TITLE).orEmpty(),
            purposeNote = getString(FIELD_PURPOSE_NOTE).orEmpty(),
            targetCentavos = getLong(FIELD_TARGET_CENTAVOS),
            creatorUid = getString(FIELD_CREATOR_UID).orEmpty(),
            creatorName = getString(FIELD_CREATOR_NAME).orEmpty(),
            partnerUid = getString(FIELD_PARTNER_UID),
            partnerName = getString(FIELD_PARTNER_NAME).orEmpty(),
            memberUids = members,
            inviteCode = getString(FIELD_INVITE_CODE).orEmpty(),
            createdAtMillis = getLong(FIELD_CREATED_AT) ?: 1L,
            updatedAtMillis = getLong(FIELD_UPDATED_AT) ?: 1L,
        )
    }

    private fun DocumentSnapshot.toRemoteRuleDoc(): RemoteChallengeRuleDoc = RemoteChallengeRuleDoc(
        id = getString(FIELD_ID) ?: id,
        title = getString(FIELD_TITLE).orEmpty(),
        penaltyCentavos = getLong(FIELD_PENALTY_CENTAVOS) ?: 100L,
        sortOrder = (getLong(FIELD_SORT_ORDER) ?: 0L).toInt(),
        isDeleted = getBoolean(FIELD_IS_DELETED) ?: false,
        updatedAtMillis = getLong(FIELD_UPDATED_AT) ?: 1L,
        updatedByUid = getString(FIELD_UPDATED_BY_UID).orEmpty(),
    )

    private fun DocumentSnapshot.toRemoteSlipDoc(): RemoteChallengeSlipDoc = RemoteChallengeSlipDoc(
        id = getString(FIELD_ID) ?: id,
        ruleId = getString(FIELD_RULE_ID),
        ruleTitle = getString(FIELD_RULE_TITLE).orEmpty(),
        amountCentavos = getLong(FIELD_AMOUNT_CENTAVOS) ?: 100L,
        note = getString(FIELD_NOTE).orEmpty(),
        offenderIsCreator = getBoolean(FIELD_OFFENDER_IS_CREATOR) ?: true,
        loggedByCreator = getBoolean(FIELD_LOGGED_BY_CREATOR) ?: true,
        depositStatus = runCatching {
            ChallengeDepositStatus.valueOf(getString(FIELD_DEPOSIT_STATUS).orEmpty())
        }.getOrDefault(ChallengeDepositStatus.PENDING),
        depositedAtMillis = getLong(FIELD_DEPOSITED_AT),
        proofSha256 = getString(FIELD_PROOF_SHA256).orEmpty(),
        isDeleted = getBoolean(FIELD_IS_DELETED) ?: false,
        occurredAtMillis = getLong(FIELD_OCCURRED_AT) ?: 1L,
        updatedAtMillis = getLong(FIELD_UPDATED_AT) ?: 1L,
        updatedByUid = getString(FIELD_UPDATED_BY_UID).orEmpty(),
    )

    private fun DocumentSnapshot.toRemoteProofDoc(): RemoteChallengeProofDoc = RemoteChallengeProofDoc(
        slipId = getString(FIELD_SLIP_ID) ?: id,
        mimeType = getString(FIELD_MIME_TYPE) ?: "image/webp",
        base64Data = getString(FIELD_BASE64_DATA).orEmpty(),
        sha256 = getString(FIELD_SHA256).orEmpty(),
        uploadedByUid = getString(FIELD_UPLOADED_BY_UID).orEmpty(),
        createdAtMillis = getLong(FIELD_CREATED_AT) ?: 1L,
    )

    private fun unavailableError(): ChallengeRemoteException =
        ChallengeRemoteException("Cloud challenge sync is unavailable on this build.", isRetryable = false)

    private fun mapError(error: Throwable): ChallengeRemoteException {
        if (error is ChallengeRemoteException) return error
        val fs = error as? FirebaseFirestoreException ?: findCause<FirebaseFirestoreException>(error)
        if (fs != null) {
            return when (fs.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    ChallengeRemoteException("Permission denied. Make sure you're signed in and Firestore rules are deployed.", isRetryable = false, cause = fs)
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    ChallengeRemoteException("Sign in to sync your shared challenge.", isRetryable = false, cause = fs)
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    ChallengeRemoteException("Could not reach Pitaka cloud right now. Check your connection and tap Retry.", isRetryable = true, cause = fs)
                else ->
                    ChallengeRemoteException(fs.localizedMessage ?: "Challenge sync failed.", isRetryable = true, cause = fs)
            }
        }
        return ChallengeRemoteException(error.message ?: "Challenge sync failed.", isRetryable = true, cause = error)
    }

    private inline fun <reified T : Throwable> findCause(error: Throwable): T? {
        var current: Throwable? = error
        while (current != null) {
            if (current is T) return current
            current = current.cause
        }
        return null
    }

    companion object {
        private const val NETWORK_TIMEOUT_MILLIS = 15_000L
        private const val COLLECTION_CHALLENGES = "challenges"
        private const val COLLECTION_INVITES = "challenge_invites"
        private const val SUBCOLLECTION_RULES = "rules"
        private const val SUBCOLLECTION_SLIPS = "slips"
        private const val SUBCOLLECTION_PROOFS = "proofs"

        private const val FIELD_ID = "id"
        private const val FIELD_CHALLENGE_ID = "challengeId"
        private const val FIELD_TITLE = "title"
        private const val FIELD_PURPOSE_NOTE = "purposeNote"
        private const val FIELD_TARGET_CENTAVOS = "targetCentavos"
        private const val FIELD_CREATOR_UID = "creatorUid"
        private const val FIELD_CREATOR_NAME = "creatorName"
        private const val FIELD_PARTNER_UID = "partnerUid"
        private const val FIELD_PARTNER_NAME = "partnerName"
        private const val FIELD_MEMBER_UIDS = "memberUids"
        private const val FIELD_INVITE_CODE = "inviteCode"
        private const val FIELD_IS_OPEN = "isOpen"
        private const val FIELD_CREATED_AT = "createdAtMillis"
        private const val FIELD_UPDATED_AT = "updatedAtMillis"
        private const val FIELD_UPDATED_BY_UID = "updatedByUid"

        private const val FIELD_PENALTY_CENTAVOS = "penaltyCentavos"
        private const val FIELD_SORT_ORDER = "sortOrder"
        private const val FIELD_IS_DELETED = "isDeleted"

        private const val FIELD_RULE_ID = "ruleId"
        private const val FIELD_RULE_TITLE = "ruleTitle"
        private const val FIELD_AMOUNT_CENTAVOS = "amountCentavos"
        private const val FIELD_NOTE = "note"
        private const val FIELD_OFFENDER_IS_CREATOR = "offenderIsCreator"
        private const val FIELD_LOGGED_BY_CREATOR = "loggedByCreator"
        private const val FIELD_DEPOSIT_STATUS = "depositStatus"
        private const val FIELD_DEPOSITED_AT = "depositedAtMillis"
        private const val FIELD_PROOF_SHA256 = "proofSha256"
        private const val FIELD_OCCURRED_AT = "occurredAtMillis"

        private const val FIELD_SLIP_ID = "slipId"
        private const val FIELD_MIME_TYPE = "mimeType"
        private const val FIELD_BASE64_DATA = "base64Data"
        private const val FIELD_SHA256 = "sha256"
        private const val FIELD_UPLOADED_BY_UID = "uploadedByUid"
    }
}
