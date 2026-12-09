**What this page does**

This page lists the sources the SMP configuration is read from, in the order of their priority, and lets you reload them.
It neither shows the configuration values nor lets you edit them; changes are made in the configuration files (e.g. `application.properties`) or in the other sources.
The runtime settings that can be changed in the GUI are on the "SMP Settings" page.

**What is shown**

* **SMP Server Configuration** - all sources of the SMP configuration with their priority. A source with a higher priority takes precedence. File based sources are marked "(reloadable)", other sources (e.g. system properties or environment variables) as "(not reloadable)".
* **${DirectoryName} Client Configuration** - the sources of the ${DirectoryName} client configuration. Only shown if the ${DirectoryName} integration is enabled in the "SMP Settings".

**Options**

* **Reload Configuration Sources** - reads all reloadable sources again and shows for each of them whether reloading succeeded. The button is disabled if there is no reloadable source.

**Before and after**

* Some configuration values were already read before the page was rendered, so a change may only take effect when another page is opened.
* Values that are only evaluated at start-up (e.g. `smp.readonly` or `smp.totp.enabled`) still require a restart.
* Reloading the configuration does not reload the keystore or truststore. Use the buttons on the "Certificate Information" page for that.
