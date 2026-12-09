**What this page does**

This page registers this SMP once at the SML (Service Metadata Locator).
Only after this registration can participants (service groups) of this SMP be registered in the SML, so that senders can find this SMP via DNS.

**What happens in the background**

1. The SMP calls the "ManageServiceMetadata" web service of the selected SML with the operation "create".
2. It sends the SMP ID, the logical address entered below and the fixed physical address `1.1.1.1`.
3. The connection is authenticated with the certificate from the configured keystore. The SML links the SMP ID to this certificate, so all later SML operations must use the same certificate.
4. The result is shown on this page and written to the audit log.

This page does not change any SMP setting.

**Options**

* **SML** - the SML to register at. The SML selected in the "SMP Settings" is preselected.
* **SMP ID** - taken from the configuration property `sml.smpid` and cannot be changed here.
* **Logical address** - the public URL of this SMP, using `http` or `https`. It is preset from the configuration property `sml.smp.hostname` or, if that is empty, from `smp.publicurl`.

**Before and after**

* This page is only shown in the menu if the SML connection is enabled in the "SMP Settings", and it only works if a valid keystore is configured.
* The registration must only be done once per SMP and SML. To change the logical address later, use "Update SML Registration"; to remove the SMP, use "Unregister from SML".
* Service groups that were created while the SML connection was disabled are not known to the SML. Use "Reconcile participants" to find them and "Repair SML differences" to register them.
