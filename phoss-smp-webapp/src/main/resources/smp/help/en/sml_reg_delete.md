**What this page does**

This page removes the registration of this SMP from the SML (Service Metadata Locator).

**Warning: this cannot be undone from this page.** Together with the SMP, the SML removes all participants (service groups) registered for this SMP ID. Senders can then no longer find this SMP via DNS, and all local service groups become unreachable from the network. A removed participant becomes free for another SMP to claim, so registering it again later may fail.

**What happens in the background**

1. When the page is shown, the SMP reads the first page of the participant list of this SMP ID from the SML selected in the "SMP Settings" and shows how many participants would be deleted ("at least" if there are more pages). If the SML cannot be queried, a warning is shown, but unregistering is still possible.
2. On submit, the SMP calls the "ManageServiceMetadata" web service of the selected SML with the operation "delete" and the SMP ID.
3. If the SML uses `https`, the connection is authenticated with the certificate from the configured keystore.
4. The result is shown on this page and written to the audit log.

The service groups, service metadata and business cards in this SMP are not deleted, and no SMP setting is changed.

**Options**

* **SML** - the SML to unregister from. The SML selected in the "SMP Settings" is preselected. Note that the participant count above always refers to the SML from the "SMP Settings", not to a different SML chosen here.
* **SMP ID** - taken from the configuration property `sml.smpid` and cannot be changed here.

**Before and after**

* Before unregistering, create a report with "Reconcile participants" and keep the downloaded ZIP file. Its entry `all-in-sml.txt` lists all participants the SML has registered for this SMP, one per line - this is the list you need to restore them.
* This page is only shown in the menu if the SML connection is enabled in the "SMP Settings", and it only works if a valid keystore is configured.
* If this SMP runs in HR eDelivery extension mode (`smp.hredelivery.extension`), a warning is shown, because the Croatian AMS (the SML equivalent) does not seem to offer this interface.
* To register the SMP again, use "Register at SML".
