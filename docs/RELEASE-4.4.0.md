# Caller Pro 4.4.0 — administrator lead management

Web: Leads & customers → Edit / status / delete.
Android: Targets & lead reports → Assigned leads → Edit / status / delete.

Approved owners/admins can edit customer name, phone, company, remarks, assigned employee and lead outcome even during an active staff claim. Each action checks the version and creates a separate administrator audit record. A concurrent edit requires reopening the lead. Staff claims are cleared, open staff dialogs are invalidated by the live listener, and stale outcomes fail rather than overwrite administrator changes.

Status New clears the latest-contact pointer and returns the lead to Pending, while historical outcomes and call reports remain unchanged. Administrator corrections do not count as employee attempts or verified phone calls.

Delete requires confirmation in the UI and retains a tombstone/audit history: it removes the lead from active lists and clears its assignment. Previous call and outcome records remain. Pending follow-ups are cancelled on admin edits; a retained or new callback is created under the new assignment. New phone requests use the corrected number; old requests cannot be consumed after a lead update.

Publish the complete firestore-4.4.0.rules before using the new admin actions. No new indexes or billing upgrade. Older app versions will reject stale saves, but staff should install 4.4.0 to close invalidated dialogs automatically.

Validation: web static build and regression tests; Firestore emulator coverage for admin edit/reassignment/reset/delete, audit immutability, cancelled/reassigned follow-ups, employee rejection and stale version rejection; Android build, unit tests and lint in GitHub Actions. Real-phone acceptance testing remains necessary.
