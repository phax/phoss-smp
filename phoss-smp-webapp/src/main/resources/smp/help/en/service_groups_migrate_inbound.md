**What this page does**

This page takes over a participant (Service Group) from another SMP, using the migration key created by that SMP.
The tab "Migrated" lists all participants taken over this way. Failed attempts are not stored.

**What happens in the background**

1. The operator of the current SMP starts the migration there (on their "Migrate to another SMP" page or via the REST API) and hands over the participant ID and the migration key.
2. Click "Start Participant Migration", enter both values and click "Migrate".
3. This SMP sends the participant ID, the migration key and the SMP ID from `sml.smpid` to the SML ("migrate"). If the SML rejects the call, nothing is changed on this SMP and the form is shown again with the error, so you can correct the input and retry.
4. If the SML accepts it, the participant is now registered for this SMP. The Service Group is created locally, without registering it at the SML a second time, and the migration is stored as "Migrated".
5. Inform the operator of the other SMP that the migration was successful. Ideally they create temporary redirects to this SMP, because senders may still use a cached DNS entry pointing to the other SMP for up to 24 hours. After that period they finalise the migration, which deletes the Service Group there.

Only the Service Group itself is created. Endpoints, redirects and a business card are not transferred and must be created on this SMP afterwards.

**Options**

* **Migration Key** - exactly as received. It must have 8 to 24 characters without whitespace, with at least two upper case letters, two lower case letters, two digits and two special characters.
* **Participant ID** - identifier scheme and value. No Service Group with this ID may exist on this SMP yet.
* **Owning User** - the owner of the new Service Group, preset with the current user. Only this user can change it via the REST API.
* **Extension** - optional XML content for the new Service Group.

**Before and after**

* Starting a migration requires a selected SML configuration and an enabled SML connection in the "SMP Settings".
* The "SML state" column shows whether the SML has the participant registered for this SMP. "NOT registered to this SMP" means that the takeover did not take effect.
* If the Service Group cannot be created after the SML call succeeded, the error is shown and the migration is stored anyway. The SML already points to this SMP at that point.
* If the participant is on this SMP with an outbound migration in progress (migration to itself), the existing Service Group is kept and the outbound migration is set to "Migrated".
* **Delete** removes only the record on this SMP. It neither contacts the SML nor deletes the Service Group.
* The same is available via the REST API: `PUT /migration/inbound/{ServiceGroupId}/{MigrationKey}` or `PUT /migration/inbound` with an XML body containing `participantID` and `migrationKey`, and `GET /migration/inbound` to list. The authenticated user becomes the owner and no extension can be set. The calls are rejected if "REST writable API disabled" is set in the "SMP Settings".
