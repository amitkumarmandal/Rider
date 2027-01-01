package com.rider.app.core.database

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ParsedGoogleServicesConfig(
  val projectId: String,
  val appId: String,
  val apiKey: String,
  val realtimeDbUrl: String = "",
  val storageBucket: String = "",
)

object GoogleServicesJsonParser {
  private val json = Json { ignoreUnknownKeys = true }

  fun parse(rawJson: String, targetPackageName: String = "com.rider.app"): Result<ParsedGoogleServicesConfig> {
    return runCatching {
      val root = json.parseToJsonElement(rawJson.trim()).jsonObject
      val projectInfo = root["project_info"]?.jsonObject
        ?: error("Missing 'project_info' in google-services.json")
      val projectId = projectInfo["project_id"]?.jsonPrimitive?.content.orEmpty()
      val realtimeDbUrl = projectInfo["firebase_url"]?.jsonPrimitive?.content.orEmpty()
      val storageBucket = projectInfo["storage_bucket"]?.jsonPrimitive?.content.orEmpty()

      val clients = root["client"]?.jsonArray
        ?: error("Missing 'client' array in google-services.json")
      require(clients.isNotEmpty()) { "No client entries found in google-services.json" }

      val matchedClient = clients.firstOrNull { elem ->
        val pkg = elem.jsonObject["client_info"]
          ?.jsonObject?.get("android_client_info")
          ?.jsonObject?.get("package_name")
          ?.jsonPrimitive?.content
        pkg == targetPackageName
      }?.jsonObject ?: clients.first().jsonObject

      val appId = matchedClient["client_info"]
        ?.jsonObject?.get("mobilesdk_app_id")
        ?.jsonPrimitive?.content.orEmpty()

      val apiKey = matchedClient["api_key"]
        ?.jsonArray?.firstOrNull()
        ?.jsonObject?.get("current_key")
        ?.jsonPrimitive?.content.orEmpty()

      require(projectId.isNotBlank()) { "project_id is empty in google-services.json" }
      require(appId.isNotBlank()) { "mobilesdk_app_id is empty in google-services.json" }
      require(apiKey.isNotBlank()) { "api_key.current_key is empty in google-services.json" }

      ParsedGoogleServicesConfig(
        projectId = projectId,
        appId = appId,
        apiKey = apiKey,
        realtimeDbUrl = realtimeDbUrl,
        storageBucket = storageBucket,
      )
    }
  }
}

/**
 * Application-level Firebase Database bridge (users & rider groups).
 * Uses the default FirebaseApp initialized from `app/google-services.json` downloaded from console.firebase.google.com.
 */
object AppFirebaseBridge {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

  fun isMainAppFirebaseReady(context: Context): Boolean {
    return runCatching {
      FirebaseApp.getApps(context).any { it.name == FirebaseApp.DEFAULT_APP_NAME } ||
        FirebaseApp.initializeApp(context) != null
    }.getOrDefault(false)
  }

  private fun mainFirestoreOrNull(context: Context): FirebaseFirestore? {
    if (!isMainAppFirebaseReady(context)) return null
    return runCatching { FirebaseFirestore.getInstance() }.getOrNull()
  }

  suspend fun pushUsers(
    context: Context,
    users: List<RiderUser>,
    groupIdsByUserId: Map<String, List<String>> = emptyMap(),
  ): Result<Unit> = runCatching {
    val fs = mainFirestoreOrNull(context) ?: error("Main App Firebase not configured (add app/google-services.json).")
    val col = fs.collection("app_users")
    users.forEach { u ->
      val docData = mapOf(
        "id" to u.id,
        "name" to u.name,
        "phone" to u.phone,
        "username" to u.username,
        "photoUrl" to u.photoUrl,
        "bikeModel" to u.defaultBikeModel,
        "bikeReg" to u.defaultBikeReg,
        "role" to u.role.name,
        "status" to u.status.name,
        "isSuperAdmin" to u.isSuperAdmin,
        "groupIds" to (groupIdsByUserId[u.id] ?: emptyList()),
        "payloadJson" to json.encodeToString(u),
      )
      col.document(u.id).set(docData).await()
    }
  }

  suspend fun deleteUser(context: Context, userId: String): Result<Unit> = runCatching {
    val fs = mainFirestoreOrNull(context) ?: error("Main App Firebase not configured (add app/google-services.json).")
    fs.collection("app_users").document(userId).delete().await()
    Unit
  }

