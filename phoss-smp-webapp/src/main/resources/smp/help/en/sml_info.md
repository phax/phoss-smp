**What this page does**

This page manages the list of SML (Service Metadata Locator) configurations this SMP can work with.
Each entry describes how to reach one SML. The entry that is actually used is selected in the "SMP Settings" (option "SML configuration"); the SML registration pages also let you pick any entry from this list.

Entries can be created, viewed, edited, copied and deleted. They are stored in the backend (XML file, SQL database or MongoDB). Creating or editing an entry does not contact the SML.

**Options**

* **Name** - a display name for information only; it has no effect on the functionality.
* **DNS Zone** - the DNS zone the SML works on, e.g. `participant.sml.test.tech.peppol.org.`. It should end with a dot and is stored in lowercase.
* **Management Service URL** - the base URL of the SML management web services, using `http` or `https`. It must not contain the suffixes below.
* **URL suffix to manage SMPs** - appended to the Management Service URL to build the endpoint for registering, updating and deleting the SMP. Default `/manageservicemetadata`.
* **URL suffix to manage Participants** - appended to the Management Service URL to build the endpoint for managing the participants of this SMP. Default `/manageparticipantidentifier`.
* Both suffixes may be empty; otherwise they must start with a slash followed by at least one character.
* **Client Certificate required?** - whether the SML requires a client certificate; the Peppol production SML and SMK do. The flag is stored and displayed, but the SMP decides by the URL: for every `https` Management Service URL, the certificate from the configured keystore is used.

**Background and variants**

* The SML entry selected in the "SMP Settings" is looked up by its ID on every SML operation, so editing that entry takes effect immediately, without a restart.
* The entry selected in the "SMP Settings" cannot be deleted. Select another one there first.
* If the REST API type (`smp.rest.type`) is `peppol`, entries whose DNS zone contains `edelivery.tech.ec.europa.eu` are old European Commission SML entries and are marked "Deprecated. Use the OpenPeppol SML instead."
* This page is only shown in the menu if the SML connection is enabled or required in the "SMP Settings".
