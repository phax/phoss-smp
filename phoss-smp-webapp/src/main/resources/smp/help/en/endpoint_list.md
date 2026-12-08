**What this page does**

This page lists all endpoints of this SMP, one row per endpoint, and lets you create, view, edit, copy and delete them.
An endpoint tells a sender for one service group, document type and process which transport profile to use, at which URL the receiving Access Point is reachable and which certificate it uses.
Each row also offers "Perform SMP query on endpoint", which opens the public SMP response for that service group and document type in a new window.

The list is paged and searched in the backend. Paging and search work on the level of service group and document type, so a page may contain more rows than the selected page size. Only the columns "Service Group" and "Document Type ID" can be sorted, and the search only looks at these two values.
Use "Tree view" to see the same data grouped by service group.

**What happens in the background**

1. Endpoints are grouped by service group, document type and process. Saving an endpoint creates the document type and the process entry if they do not exist yet.
2. Only one endpoint may exist per service group, document type, process and transport profile, unless their validity periods ("Not before" / "Not after") do not overlap. Some identifiers may be compared case insensitively.
3. An endpoint cannot be created for a document type that has a redirect in the same service group. Delete the redirect first.
4. Each change updates the last modification date of the service group, which is used for the HTTP `Last-Modified` header (`smp.rest.cache.http.lastmodified`).
5. If the ${DirectoryName} integration and its automatic update are enabled in the "SMP Settings" and the participant has a business card, the participant is pushed to the ${DirectoryName} after each change.
6. Deleting an endpoint only deletes that endpoint. The process and the document type remain, even if they have no endpoint left; they can be deleted in the "Tree view".

**Options**

* **Service Group** - the participant the endpoint belongs to.
* **Document type ID** - scheme and value of the document type. The scheme is preset with the default of the configured identifier type (`smp.identifiertype`), which also decides whether a scheme is mandatory. The value must not contain the scheme.
* **Process ID** - scheme and value of the process, with the same rules as the document type.
* **Transport Profile** - one of the transport profiles defined on the "Transport Profiles" page. The default is Peppol AS4 v2 if the REST API type (`smp.rest.type`) is `peppol`, and BDXR AS4 otherwise.
* **Endpoint Reference** - the URL where messages of this type are sent to. It is mandatory if the REST API type is `peppol` and optional otherwise; if present it must be a valid URL.
* **Requires Business Level Signature** - only shown if the REST API type is not `peppol`. Indicates that the receiver requires a signature on the business document itself.
* **Minimum Authentication Level** - only shown if the REST API type is not `peppol`. A free text value whose meaning is defined by the network.
* **Not before** / **Not after** - optional activation and expiration date of the service. Senders should ignore endpoints that are not yet active or already expired. "Not before" must not be after "Not after".
* **Certificate** - mandatory; the PEM encoded X.509 certificate of the receiving Access Point.
* **Service Description** - mandatory; a human readable description of the service.
* **Technical Contact** - mandatory; a URL or an email address for technical questions.
* **Technical Information** - optional; a URL to human readable documentation of the service.
* **Extension** - optional; if the REST API type is `peppol`, it must be valid XML, otherwise valid JSON or XML.

When editing, the service group, document type, process and transport profile cannot be changed. To change one of them, use "Copy" and delete the old endpoint afterwards.

**Before and after**

* At least one service group and one transport profile must exist before an endpoint can be created.
* The display names of document types and processes come from the nice name files configured with `webapp.nicename.doctypes.path` and `webapp.nicename.processes.path`; if these are not set, built-in defaults are used.
* To change the URL, technical contact, validity or certificate of many endpoints at once, use the "Bulk change" pages in the "Endpoints" menu.