  suspend fun pushGroups(context: Context, groups: List<RiderGroup>): Result<Unit> = runCatching {
    val fs = mainFirestoreOrNull(context) ?: error("Main App Firebase not configured (add app/google-services.json).")
    val col = fs.collection("app_rider_groups")
    groups.forEach { g ->
      col.document(g.id).set(
        mapOf(
          "id" to g.id,
          "name" to g.name,
          "assignedAdminId" to g.assignedAdminId,
          "adminIds" to g.allAdminIds(),
          "memberIds" to g.memberIds,
          "payloadJson" to json.encodeToString(g),
        ),
      ).await()
    }
  }

  suspend fun deleteGroup(context: Context, groupId: String): Result<Unit> = runCatching {
    val fs = mainFirestoreOrNull(context) ?: error("Main App Firebase not configured (add app/google-services.json).")
    fs.collection("app_rider_groups").document(groupId).delete().await()
    Unit
  }
}

/**
 * Dynamically creates and caches an isolated FirebaseApp + FirebaseFirestore per Rider Group
 * from credentials or imported `google-services.json` provided by the Group Admin.
 */
object DynamicGroupFirebaseManager {
  private val groupApps = mutableMapOf<String, FirebaseApp>()

  fun hasCredentials(group: RiderGroup): Boolean =
    group.firebaseProjectId.isNotBlank() &&
      group.firebaseAppId.isNotBlank() &&
      group.firebaseApiKey.isNotBlank()

  @Synchronized
  fun getOrCreateGroupApp(context: Context, group: RiderGroup): Result<FirebaseApp> = runCatching {
    require(hasCredentials(group)) {
      "Group '${group.name}' needs Project ID, App ID, and API Key (or import google-services.json)."
    }
    val appName = "rider_group_${group.id.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
    val existing = FirebaseApp.getApps(context).firstOrNull { it.name == appName }
    if (existing != null) {
      val opts = existing.options
      if (opts.projectId == group.firebaseProjectId.trim() &&
        opts.applicationId == group.firebaseAppId.trim() &&
        opts.apiKey == group.firebaseApiKey.trim() &&
        opts.databaseUrl.orEmpty() == group.realtimeDbUrl.trim() &&
        opts.storageBucket.orEmpty() == group.firebaseStorageBucket.trim()
      ) {
        groupApps[group.id] = existing
        return@runCatching existing
      }
      groupApps.remove(group.id)
      existing.delete()
    }
    val builder = FirebaseOptions.Builder()
      .setProjectId(group.firebaseProjectId.trim())
      .setApplicationId(group.firebaseAppId.trim())
      .setApiKey(group.firebaseApiKey.trim())
    if (group.realtimeDbUrl.isNotBlank()) builder.setDatabaseUrl(group.realtimeDbUrl.trim())
    if (group.firebaseStorageBucket.isNotBlank()) builder.setStorageBucket(group.firebaseStorageBucket.trim())
    FirebaseApp.initializeApp(context.applicationContext, builder.build(), appName).also {
      groupApps[group.id] = it
    }
  }

  fun getGroupFirestore(context: Context, group: RiderGroup): Result<FirebaseFirestore> = runCatching {
    val app = getOrCreateGroupApp(context, group).getOrThrow()
    val dbId = group.namedDatabaseId.trim()
    if (dbId.isBlank() || dbId == "(default)" || dbId == "default") {
      FirebaseFirestore.getInstance(app)
    } else {
      FirebaseFirestore.getInstance(app, dbId)
    }
  }
}

class FirestoreGroupSyncPort(
  private val firestore: FirebaseFirestore,
) : FirebaseSyncPort {
  override val isFirebaseConnected: Boolean = true

  override suspend fun pushDocument(collection: String, documentId: String, payloadJson: String): Result<Unit> =
    runCatching {
      firestore.collection(collection).document(documentId)
        .set(mapOf("id" to documentId, "payloadJson" to payloadJson, "updatedAt" to System.currentTimeMillis()))
        .await()
      Unit
    }

  override suspend fun deleteDocument(collection: String, documentId: String): Result<Unit> =
    runCatching {
      firestore.collection(collection).document(documentId).delete().await()
      Unit
    }

  override suspend fun backfillAll(pendingItems: List<SyncOutboxEntity>): Result<Int> = runCatching {
    var synced = 0
    pendingItems.forEach { item ->
      if (item.operation == OutboxOperation.DELETE.name) {
        deleteDocument(item.collectionName, item.documentId).getOrThrow()
      } else {
        pushDocument(item.collectionName, item.documentId, item.payloadJson).getOrThrow()
      }
      synced++
    }
    synced
  }
}
