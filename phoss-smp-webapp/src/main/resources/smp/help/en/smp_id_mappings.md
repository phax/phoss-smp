**What this page does**

This page shows the readable names ("nice names") this SMP knows for document type and process identifiers, in the tabs "Document Types" and "Processes".
The names are displayed next to the identifiers on the service group, endpoint and redirect pages.
The lists are for display purposes only. They do not limit which identifiers can be used in endpoints.

**Background and variants**

* By default, the lists built into phoss-SMP are used. They are derived from the Peppol code lists.
* Custom lists can be configured with `webapp.nicename.doctypes.path` and `webapp.nicename.processes.path` (file system paths). If a configured file does not exist, the built-in list is used and a warning is logged.
* The state of each entry ("Active", "Deprecated" or "Removed") is taken from the list.

**Options**

* **Reload** - reads both lists again, e.g. after a configured file was changed. The lists are also read on every start-up.
