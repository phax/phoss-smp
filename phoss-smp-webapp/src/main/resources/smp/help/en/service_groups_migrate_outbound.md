**What this page does**

This page moves a participant (Service Group) from this SMP to another SMP with the help of the SML.
The outbound migrations are listed in the tabs "In progress", "Cancelled" and "Migrated".

**What happens in the background**

1. **Start Participant Migration** - select a Service Group. This SMP creates a random migration key and sends it with the SMP ID from `sml.smpid` to the SML ("prepareToMigrate"). The migration is stored as "In progress" and the migration key is shown.
2. Hand the participant ID and the migration key over to the operator of the new SMP. They enter both on their "Migrate to this SMP" page (or use the REST API), which confirms the migration at the SML. From then on the SML points the participant to the new SMP.
3. **Finalize** - sets the migration to "Migrated" and deletes the Service Group from this SMP, including its endpoints and redirects. The SML is not contacted. If the deletion fails, the previous state is restored.

The "SML state" column of the "In progress" tab shows whether the SML still has the participant registered for this SMP. "Migrated away - can be finalized" means that the new SMP has completed step 2.

**Options for a migration in progress**

* **Generate a new migration key** - calls the SML again, which replaces the pending migration key. The old key becomes invalid, even if it was already handed over.
* **Cancel** - removes the prepared migration from the SML, sets the state to "Cancelled" and keeps the Service Group. This requires DomiSML 5.1 or later. The Peppol production SML currently runs an older version and rejects the cancellation, so the migration stays in progress. In that case generate a new migration key instead, to invalidate the key handed over to the new SMP.
* **Delete** - removes only the record on this SMP. The SML is not contacted, so a prepared migration stays valid there.

**Before and after**

* Starting a migration requires a selected SML configuration and an enabled SML connection in the "SMP Settings", and at least one Service Group.
* Only Service Groups without a migration in progress can be selected. Cancelled or migrated participants can be migrated again.
* **Finalise only after the new SMP has confirmed the migration.** Finalising deletes the Service Group here irreversibly, but does not check the SML.
* **Bridge the DNS caching period.** Even after the SML points to the new SMP, senders may still use a cached DNS entry pointing to this SMP for up to 24 hours. For that period, keep the Service Group here and replace its endpoints with temporary redirects to the new SMP (on the "Redirects" page; a document type with a redirect must not have endpoints). Finalise only afterwards, because finalising deletes the redirects as well.
* A business card of the participant is deleted together with the Service Group. If the ${DirectoryName} integration and its automatic update are enabled, it is also removed from the ${DirectoryName}.
* The same steps are available via the REST API: `PUT /migration/outbound/start/{ServiceGroupId}` (with `?renew=true` for a new key), `PUT /migration/outbound/cancel/{ServiceGroupId}`, `PUT /migration/outbound/finalize/{ServiceGroupId}` and `GET /migration/outbound`. They are rejected if "REST writable API disabled" is set in the "SMP Settings".
