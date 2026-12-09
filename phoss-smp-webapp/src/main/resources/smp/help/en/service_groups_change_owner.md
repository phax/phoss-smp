**What this page does**

This page changes the owner of multiple service groups at once, e.g. when a user leaves your organisation.
The list shows each user that owns service groups, together with the number of service groups owned.
Click the edit icon of a user to select the service groups and the new owner.

**What happens in the background**

1. Clicking "Save changes" starts a background job. Only one bulk owner change can run at a time; while one is running, the page shows a warning.
2. For each selected service group, the job checks that it still exists and is still owned by the old owner; otherwise it is skipped.
3. Only the owner is changed. The extension and the custom properties are kept, and neither the SML nor the ${DirectoryName} is contacted.
4. Use "Refresh" to see when the job is finished.

**Options**

* **Old owner** - the user selected in the list.
* **New owner** - one of the active users. It must differ from the old owner.
* **Service groups** - all service groups of the old owner, all checked by default. At least one must be selected.

**Before and after**

* The owner is the only user that can modify a service group and its data via the REST API. After the change, the old owner loses this right and the new owner gains it.
* This page is only shown in the menu if more than one active user exists.
* A single service group can also be given a new owner by editing it on the "Service Groups" page.
