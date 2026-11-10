package com.sharaco.callwebhook.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.firestore.*
import com.sharaco.callwebhook.domain.*
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun AdminLeadDialog(session: Session, lead: Row, options: List<Pair<String,String>>, close: () -> Unit) {
    val db = remember { FirebaseFirestore.getInstance() }
    val company = remember { db.collection("companies").document(session.companyId) }
    var name by remember { mutableStateOf(lead.str("customerName")) }
    var phone by remember { mutableStateOf(lead.str("primaryPhone")) }
    var business by remember { mutableStateOf(lead.str("companyName")) }
    var remarks by remember { mutableStateOf(lead.str("remarks")) }
    var assignee by remember { mutableStateOf(lead.str("assignedTo")) }
    var status by remember { mutableStateOf(lead.str("status").ifBlank { "new" }) }
    var followUp by remember { mutableStateOf("") }
    var statuses by remember { mutableStateOf<List<Row>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        try { statuses = company.collection("dispositionStatuses").get(Source.SERVER).await().documents.map { it.data.orEmpty() + ("id" to it.id) } }
        catch (e: Exception) { if(e is CancellationException) throw e; error = e.message.orEmpty() }
    }
    fun save(remove: Boolean) {
        busy = true; error = ""
        scope.launch {
            try {
                val followups = company.collection("followUps").whereEqualTo("leadId",lead.str("id")).limit(451).get(Source.SERVER).await()
                check(followups.size() < 451) { "Too many follow-up records for one operation." }
                val key = UUID.randomUUID().toString()
                db.runTransaction { tx ->
                    val ref = company.collection("leads").document(lead.str("id"))
                    val current = tx.get(ref).data ?: kotlin.error("Lead no longer exists.")
                    check(!current.flag("deleted") && current.num("version") == lead.num("version")) { "Lead changed. Close and reopen before saving." }
                    val patch = mutableMapOf<String,Any?>()
                    if(remove) patch.putAll(mapOf("deleted" to true,"deletedAt" to FieldValue.serverTimestamp(),"deletedBy" to session.uid,"assignedTo" to "","terminal" to true,"doNotCall" to true,"nextFollowUpAt" to null))
                    else {
                        require(name.trim().isNotEmpty() && name.length <= 160) { "Enter a customer name (maximum 160 characters)." }
                        require(phone.trim().matches(Regex("\\+[1-9][0-9]{7,14}"))) { "Enter a phone number with country code." }
                        require(business.length <= 160 && remarks.length <= 1000) { "Company name or remarks are too long." }
                        check(tx.get(company.collection("members").document(assignee)).getBoolean("approved") == true) { "Choose an approved employee." }
                        val outcome = if(status == "new") emptyMap() else tx.get(company.collection("dispositionStatuses").document(status)).data.orEmpty()
                        check(status == "new" || outcome.flag("active")) { "Choose an active status." }
                        check(!outcome.flag("requiresRemarks") || remarks.isNotBlank()) { "Enter remarks for this status." }
                        val due = if(status == "new" || (!outcome.flag("requiresFollowUp") && status != current.str("status"))) null else if(followUp.isBlank()) current["nextFollowUpAt"] as? Long else LocalDateTime.parse(followUp,DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")).atZone(ZoneId.of(session.zone)).toInstant().toEpochMilli()
                        check(!outcome.flag("requiresFollowUp") || (due != null && (due > System.currentTimeMillis() || (status == current.str("status") && due == current["nextFollowUpAt"])))) { "Enter a future follow-up: yyyy-MM-dd HH:mm." }
                        patch.putAll(mapOf("customerName" to name.trim(),"primaryPhone" to phone.trim(),"companyName" to business.trim(),"remarks" to remarks,"assignedTo" to assignee,"status" to status,"terminal" to outcome.flag("isTerminal"),"doNotCall" to (status == "do_not_call"),"nextFollowUpAt" to due))
                        if(status == "new") { patch["lastAttemptId"] = ""; patch["lastContactAt"] = null }
                    }
                    patch.putAll(mapOf("version" to current.num("version")+1,"updatedAt" to FieldValue.serverTimestamp(),"claimedBy" to "","claimSessionId" to "","claimExpiresAt" to 0L,"lastAdminChangeId" to key))
                    tx.update(ref,patch)
                    followups.documents.filter { it.getString("status") == "pending" }.forEach { tx.update(it.reference,"status","cancelled") }
                    tx.set(company.collection("leadAdminChanges").document(key),mapOf("leadId" to ref.id,"actorUid" to session.uid,"action" to if(remove) "DELETE" else "EDIT","previousVersion" to current.num("version"),"newVersion" to current.num("version")+1,"before" to current,"changes" to patch,"createdAt" to FieldValue.serverTimestamp()))
                    if(!remove && patch["nextFollowUpAt"] != null) tx.set(company.collection("followUps").document(key),mapOf("leadId" to ref.id,"employeeUid" to assignee,"dueAt" to patch["nextFollowUpAt"],"status" to "pending","remarks" to remarks,"createdAt" to FieldValue.serverTimestamp(),"adminChangeId" to key))
                }.await()
                close()
            } catch(e: Exception) { if(e is CancellationException) throw e; error=e.message.orEmpty() } finally { busy=false }
        }
    }
    Dialog(onDismissRequest={if(!busy)close()},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxWidth().padding(12.dp).heightIn(max=760.dp),shape=MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(20.dp)) {
                Text("Manage lead",style=MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text("Admin changes cancel any active calling session. Recorded calls and employee achievements are preserved.")
                    OutlinedTextField(name,{name=it},label={Text("Customer name")},enabled=!busy)
                    OutlinedTextField(phone,{phone=it},label={Text("Phone with country code")},enabled=!busy)
                    OutlinedTextField(business,{business=it},label={Text("Company")},enabled=!busy)
                    if(!busy) {
                        CrmSelect("Employee",assignee,options){assignee=it}
                        CrmSelect("Call / lead status",status,listOf("new" to "New — return to Pending")+statuses.filter { it.flag("active") }.map { it.str("id") to it.str("label") }){status=it}
                    }
                    OutlinedTextField(remarks,{remarks=it},label={Text("Remarks")},enabled=!busy)
                    if(statuses.firstOrNull {it.str("id")==status}?.flag("requiresFollowUp")==true) OutlinedTextField(followUp,{followUp=it},label={Text("Follow-up: yyyy-MM-dd HH:mm")},supportingText={Text("${session.zone}. Leave blank to retain the existing date.")},enabled=!busy)
                    if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
                    if(deleting) {
                        Text("Delete ${lead.str("customerName")}? It will leave active lists. Call history and audit records remain.")
                        Button({save(true)},enabled=!busy){Text("Confirm delete")}
                        TextButton({deleting=false},enabled=!busy){Text("Keep lead")}
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    TextButton(close,enabled=!busy){Text("Close")}
                    TextButton({deleting=true},enabled=!busy){Text("Delete")}
                    Button({save(false)},enabled=!busy&&!deleting&&assignee.isNotBlank()){Text(if(busy)"Saving…" else "Save")}
                }
            }
        }
    }
}
