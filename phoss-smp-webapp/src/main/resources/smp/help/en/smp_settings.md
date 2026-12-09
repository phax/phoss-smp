**What this page does**

This page shows and changes the runtime settings of this SMP.
Changes take effect immediately and need no restart.

**Where the values come from**

On first start, the values are taken from the configuration file (e.g. `application.properties`).
As soon as the settings are saved on this page, they are stored in the backend (XML file, SQL database or MongoDB) and from then on take precedence over the configuration file.

**Options**

The name "${DirectoryName}" is taken from the configuration property `webapp.directory.name` (default "Peppol Directory"), so the Directory options may be labelled differently on other installations.

* **REST writable API disabled** - if checked, all writing REST APIs (create, change and delete of service groups, service metadata, business cards and custom properties, as well as import, migration and bulk changes) reject all calls. Reading is not affected, and neither is this management GUI.
* **SML connection required** - if checked, the status box below the menu and the "Tasks/Problems" page warn if the SML connection is not enabled.
* **SML connection enabled** - if checked, every service group that is created or deleted is also registered at or removed from the selected SML. The SML registration pages in the "Administration" menu are only shown if this is enabled.
* **SML configuration** - the SML to operate on. Changing it does not move existing registrations from one SML to another.
* **${DirectoryName} integration required** - if checked, the status box below the menu and the "Tasks/Problems" page warn if the ${DirectoryName} integration is not enabled.
* **${DirectoryName} integration enabled** - if checked, business cards can be managed and published to the ${DirectoryName}. The "Business Cards" menu item is only shown if this is enabled.
* **${DirectoryName} integration automatic update** - if checked, each creation, modification and deletion of a business card is pushed to the ${DirectoryName} automatically.
* **${DirectoryName} hostname** - the URL of the ${DirectoryName} server. Only used if the integration is enabled.
* **Show extended help texts by default** - if checked, the help texts like this one are shown expanded on all pages. Each user may change this for themselves with the "Extended help" button at the top. This choice is stored as a setting of the user (`smp.ui.extendedhelp.enabled`) and is kept across logins.
