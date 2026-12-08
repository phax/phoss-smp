**What this page does**

This page manages the business cards of the service groups. A business card contains the public information about a participant (name, country, identifiers, contacts etc.) that is shown in the ${DirectoryName}.
Each service group can have at most one business card, which consists of one or more business entities.
Business cards can be created, viewed, edited, copied and deleted. The list shows one row per business entity.

**What happens in the background**

* The business card is stored in this SMP and published via the public REST API `/businesscard/{ServiceGroupId}`.
* If the "${DirectoryName} integration automatic update" is enabled in the "SMP Settings", every creation, modification and deletion of a business card notifies the ${DirectoryName} in the background. If it is disabled, the ${DirectoryName} is not contacted automatically.
* With the automatic update enabled, a creation, modification or deletion of the endpoints of a participant that has a business card notifies the ${DirectoryName} as well.
* The arrow icon in each row ("Update Business Card in ${DirectoryName}") notifies the ${DirectoryName} to index that participant immediately, independent of the automatic update, and shows whether that succeeded.
* "Update all Business Cards in ${DirectoryName}" does the same for all business cards as a background job. Only one such job can run at a time; while it is running, the button is disabled and a warning is shown.
* The ${DirectoryName} is contacted at the "${DirectoryName} hostname" configured in the "SMP Settings".

**Options**

* **Service Group** - the participant the business card belongs to. On creation, only service groups without a business card can be selected; when editing it cannot be changed.
* **Name** - the name of the business entity. Mandatory.
* **Country** - the country of the business entity. Mandatory.
* **Geographical Information** - optional free text.
* **Identifiers** - optional additional identifiers of the entity, each with a scheme and a value, both mandatory.
* **Website URIs** - optional, one URI per line. Each must be a valid URL.
* **Contacts** - optional contacts with type, name, phone number and email address. Rows that are completely empty are ignored; an email address must be valid.
* **Additional Information** - optional free text.
* **Registration Date** - optional.
* Use "Add Entity" to add further business entities and "Delete this Entity" to remove one. At least one entity is required.

**Before and after**

* This page is only shown in the menu if the "${DirectoryName} integration enabled" option is checked in the "SMP Settings". The name "${DirectoryName}" is taken from the configuration property `webapp.directory.name` (default "Peppol Directory").
* At least one service group must exist before a business card can be created.
* Deleting a service group also deletes its business card.
