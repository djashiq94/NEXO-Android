package com.nexo.community

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NexoDiagnosticAuditRow(
    val id: Long,
    @SerialName("table_name") val tableName: String,
    val operation: String,
    @SerialName("changed_columns") val changedColumns: List<String> = emptyList(),
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("occurred_at") val occurredAt: String
)

data class NexoDiagnosticAuditResult(
    val success: Boolean,
    val rows: List<NexoDiagnosticAuditRow> = emptyList(),
    val error: String? = null
)

object DiagnosticsRepository {
    suspend fun loadRecentDatabaseAudit(limit: Int = 300): NexoDiagnosticAuditResult {
        return try {
            val rows = NexoSupabase.client.postgrest
                .from("nexo_diagnostic_audit")
                .select {
                    order("occurred_at", Order.DESCENDING)
                    limit(limit.coerceIn(1, 500).toLong())
                }
                .decodeList<NexoDiagnosticAuditRow>()
            NexoDiagnosticAuditResult(success = true, rows = rows)
        } catch (error: Exception) {
            NexoDiagnostics.record("database_audit_load_failed", "Unable to load the current user's database audit metadata.", error)
            NexoDiagnosticAuditResult(
                success = false,
                error = "Database audit records could not be loaded."
            )
        }
    }
}
