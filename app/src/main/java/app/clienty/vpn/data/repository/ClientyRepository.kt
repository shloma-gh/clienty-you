package app.clienty.vpn.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.clienty.vpn.data.model.ClientySettings
import app.clienty.vpn.data.model.VpnNode
import app.clienty.vpn.data.model.VpnSubscription
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.clientyDataStore: DataStore<Preferences> by preferencesDataStore(name = "clienty_prefs")

class ClientyRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private object Keys {
        val NODES = stringPreferencesKey("vpn_nodes_json")
        val SUBSCRIPTIONS = stringPreferencesKey("vpn_subscriptions_json")
        val SELECTED_NODE_ID = stringPreferencesKey("selected_node_id")
        val SETTINGS = stringPreferencesKey("clienty_settings_json")
        val WANT_ACTIVE = stringPreferencesKey("want_vpn_active")
    }

    val nodesFlow: Flow<List<VpnNode>> = context.clientyDataStore.data.map { prefs ->
        val raw = prefs[Keys.NODES]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<VpnNode>>(raw) }
                .getOrElse { emptyList() }
        }
    }

    val subscriptionsFlow: Flow<List<VpnSubscription>> = context.clientyDataStore.data.map { prefs ->
        val raw = prefs[Keys.SUBSCRIPTIONS]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<VpnSubscription>>(raw) }
                .getOrElse { emptyList() }
        }
    }

    val selectedNodeIdFlow: Flow<String> = context.clientyDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_NODE_ID] ?: ""
    }

    val settingsFlow: Flow<ClientySettings> = context.clientyDataStore.data.map { prefs ->
        val raw = prefs[Keys.SETTINGS]
        if (raw.isNullOrBlank()) {
            ClientySettings()
        } else {
            runCatching { json.decodeFromString<ClientySettings>(raw) }
                .getOrElse { ClientySettings() }
        }
    }

    suspend fun getSelectedNodeSnapshot(): VpnNode? {
        val nodes = nodesFlow.first()
        val selectedId = selectedNodeIdFlow.first()
        return nodes.find { it.id == selectedId } ?: nodes.firstOrNull()
    }

    suspend fun getSettingsSnapshot(): ClientySettings = settingsFlow.first()

    suspend fun selectNode(nodeId: String) {
        context.clientyDataStore.edit { prefs ->
            prefs[Keys.SELECTED_NODE_ID] = nodeId
        }
    }

    suspend fun upsertNode(node: VpnNode) {
        val current = nodesFlow.first().toMutableList()
        val index = current.indexOfFirst { it.id == node.id }
        if (index >= 0) {
            current[index] = node
        } else {
            current.add(0, node)
        }
        saveNodes(current)
    }

    suspend fun addNodes(newNodes: List<VpnNode>) {
        if (newNodes.isEmpty()) return
        val current = nodesFlow.first().toMutableList()
        current.addAll(0, newNodes)
        saveNodes(current)
        if (selectedNodeIdFlow.first().isBlank()) {
            selectNode(newNodes.first().id)
        }
    }

    suspend fun deleteNode(nodeId: String) {
        val current = nodesFlow.first().filterNot { it.id == nodeId }
        saveNodes(current)
        if (selectedNodeIdFlow.first() == nodeId) {
            selectNode(current.firstOrNull()?.id ?: "")
        }
    }

    suspend fun upsertSubscription(subscription: VpnSubscription) {
        val current = subscriptionsFlow.first().toMutableList()
        val idx = current.indexOfFirst { it.id == subscription.id }
        if (idx >= 0) {
            current[idx] = subscription
        } else {
            current.add(0, subscription)
        }
        saveSubscriptions(current)
    }

    suspend fun replaceNodesForSubscription(
        subscription: VpnSubscription,
        fetchedNodes: List<VpnNode>
    ) {
        val currentNodes = nodesFlow.first()
        val pinnedByKey = currentNodes
            .filter { it.subscriptionId == subscription.id && it.isPinned }
            .map { "${it.host}:${it.port}:${it.protocol}" }
            .toSet()

        val taggedNodes = fetchedNodes.map { node ->
            val key = "${node.host}:${node.port}:${node.protocol}"
            node.copy(
                subscriptionId = subscription.id,
                subscriptionName = subscription.name,
                isPinned = key in pinnedByKey
            )
        }

        val otherNodes = currentNodes.filterNot { it.subscriptionId == subscription.id }
        val merged = taggedNodes + otherNodes
        saveNodes(merged)

        val currentSelected = selectedNodeIdFlow.first()
        if (currentSelected.isBlank() || merged.none { it.id == currentSelected }) {
            selectNode(merged.firstOrNull()?.id ?: "")
        }

        upsertSubscription(subscription.copy(nodeCount = taggedNodes.size))
    }

    suspend fun renameSubscriptionNodes(id: String, name: String) {
        saveNodes(nodesFlow.first().map { if (it.subscriptionId == id) it.copy(subscriptionName = name) else it })
    }

    suspend fun deleteSubscription(subscriptionId: String) {
        val remainingSubs = subscriptionsFlow.first().filterNot { it.id == subscriptionId }
        saveSubscriptions(remainingSubs)
        val remainingNodes = nodesFlow.first().filterNot { it.subscriptionId == subscriptionId }
        saveNodes(remainingNodes)
        if (remainingNodes.none { it.id == selectedNodeIdFlow.first() }) {
            selectNode(remainingNodes.firstOrNull()?.id ?: "")
        }
    }

    suspend fun updateNodeLatency(nodeId: String, latencyMs: Int?) {
        val current = nodesFlow.first().map { node ->
            if (node.id == nodeId) node.copy(lastLatencyMs = latencyMs) else node
        }
        saveNodes(current)
    }

    suspend fun togglePinNode(nodeId: String) {
        val current = nodesFlow.first().map { node ->
            if (node.id == nodeId) node.copy(isPinned = !node.isPinned) else node
        }
        saveNodes(current)
    }

    suspend fun updateSettings(transform: (ClientySettings) -> ClientySettings) {
        val current = settingsFlow.first()
        val updated = transform(current)
        context.clientyDataStore.edit { prefs ->
            prefs[Keys.SETTINGS] = json.encodeToString(updated)
        }
    }

    suspend fun setWantActive(active: Boolean) {
        context.clientyDataStore.edit { prefs ->
            prefs[Keys.WANT_ACTIVE] = active.toString()
        }
    }

    suspend fun getWantActive(): Boolean {
        return context.clientyDataStore.data.first()[Keys.WANT_ACTIVE]?.toBoolean() ?: false
    }

    suspend fun exportFullBackupJson(): String {
        val nodes = nodesFlow.first()
        val subscriptions = subscriptionsFlow.first()
        val settings = settingsFlow.first()
        return buildString {
            appendLine("{")
            appendLine("  \"app\": \"Clienty You\",")
            appendLine("  \"schemaVersion\": 2,")
            appendLine("  \"settings\": ${json.encodeToString(settings)},")
            appendLine("  \"subscriptions\": ${json.encodeToString(subscriptions)},")
            appendLine("  \"nodes\": ${json.encodeToString(nodes)}")
            appendLine("}")
        }
    }

    private suspend fun saveNodes(nodes: List<VpnNode>) {
        context.clientyDataStore.edit { prefs ->
            prefs[Keys.NODES] = json.encodeToString(nodes)
        }
    }

    private suspend fun saveSubscriptions(subscriptions: List<VpnSubscription>) {
        context.clientyDataStore.edit { prefs ->
            prefs[Keys.SUBSCRIPTIONS] = json.encodeToString(subscriptions)
        }
    }
}
