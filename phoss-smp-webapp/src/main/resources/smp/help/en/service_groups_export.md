**What this page does**

This page exports all service groups of this SMP into a single XML file, e.g. as a backup or to move them to another SMP with the "Import" page.
For each service group the file contains its owner, all service information (endpoints) and all redirects.
If the ${DirectoryName} integration is enabled, the business cards are exported as well.
Nothing is changed by an export.

**What happens in the background**

1. "Export all Service Groups" starts a background job, so the page returns immediately.
2. The job first deletes outdated export files (see below).
3. It then writes the file to the directory `servicegroup-export` below the data path (configuration property `webapp.datapath`). The file name starts with `phoss-smp-export-` and contains the creation date and time.
4. When the job is finished, the file can be downloaded on the "Export data" page. If the job fails, a partially written file is removed.

The file uses the exchange format version `1.0` (root element `smp-data`) and also records the SMP version. The internal IDs of the endpoints are not exported, because they are not guaranteed to be unique across installations.

**Options**

* **Export all Service Groups** - starts the export. The button is disabled if there is no service group or if an export is already running.
* **Refresh** - reloads the page, e.g. to see whether the running export is finished.
* **Export data** - opens the "Export data" page with the created files.

Only one export can run at a time. This lock is shared with the REST APIs that export service groups, so a REST export also blocks this page and vice versa.

**Retention**

Export files are kept for the number of days configured in `smp.export.retention.days` (default 30). A value of 0 or less keeps them forever. Outdated files are deleted before each export and additionally once a day at 2 a.m.

**Before and after**

* The export file contains all data of the participants, so store downloaded copies securely.
* Business cards are only included if the ${DirectoryName} integration is enabled at the time of the export.
