**What this page does**

This page manages the service groups of this SMP.
A service group represents one participant (identified by its participant ID) and is the container for all endpoints, redirects and the business card of that participant.
Service groups can be created, viewed, edited, copied and deleted. The details view shows all document types, processes and endpoints as well as all redirects of the participant.

**What happens in the background**

* **Create** - if "Create in SML?" is checked and the SML connection is enabled in the "SMP Settings", the participant is registered at the SML selected there first. If that fails, the service group is not created. If storing the service group fails afterwards, the SML registration is undone.
* **Edit** - only the owner, the extension and the custom properties can be changed. The participant ID is fixed, and the SML is not contacted.
* **Delete** - if "Delete in SML?" is checked and the SML connection is enabled, the participant is removed from the SML first. If that fails, nothing is deleted locally.
* Deleting a service group also deletes all its endpoints and redirects, and its business card if one exists. If the ${DirectoryName} integration and its automatic update are enabled, the deletion of the business card is pushed to the ${DirectoryName}.
* If the SML connection is not enabled, the two checkboxes have no effect and the service group is only created or deleted locally.

**Options**

* **Participant ID** - the identifier scheme (left, prefilled with the default scheme of the configured identifier type) and the identifier value (right). A service group for the same participant ID must not exist yet.
* **Owning User** - one of the active users. Only this user can modify the service group and its data via the REST API.
* **Create in SML?** - only shown on creation; checked by default if the SML connection is enabled. If unchecked, the participant exists only locally and cannot be found by senders via DNS.
* **Extension** - optional. If the REST API type (`smp.rest.type`) is `peppol`, it must be valid XML; otherwise it may be JSON or XML.
* **Custom Properties** - optional name/value pairs. The name may contain letters, digits, dot, minus and underscore; name and value are limited to 256 characters each. Type "Public" properties can be read by anyone via the custom properties REST API, "Private" ones only by the owner. The predefined name `hr.oib` (Croatian OIB number) requires an 11-digit numeric value.
* **Delete in SML?** - shown when deleting; checked by default if the SML connection is enabled. If unchecked but the participant is registered at the SML, the SML entry remains and points to this SMP, which then answers HTTP 404.

**Check DNS state**

If the SML connection is enabled or required in the "SMP Settings", the list shows the button "Check DNS state".
It is disabled if the SML connection is not enabled, no SML DNS zone is configured, no service group exists or more than 10,000 service groups exist.
The check resolves the DNS entry of each participant and shows whether it points to an SMP, is not registered in the SML, or the lookup failed. Each row offers "Register in SML" or "Unregister from SML", which only change the SML registration, not the local service group.
From `smp.dnscheck.async.threshold` service groups on (default 500; 0 or less means always), the check runs as a background job started with "Check now in the background", and the page shows the result of the last run.
The result depends on the DNS client of the operating system and is only an indicator; DNS changes may take up to an hour to become visible.

**Before and after**

* At least one active user must exist before a service group can be created.
* The list shows the number of document types, processes and endpoints per service group only if there are at most 1,000 service groups.
* The column "Ext?" shows whether an extension is present. With the configuration property `webapp.servicegroups.extensions.show` set to `true`, the column "Ext" shows the extension itself.
* Endpoints are added on the "Endpoints" pages, redirects on the "Redirects" page and business cards on the "Business Cards" page.
