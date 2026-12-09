**What this page does**

This page lists the service group exports that were created on the "Export" page and are still stored on the server, and lets you download them.
Nothing is changed on this page.

**What is shown**

The table contains one row per export file, the newest first:

* **Created** - when the export was finished.
* **Started by** - the user who started the export.
* **File name** - the name of the file on the server, starting with `phoss-smp-export-`.
* **Size** - the size of the file.
* **Download** - downloads the XML file.

**What happens in the background**

Each export is a background job, and the result of the job refers to the created file. This page only shows results of the service group export job whose file still exists in the directory `servicegroup-export` below the data path (configuration property `webapp.datapath`). Other files in that directory are never shown or offered for download.
The download is only possible for logged-in users.

An export that is still running is not yet listed. Use **Refresh** to reload the list, and **Create a new export** to go to the "Export" page.

**Retention**

Created exports are stored on the server and are ${ExportRetention}. This is configured with `smp.export.retention.days` (default 30 days). A value of 0 or less keeps the files forever. Outdated files are deleted before each new export and once a day at 2 a.m., and they disappear from this list together with their job results.

**Before and after**

* Download an export you want to keep before it is deleted automatically.
* The downloaded file can be imported into this or another SMP on the "Import" page.
