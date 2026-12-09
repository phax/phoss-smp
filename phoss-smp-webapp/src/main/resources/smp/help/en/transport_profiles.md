**What this page does**

This page manages the transport profiles that can be selected for endpoints.
A transport profile identifies the protocol an Access Point uses to receive documents, e.g. `peppol-transport-as4-v2_0`.
The list is stored in the backend (XML file, SQL database or MongoDB). Entries can be created, viewed, edited, copied and deleted.

**Options**

* **ID** - the identifier of the transport profile as it is written into the endpoints. It must be unique and cannot be changed after creation; to change it, copy the entry and give the copy a new ID.
* **Name** - a display name, shown in the transport profile selection of the endpoint pages.
* **Deprecated?** - marks the transport profile as deprecated. A deprecated transport profile can still be selected for endpoints, but is marked as deprecated in the selection.

**Background and variants**

* With the XML backend, all transport profiles known to phoss-SMP are created when the transport profile file is created for the first time. The SQL and MongoDB backends start without transport profiles.
* The button "Ensure all default transport profiles" is only shown if at least one of the current, non-deprecated standard transport profiles is missing. It creates the missing ones and leaves all others unchanged.
* On the first start of a writable SMP, every transport profile that is used by an existing endpoint but is missing in this list is created with the name suffix "(automatically created)".

**Before and after**

* At least one transport profile must exist before an endpoint can be created.
* A transport profile cannot be deleted if it is a current, non-deprecated standard transport profile or if any endpoint uses it. In these cases the delete action is not offered.
* Changing the name or the deprecated flag does not change any existing endpoint.
