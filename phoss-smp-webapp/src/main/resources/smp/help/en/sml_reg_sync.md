**What this page does**

This page compares the service groups of this SMP with the participants that the SML has registered for this SMP, and lists the created reports for download.
It only reads from the SML and does not change anything, neither at the SML nor in this SMP.

The comparison finds two kinds of differences:

* **Missing in SML** - service groups that exist here but are not registered at the SML. Senders cannot find them via DNS.
* **Orphans in SML** - participants that the SML has registered for this SMP but that do not exist here. They resolve to this SMP, which then answers HTTP 404.

**What happens in the background**

1. Clicking "Reconcile with the SML" starts a background job. Only one SML bulk operation (reconciliation or repair) can run at a time; while one is running, the button is disabled.
2. Reports older than the retention period are deleted first.
3. The job reads the complete participant list of this SMP from the SML page by page, using the SML "List" operation, and compares it with the local service groups.
4. Service groups may be created or deleted while the list is read. Therefore the local service groups are read again at the end, and only the differences that still exist are reported.
5. The result is stored as a ZIP file in the `sml-sync` folder of the data directory and written to the audit log. Use "Refresh" to see when the job is finished.

The ZIP file contains `summary.xml` with the counts, `all-in-sml.txt` with all participants the SML has registered for this SMP, `missing-in-sml.txt` and `orphans-in-sml.txt`, one participant identifier per line.
The file `all-in-sml.txt` is the input for restoring the participants after this SMP was unregistered from the SML, because unregistering deletes all of them.

If a run fails, it is listed as "Failed" together with the first line of the error message; the details are in the server log.

**Options**

* `sml.sync.retention.days` - the number of days a report is kept (default 30). Outdated reports are only deleted when the next reconciliation is started. A value of 0 or less keeps all reports forever.
* `sml.sync.page.delay` - an optional delay between two page requests to the SML, so that reading a large participant list does not overload the SML. By default there is no delay.

**Before and after**

* This page is only shown in the menu if the SML connection is enabled in the "SMP Settings", and it only works if a valid keystore is configured.
* A report is a snapshot of the moment it was created. To act on the differences, use "Repair SML differences", which works on the reports created here.
