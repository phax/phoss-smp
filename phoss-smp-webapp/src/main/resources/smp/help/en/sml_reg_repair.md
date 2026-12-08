**What this page does**

This page resolves the differences that a report of "Reconcile participants" found between this SMP and the SML.
It lists the available reports with one button per repair action, showing the number of affected participants.

**Repair actions**

* **Register missing** - registers the service groups that exist here but are missing at the SML. Afterwards senders can find them via DNS.
* **Remove orphans from SML** - deletes the participants that the SML has registered for this SMP but that do not exist here. **Warning:** this makes them unreachable, and every removed participant becomes free for another SMP to claim, so this cannot reliably be undone.
* **Create orphans locally** - creates the same orphaned participants as local service groups, owned by you. Nothing is sent to the SML, because they are already registered there. The service groups have no endpoints, so the participants stay unreachable until endpoints are added. If local data was lost (e.g. after a restore), this is usually the right choice instead of removing them.

**How a repair is started**

1. Click an action button of a report.
2. Select the participants to act on. Nothing is preselected. By default the first 100 participants are shown; this can be raised to 1000, 10000 or all, and "Select all shown" selects all shown ones.
3. The confirmation page shows what will happen. Nothing is changed before "Yes, perform this ..." is clicked.

**What happens in the background**

* The repair runs as a background job. Only one SML bulk operation (reconciliation or repair) can run at a time; while one is running, the buttons are disabled.
* "Register missing" and "Remove orphans from SML" send the participants to the SML in chunks. If the SML rejects a chunk, its participants are retried one by one.
* Participants that are already in the wanted state (already registered, already removed, or service group already existing) are counted as "already done", not as an error, because the SML may have changed since the report was created.
* The result with the numbers of succeeded, already done and failed participants is shown under "Previous repairs" and written to the audit log.

**Options**

* `sml.repair.chunk.size` - the number of participants sent to the SML in one call (default 100). A smaller chunk limits the damage of a chunk that fails as a whole.

**Before and after**

* This page is only shown in the menu if the SML connection is enabled in the "SMP Settings", and it only works if a valid keystore is configured.
* Create a report on "Reconcile participants" first.
* The numbers of a report never change after a repair, because a report is a snapshot. A badge below the button shows the last repair of that report, but only until the server is restarted. Run a new reconciliation to see the current state.
