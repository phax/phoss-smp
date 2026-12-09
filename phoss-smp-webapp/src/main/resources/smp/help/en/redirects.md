**What this page does**

This page manages redirects. A redirect tells a sender that the endpoints of a participant for one document type are published by another SMP.
Redirects can be created, viewed, edited, copied and deleted. Each redirect belongs to exactly one service group and one document type.

**What happens in the background**

* When the service metadata of a participant is queried for a document type, the SMP first looks for a redirect and, if one exists, answers with the redirect instead of endpoints. This applies to all REST API types.
* The document types of the redirects are listed in the service group response together with the document types that have endpoints.
* Creating, editing or deleting a redirect contacts neither the SML nor the ${DirectoryName}.

**Options**

* **Service Group** - the participant the redirect belongs to. It cannot be changed when editing.
* **Document Type ID** - the document type to redirect, prefilled with the default document type identifier scheme. It cannot be changed when editing. It must not have endpoints in this SMP, and on creation no other redirect may exist for the same service group and document type.
* **Redirect To** - the URL of the service metadata at the other SMP. It must be a valid URL and must include the service group and the document type.
* **Subject Unique Identifier** - the Subject Unique Identifier of the certificate of the destination SMP. A client should check that the certificate used to sign the response of the destination SMP matches this value.
* **Certificate** - optional; the PEM encoded X.509 certificate of the destination SMP. It is only part of the response of the OASIS BDXR SMP v2 API (`smp.rest.type` = `bdxr2`); the other APIs ignore it.
* **Extension** - optional. If the REST API type (`smp.rest.type`) is `peppol`, it must be valid XML; otherwise it may be JSON or XML.

**Before and after**

* At least one service group must exist before a redirect can be created.
* To replace the endpoints of a document type with a redirect, delete the endpoints first.
* Deleting a service group also deletes all its redirects.
* The icon at the end of each row performs the public SMP query for that document type in a new browser window, so you can check the published result.
