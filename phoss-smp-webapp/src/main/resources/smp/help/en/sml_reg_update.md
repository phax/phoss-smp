**What this page does**

This page changes the logical address under which this SMP is registered at the SML (Service Metadata Locator).
It is only needed if the public host name of this SMP has changed. The SMP must already be registered at the selected SML with "Register at SML".

**What happens in the background**

1. The SMP calls the "ManageServiceMetadata" web service of the selected SML with the operation "update".
2. It sends the SMP ID, the logical address entered below and the fixed physical address `1.1.1.1`.
3. If the SML uses `https`, the connection is authenticated with the certificate from the configured keystore. This must be the same certificate that was used for the registration.
4. The result is shown on this page and written to the audit log. If the call fails, the technical details of the error are shown.

This page does not change any SMP setting and does not change any service group.

**Options**

* **SML** - the SML at which the registration is updated. The SML selected in the "SMP Settings" is preselected.
* **SMP ID** - taken from the configuration property `sml.smpid` and cannot be changed here. It must be the ID used for the registration.
* **Logical address** - the new public URL of this SMP, e.g. `https://smp.example.org`. Only `http` and `https` are accepted. It is preset from the configuration property `sml.smp.hostname` or, if that is empty, from `smp.publicurl`.

**Before and after**

* This page is only shown in the menu if the SML connection is enabled in the "SMP Settings", and it only works if a valid keystore is configured.
* If this SMP runs in HR eDelivery extension mode (`smp.hredelivery.extension`), a warning is shown, because the Croatian AMS (the SML equivalent) does not seem to offer this interface.
* The configuration properties `sml.smp.hostname` and `smp.publicurl` are not changed by this page, so the preset value shows the old address until the configuration is adapted.
* To replace the certificate used towards the SML, use "SML certificate update" instead.
